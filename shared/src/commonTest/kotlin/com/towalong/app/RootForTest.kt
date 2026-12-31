package com.towalong.app

import com.towalong.app.model.Profile
import com.towalong.app.model.ProviderDetails
import com.towalong.app.model.ProviderStatus
import com.towalong.app.model.Role
import com.towalong.app.model.Truck
import com.towalong.app.model.TruckType
import kotlin.test.Test
import kotlin.test.assertEquals

class RootForTest {

    private fun company(status: ProviderStatus) = Profile(
        "b",
        "Bo",
        "5065550100",
        Role.TOWING_COMPANY,
        ProviderDetails("Bo Towing", Truck(TruckType.FLATBED, 3500), status),
    )

    @Test
    fun aSuspendedCompanyIsShutOut() {
        assertEquals(RootState.Suspended("b"), rootFor("b", company(ProviderStatus.SUSPENDED)))
        assertEquals(RootState.Ready("b", isCompany = true), rootFor("b", company(ProviderStatus.APPROVED)))
    }
}
