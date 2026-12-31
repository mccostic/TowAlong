package com.towalong.app.designsystem.patterns

import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res
import com.towalong.app.designsystem.components.TowAlongSkeletonText
import androidx.compose.runtime.Composable
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.Tone
import com.towalong.app.designsystem.components.TowAlongBadge
import com.towalong.app.designsystem.components.TowAlongCard
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.label
import com.towalong.app.designsystem.routeLabel
import com.towalong.app.model.Job
import com.towalong.app.model.JobStatus

val JobStatus.tone: Tone
    get() = when (this) {
        JobStatus.OPEN -> Tone.Warning
        JobStatus.DECLINED -> Tone.Danger
        JobStatus.ACCEPTED, JobStatus.EN_ROUTE, JobStatus.AT_PICKUP, JobStatus.LOADED, JobStatus.IN_TRANSIT, JobStatus.ARRIVED -> Tone.Info
        JobStatus.DELIVERED -> Tone.Success
        JobStatus.CANCELLED, JobStatus.EXPIRED -> Tone.Neutral
    }

/** [JobCard] while its job is loading. */
@Composable
fun JobCardSkeleton() {
    TowAlongCard {
        TowAlongSkeletonText(0.3f, TextRole.Label)
        TowAlongSkeletonText(0.7f, TextRole.Subtitle)
        TowAlongSkeletonText(0.55f)
        TowAlongSkeletonText(0.35f, TextRole.BodySmall)
    }
}

@Composable
fun JobCard(job: Job, detail: String? = null, badge: String? = null, onClick: () -> Unit) {
    TowAlongCard(onClick = onClick) {
        TowAlongBadge(badge ?: job.status.label, tone = job.status.tone)
        TowAlongText(job.routeLabel, role = TextRole.Subtitle)
        val vehicle = job.request.vehicle
        val others = job.request.moreVehicles.size
        TowAlongText(
            when {
                others > 0 -> stringResource(Res.string.name_and_more, vehicle.name, others)
                vehicle.problem.isBlank() -> vehicle.name
                else -> "${vehicle.name} · ${vehicle.problem}"
            },
        )
        if (detail != null) TowAlongText(detail, role = TextRole.BodySmall)
        TowAlongText(job.request.scheduledFor?.label() ?: stringResource(Res.string.asap), role = TextRole.BodySmall, muted = true)
    }
}
