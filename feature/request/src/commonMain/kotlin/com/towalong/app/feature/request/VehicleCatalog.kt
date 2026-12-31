package com.towalong.app.feature.request

import com.towalong.app.model.Outcome
import com.towalong.app.model.VehicleClass
import com.towalong.app.model.VehicleSize
import com.towalong.app.model.fold
import com.towalong.app.network.AppLogger
import com.towalong.app.network.safeApiCall
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.encodeURLPathPart
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The makes and models a customer can pick from. */
interface VehicleCatalog {
    suspend fun makes(vehicleClass: VehicleClass): Outcome<List<String>>

    suspend fun models(make: String, vehicleClass: VehicleClass): Outcome<List<String>>

    /** Published weight and size, or null where there is none for this model. */
    suspend fun specs(make: String, model: String, year: Int): Outcome<VehicleSpecs?> = Outcome.Success(null)
}

/**
 * A model comes in several trims. [weightKg] is the heaviest, which is the safe one to load for;
 * [lightestKg] says how far apart they are.
 */
data class VehicleSpecs(val weightKg: Int, val lightestKg: Int, val size: VehicleSize?)

/**
 * Two free US government services that need no key and cover what is sold in Canada. vPIC has every make
 * and model ever built; fueleconomy.gov knows which makes sell cars and trucks today.
 */
internal class VpicCatalog(private val http: HttpClient, private val logger: AppLogger) : VehicleCatalog {
    private val cache = mutableMapOf<String, List<String>>()
    private val specCache = mutableMapOf<Triple<String, Int, String?>, List<Map<String, String>>>()

    override suspend fun makes(vehicleClass: VehicleClass): Outcome<List<String>> =
        list(vehicleClass, { "GetMakesForVehicleType/$it" }) { it.makeName?.let(::readable) }
            .map { names -> currentFirst(names, vehicleClass) }

    /**
     * The full list runs to hundreds of builders most people have never heard of, so the makes on sale
     * today go first, spelled as fueleconomy.gov spells them.
     */
    private suspend fun currentFirst(names: List<String>, vehicleClass: VehicleClass): List<String> {
        // fueleconomy.gov rates no motorcycles.
        val onSale = if (vehicleClass == VehicleClass.MOTORCYCLE) emptyList() else makesOnSale()
        val listed = names.associateBy { it.lowercase() }
        val first = onSale.filter { it.lowercase() in listed }
        val taken = first.map { it.lowercase() }.toSet()
        return first + names.filterNot { it.lowercase() in taken }.sorted()
    }

    /** Only decides the order, so if it can't be had the list is simply alphabetical. */
    private suspend fun makesOnSale(): List<String> {
        val answer = safeApiCall("The list of current makes", logger) {
            // The newest model year is still being filled in, so take the one before it.
            val year = menu("year").let { it.getOrNull(1) ?: it.first() }
            menu("make?year=$year")
        }
        return answer.fold({ it }, { emptyList() })
    }

    private suspend fun menu(path: String): List<String> = cache[path] ?: http.get("https://www.fueleconomy.gov/ws/rest/vehicle/menu/$path")
        .body<Menu>()
        .menuItem
        .map { it.value }
        .also { cache[path] = it }

    override suspend fun models(make: String, vehicleClass: VehicleClass): Outcome<List<String>> =
        list(vehicleClass, { "GetModelsForMakeYear/make/${make.encodeURLPathPart()}/vehicletype/$it" }) { it.modelName }
            .map { it.sorted() }

    /**
     * Transport Canada's curb weights and sizes, as vPIC serves them. Cars and trucks from 1971 on; no
     * motorcycles. Trims are named after the model ("CIVIC LX 2DR COUPE"), so match on the leading words.
     */
    override suspend fun specs(make: String, model: String, year: Int): Outcome<VehicleSpecs?> =
        safeApiCall("The vehicle specifications", logger) {
            // The service's own filter wants the exact spelling ("F-150", not "F150"), so when it finds
            // nothing the whole make is asked for and matched here.
            val rows = specRows(make, year, model).ifEmpty { specRows(make, year, null) }
            val wanted = words(model)
            val trims = rows.filter { words(it["Model"].orEmpty()).take(wanted.size) == wanted }
                .mapNotNull { row -> row.number("CW")?.let { it to row } }
            trims.maxByOrNull { it.first }?.let { (heaviest, row) ->
                val length = row.number("OL")
                val width = row.number("OW")
                val height = row.number("OH")
                VehicleSpecs(
                    heaviest,
                    trims.minOf { it.first },
                    if (length != null && width != null && height != null) VehicleSize(length, width, height) else null,
                )
            }
        }

    private suspend fun specRows(make: String, year: Int, model: String?): List<Map<String, String>> {
        val asked = Triple(make, year, model)
        return specCache[asked]
            ?: http.get("https://vpic.nhtsa.dot.gov/api/vehicles/GetCanadianVehicleSpecifications/") {
                parameter("year", year)
                parameter("make", make)
                if (model != null) parameter("model", model)
                parameter("format", "json")
            }.body<SpecAnswer>().results.map { row -> row.specs.associate { it.name to it.value.orEmpty() } }
                .also { specCache[asked] = it }
    }

    /** "F-150" and "F150" are the same model. */
    private fun words(name: String) = name.uppercase().replace("-", "").split(" ").filter { it.isNotEmpty() }

    private fun Map<String, String>.number(key: String) = get(key)?.trim()?.toIntOrNull()?.takeIf { it > 0 }

    @Serializable
    private class SpecAnswer(@SerialName("Results") val results: List<SpecRow>)

    @Serializable
    private class SpecRow(@SerialName("Specs") val specs: List<Spec>)

    @Serializable
    private class Spec(@SerialName("Name") val name: String, @SerialName("Value") val value: String? = null)

    /** vPIC files vehicles by type; a van can be under either of two. */
    private fun types(vehicleClass: VehicleClass) = when (vehicleClass) {
        VehicleClass.MOTORCYCLE -> listOf("motorcycle")
        VehicleClass.CAR -> listOf("car")
        VehicleClass.SUV -> listOf("mpv")
        VehicleClass.PICKUP -> listOf("truck")
        VehicleClass.VAN -> listOf("mpv", "truck")
    }

    private suspend fun list(vehicleClass: VehicleClass, path: (type: String) -> String, name: (Row) -> String?): Outcome<List<String>> =
        safeApiCall("The vehicle list", logger) {
            types(vehicleClass).flatMap { fetch(path(it), name) }.distinct()
        }

    private suspend fun fetch(path: String, name: (Row) -> String?): List<String> {
        cache[path]?.let { return it }
        return http.get("https://vpic.nhtsa.dot.gov/api/vehicles/$path?format=json")
            .body<Answer>()
            .results
            .mapNotNull { name(it)?.trim()?.ifEmpty { null } }
            .also { cache[path] = it }
    }

    private inline fun <T> Outcome<T>.map(change: (T) -> T): Outcome<T> = when (this) {
        is Outcome.Success -> Outcome.Success(change(value))
        is Outcome.Failure -> this
    }

    @Serializable
    private class Answer(@SerialName("Results") val results: List<Row>)

    @Serializable
    private class Row(@SerialName("MakeName") val makeName: String? = null, @SerialName("Model_Name") val modelName: String? = null)

    @Serializable
    private class Menu(val menuItem: List<MenuItem>)

    @Serializable
    private class MenuItem(val value: String)

    private companion object {
        /** vPIC shouts its makes: "MERCEDES-BENZ". Short ones such as BMW and GMC stay as they are. */
        fun readable(make: String): String = make.split(" ").joinToString(" ") { word ->
            word.split("-").joinToString("-") { part ->
                if (part.startsWith("(") ||
                    (part.length <= 3 && part != "KIA")
                ) {
                    part
                } else {
                    part.lowercase().replaceFirstChar { it.uppercase() }
                }
            }
        }
    }
}
