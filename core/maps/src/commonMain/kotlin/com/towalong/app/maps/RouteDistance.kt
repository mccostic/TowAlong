package com.towalong.app.maps

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.towalong.app.data.Router
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import com.towalong.app.model.distanceKmTo
import kotlin.math.roundToInt
import org.koin.compose.koinInject

/** "About 180 km by road". Nothing until the road is known. */
@Composable
fun RouteDistance(from: Place?, to: Place?) {
    val router: Router = koinInject()
    val km by produceState<Int?>(null, from, to) {
        value = null
        if (from != null && to != null) {
            val road = router.route(from, to)
            if (road is Outcome.Success) {
                value = road.value.zipWithNext { a, b -> a.distanceKmTo(b) }.sum().roundToInt()
            }
        }
    }
    km?.let { TowAlongText("About $it km by road", role = TextRole.BodySmall, muted = true) }
}
