package com.towalong.app.maps

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.towalong.app.data.Router
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.TowAlongLoading
import com.towalong.app.designsystem.components.TowAlongSkeletonText
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import com.towalong.app.model.distanceKmTo
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

/** "About 180 km by road". A placeholder while the road is found, and nothing if it can't be. */
@Composable
fun RouteDistance(from: Place?, to: Place?) {
    val router: Router = koinInject()
    val distance by produceState<Distance?>(null, from, to) {
        value = null
        if (from != null && to != null) {
            val road = router.route(from, to)
            value = Distance(
                if (road is Outcome.Success) {
                    road.value.zipWithNext { a, b -> a.distanceKmTo(b) }.sum().roundToInt()
                } else {
                    null
                },
            )
        }
    }
    val found = distance
    if (found == null) {
        if (from != null && to != null) TowAlongLoading { TowAlongSkeletonText(0.45f, TextRole.BodySmall) }
    } else {
        found.km?.let { TowAlongText(stringResource(Res.string.km_by_road, it), role = TextRole.BodySmall, muted = true) }
    }
}

/** An answer, which may be that there is none. */
private class Distance(val km: Int?)
