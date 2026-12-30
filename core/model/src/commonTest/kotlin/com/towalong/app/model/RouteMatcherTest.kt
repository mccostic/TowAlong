package com.towalong.app.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class RouteMatcherTest {
    private val now = Instant.parse("2027-01-10T12:00:00Z")
    private val moncton = RoadNetwork.town("Moncton")
    private val fredericton = RoadNetwork.town("Fredericton")
    private val salisbury = RoadNetwork.town("Salisbury")
    private val oromocto = RoadNetwork.town("Oromocto")
    private val sedan = Vehicle("Honda", "Civic", "Flat battery", VehicleClass.CAR, 1500, status = VehicleStatus.ROLLS)

    private fun trip(
        id: String = "t1",
        type: TruckType = TruckType.FLATBED,
        departure: Instant = now + 2.hours,
        detourKm: Int = 15,
    ) = Trip(
        id = id, providerId = "p", providerName = "Hub City Towing",
        origin = moncton, destination = fredericton,
        route = RoadNetwork.route(moncton, fredericton),
        departure = departure, truck = Truck(type, 3000), maxDetourKm = detourKm, priceCad = null,
    )

    private fun request(from: Place = salisbury, to: Place = oromocto, vehicle: Vehicle = sedan) =
        TowRequest(from, to, vehicle)

    @Test
    fun matchesARequestAlongTheRoute() {
        val match = assertNotNull(RouteMatcher.match(trip(), request(), now))
        assertEquals(0, match.addedMinutes)
    }

    @Test
    fun rejectsTheOppositeDirection() =
        assertNull(RouteMatcher.match(trip(), request(from = oromocto, to = salisbury), now))

    @Test
    fun rejectsStopsOutsideTheDetourLimit() =
        assertNull(RouteMatcher.match(trip(), request(to = RoadNetwork.town("Saint John")), now))

    @Test
    fun rejectsAPickupTheTruckHasPassed() {
        val leftAnHourAgo = trip(departure = now - 90.minutes)
        assertNull(RouteMatcher.match(leftAnHourAgo, request(), now))
        assertNotNull(RouteMatcher.match(leftAnHourAgo, request(from = oromocto, to = fredericton), now))
    }

    @Test
    fun aTruckThatHasJustListedCanStillPickUpWhereItIs() =
        assertNotNull(RouteMatcher.match(trip(departure = now - 10.minutes), request(from = moncton), now)).let {}

    @Test
    fun rejectsATripThatHasArrived() =
        assertNull(RouteMatcher.match(trip(departure = now - 10.hours), request(), now))

    @Test
    fun aCarThatDoesNotRollNeedsAFlatbed() {
        val stuck = request(vehicle = sedan.copy(status = VehicleStatus.IMMOBILE))
        assertNull(RouteMatcher.match(trip(type = TruckType.WHEEL_LIFT), stuck, now))
        assertNotNull(RouteMatcher.match(trip(), stuck, now))
    }

    @Test
    fun rejectsAVehicleTooHeavyForTheTruck() =
        assertNull(RouteMatcher.match(trip(), request(vehicle = sedan.copy(weightKg = 3500)), now))

    @Test
    fun aBookingForLaterOnlyMatchesTripsAroundThatTime() {
        assertNotNull(RouteMatcher.match(trip(), request().copy(scheduledFor = now + 5.hours), now))
        assertNull(RouteMatcher.match(trip(), request().copy(scheduledFor = now + 24.hours), now))
    }

    @Test
    fun ranksByAddedDrivingThenDeparture() {
        val later = trip("later", departure = now + 3.hours)
        val sooner = trip("sooner", departure = now + 30.minutes)
        assertEquals(listOf("sooner", "later"), RouteMatcher.rank(listOf(later, sooner), request(), now).map { it.trip.id })
    }

    @Test
    fun routesFollowTheHighwayThroughIntermediateTowns() {
        val route = RoadNetwork.route(moncton, fredericton)
        assertTrue(salisbury.location in route && oromocto.location in route)
        assertTrue(route.lengthKm() in 150.0..200.0)
        assertEquals(route.reversed(), RoadNetwork.route(fredericton, moncton))
    }
}
