package com.towalong.app.feature.request

import com.towalong.app.model.AppError
import com.towalong.app.model.Outcome
import com.towalong.app.model.VehicleClass
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The makes and models a customer can pick from. */
interface VehicleCatalog {
    suspend fun makes(vehicleClass: VehicleClass): Outcome<List<String>>

    suspend fun models(make: String, vehicleClass: VehicleClass): Outcome<List<String>>
}

/** The US government's vehicle catalog, vPIC: free, no key, and covers what is sold in Canada. */
internal class VpicCatalog(private val http: HttpClient) : VehicleCatalog {
    private val json = Json { ignoreUnknownKeys = true }
    private val cache = mutableMapOf<String, List<String>>()

    override suspend fun makes(vehicleClass: VehicleClass): Outcome<List<String>> =
        list(vehicleClass, { "GetMakesForVehicleType/$it" }) { it.makeName?.let(::readable) }
            .map { names ->
                val common = names.filter { it in COMMON }.sortedBy { COMMON.indexOf(it) }
                common + (names - common.toSet()).sorted()
            }

    override suspend fun models(make: String, vehicleClass: VehicleClass): Outcome<List<String>> =
        list(vehicleClass, { "GetModelsForMakeYear/make/${make.encodeURLPathPart()}/vehicletype/$it" }) { it.modelName }
            .map { it.sorted() }

    /** vPIC files vehicles by type; a van can be under either of two. */
    private fun types(vehicleClass: VehicleClass) = when (vehicleClass) {
        VehicleClass.MOTORCYCLE -> listOf("motorcycle")
        VehicleClass.CAR -> listOf("car")
        VehicleClass.SUV -> listOf("mpv")
        VehicleClass.PICKUP -> listOf("truck")
        VehicleClass.VAN -> listOf("mpv", "truck")
    }

    private suspend fun list(
        vehicleClass: VehicleClass,
        path: (type: String) -> String,
        name: (Row) -> String?,
    ): Outcome<List<String>> = try {
        val names = types(vehicleClass).flatMap { fetch(path(it), name) }
        Outcome.Success(names.distinct())
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        Outcome.Failure(AppError.Network)
    } catch (e: Exception) {
        Outcome.Failure(AppError.Unexpected("The vehicle list could not be read"))
    }

    private suspend fun fetch(path: String, name: (Row) -> String?): List<String> {
        cache[path]?.let { return it }
        val response = http.get("https://vpic.nhtsa.dot.gov/api/vehicles/$path?format=json")
        check(response.status.isSuccess())
        return json.decodeFromString<Answer>(response.bodyAsText()).results
            .mapNotNull { name(it)?.trim()?.ifEmpty { null } }
            .also { cache[path] = it }
    }

    private fun <T> Outcome<T>.map(change: (T) -> T): Outcome<T> = when (this) {
        is Outcome.Success -> Outcome.Success(change(value))
        is Outcome.Failure -> this
    }

    @Serializable
    private class Answer(@SerialName("Results") val results: List<Row>)

    @Serializable
    private class Row(
        @SerialName("MakeName") val makeName: String? = null,
        @SerialName("Model_Name") val modelName: String? = null,
    )

    private companion object {
        /** Shown first, since the full list runs to hundreds of builders most people have never heard of. */
        val COMMON = listOf(
            "Toyota", "Honda", "Ford", "Chevrolet", "Hyundai", "Kia", "Nissan", "Mazda", "GMC", "RAM", "Jeep",
            "Dodge", "Subaru", "Volkswagen", "BMW", "Mercedes-Benz", "Audi", "Lexus", "Tesla", "Chrysler",
            "Mitsubishi", "Volvo", "Buick", "Cadillac", "Acura", "Harley-Davidson", "Yamaha", "Suzuki", "Kawasaki",
        )

        /** vPIC shouts its makes: "MERCEDES-BENZ". Short ones such as BMW and GMC stay as they are. */
        fun readable(make: String): String = make.split(" ").joinToString(" ") { word ->
            word.split("-").joinToString("-") { part ->
                if (part.startsWith("(") || part.length <= 3 && part != "KIA") part else part.lowercase().replaceFirstChar { it.uppercase() }
            }
        }
    }
}
