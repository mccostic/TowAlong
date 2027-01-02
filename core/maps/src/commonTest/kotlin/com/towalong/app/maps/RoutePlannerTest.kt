package com.towalong.app.maps

import com.towalong.app.data.Router
import com.towalong.app.data.TownPlaces
import com.towalong.app.data.demo.DemoBackend
import com.towalong.app.model.Job
import com.towalong.app.model.JobStatus
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import com.towalong.app.model.TowRequest
import com.towalong.app.model.Vehicle
import com.towalong.app.model.VehicleClass
import com.towalong.app.model.VehicleStatus
import com.towalong.app.model.distanceKmTo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

class RoutePlannerTest {
    private val here = LatLng(46.0, -64.0)

    // Near as the crow flies, but over a river; and one farther off on this side of it.
    private val across = LatLng(46.0, -64.02)
    private val thisSide = LatLng(46.0, -64.1)

    private var asked = 0
    private val roads = object : Router by TownPlaces {
        override suspend fun distances(from: List<LatLng>, to: List<LatLng>): Outcome<List<List<Double>>> {
            asked++
            return Outcome.Success(from.map { a -> to.map { b -> a.distanceKmTo(b) + if ((a == across) != (b == across)) 40 else 0 } })
        }
    }

    private fun job(id: String, pickup: LatLng) = Job(
        id,
        "c",
        TowRequest(
            Place("from $id", pickup),
            Place("to $id", LatLng(pickup.lat + 0.01, pickup.lng)),
            Vehicle("Honda", "Civic", "", VehicleClass.CAR, 1300, VehicleStatus.ROLLS),
        ),
        JobStatus.ACCEPTED,
        Instant.fromEpochMilliseconds(0),
        providerId = "b",
    )

    @Test
    fun theNearestByRoadIsFirstAndRoadsAreNotMeasuredAgainUntilTheTruckHasMoved() = runTest {
        val planner = RoutePlanner(roads, DemoBackend())
        val jobs = listOf(job("over", across), job("here", thisSide))
        val order = planner.plan("b", jobs, here)
        assertEquals(listOf("here:pickup", "here:dropoff", "over:pickup", "over:dropoff"), order)

        val before = asked
        assertEquals(order, planner.plan("b", jobs, LatLng(46.0, -64.001)))
        assertEquals(before, asked)
        // Farther on, only the way from the truck is asked for again.
        planner.plan("b", jobs, LatLng(46.0, -64.01))
        assertEquals(before + 1, asked)
    }
}
