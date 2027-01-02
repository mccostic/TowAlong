package com.towalong.app.maps

import com.towalong.app.data.TownPlaces
import com.towalong.app.data.demo.DemoBackend
import com.towalong.app.model.DocumentFile
import com.towalong.app.model.DocumentKind
import com.towalong.app.model.JobStatus
import com.towalong.app.model.LatLng
import com.towalong.app.model.Role
import com.towalong.app.model.Truck
import com.towalong.app.model.TruckType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class TruckSharerTest {
    @Test
    fun itFollowsThePhoneOnlyWhileTheTruckIsOutOnAJob() = runTest {
        val demo = DemoBackend(router = TownPlaces)
        demo.sendCode("+15065550100")
        demo.confirmCode("123456")
        demo.saveContact("Bo", "+15065550100", Role.TOWING_COMPANY)
        demo.applyAsProvider(
            "Beer",
            Truck(TruckType.FLATBED, 3500),
            DocumentKind.entries.associateWith {
                DocumentFile("a.jpg", byteArrayOf(1))
            },
        )

        val phone = MutableSharedFlow<LatLng>()
        var following = false
        val sharer = TruckSharer(demo, demo, RoutePlanner(TownPlaces, demo), {
            phone.onStart { following = true }.onCompletion {
                following =
                    false
            }
        }, backgroundScope)
        sharer.start(TrackingNotice("", "", ""))
        runCurrent()
        assertEquals(false, following)

        demo.quote("demo-job", 150, "")
        demo.advance("demo-job", JobStatus.EN_ROUTE)
        runCurrent()
        assertEquals(true, following)
        val at = LatLng(46.1, -64.8)
        phone.emit(at)
        advanceTimeBy(10_000)
        assertEquals(at, demo.observeTruck("demo-job").first())

        demo.signOut()
        runCurrent()
        assertEquals(false, following)
    }
}
