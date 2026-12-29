package com.towalong.app.designsystem

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.towalong.app.model.Job

@Composable
fun JobCard(job: Job, onClick: () -> Unit) {
    SectionCard(onClick) {
        Heading(job.routeLabel)
        Text(job.request.vehicle.description)
        Hint("${job.status.label} · ${job.request.scheduledFor?.label() ?: "as soon as possible"}")
    }
}
