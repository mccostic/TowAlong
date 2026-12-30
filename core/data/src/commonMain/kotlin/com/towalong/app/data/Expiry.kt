@file:OptIn(ExperimentalCoroutinesApi::class)

package com.towalong.app.data

import com.towalong.app.model.Job
import com.towalong.app.model.JobStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlin.time.Clock

/** The jobs as they stand now, sent again when the next one waiting for a truck runs out of time. */
fun Flow<List<Job>>.expiring(clock: Clock): Flow<List<Job>> = flatMapLatest { jobs ->
    flow {
        var now = clock.now()
        while (true) {
            emit(jobs.map { it.asOf(now) })
            val next = jobs.filter { it.status == JobStatus.OPEN && it.expiresAt > now }.minOfOrNull { it.expiresAt } ?: break
            delay(next - now)
            // Not before the moment waited for, whatever the clock says.
            now = maxOf(clock.now(), next)
        }
    }
}
