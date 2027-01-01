package com.towalong.app.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.towalong.app.designsystem.label
import com.towalong.app.designsystem.monthCells
import com.towalong.app.designsystem.rememberNow
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.designsystem.theme.TowAlong
import com.towalong.app.designsystem.timeSlots
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

/**
 * A moment in the future, or none. What is before [now] cannot be chosen; one chosen earlier that [now] has
 * since passed is shown with an error. Keep [now] current with `rememberNow`.
 */
@Composable
fun TowAlongDateTimeField(
    label: String,
    value: Instant?,
    onChange: (Instant?) -> Unit,
    now: Instant,
    emptyText: String,
    modifier: Modifier = Modifier,
    zone: TimeZone = TimeZoneContext.System.currentTimeZone(),
) {
    var open by remember { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(TowAlong.spacing.xs)) {
        TowAlongText(label, role = TextRole.Label)
        TowAlongRouteCard(listOf(RouteStop(label, value?.label(zone) ?: emptyText, emptyText, onClick = { open = true })))
        if (value != null && value <= now) {
            TowAlongText(stringResource(Res.string.error_time_passed), role = TextRole.BodySmall, color = TowAlong.colors.danger)
        }
    }
    if (open) {
        DateTimePicker(
            value,
            now,
            zone,
            emptyText,
            onChoose = {
                open = false
                onChange(it)
            },
            onDismiss = { open = false },
        )
    }
}

/** A day, chosen from those in [allowed] on a calendar over the whole screen. */
@Composable
fun TowAlongDateField(
    label: String,
    value: LocalDate,
    allowed: ClosedRange<LocalDate>,
    onChange: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    zone: TimeZone = TimeZoneContext.System.currentTimeZone(),
) {
    var open by remember { mutableStateOf(false) }
    // Short, so that two of these fit side by side.
    val month = stringArrayResource(Res.array.months_short)[value.month.ordinal]
    val shown = stringResource(Res.string.full_date, month, value.day, value.year)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(TowAlong.spacing.xs)) {
        TowAlongText(label, role = TextRole.Label)
        val shape = RoundedCornerShape(TowAlong.shapes.lg)
        Box(
            Modifier.fillMaxWidth().heightIn(min = TowAlong.sizes.controlLg).clip(shape).background(TowAlong.colors.surface)
                .border(TowAlong.sizes.focusBorder, TowAlong.colors.borderStrong, shape)
                .clickable(role = Role.Button) { open = true }
                .semantics { contentDescription = "$label, $shown" }
                .padding(horizontal = TowAlong.spacing.md),
            contentAlignment = Alignment.CenterStart,
        ) {
            TowAlongText(shown, maxLines = 1)
        }
    }
    if (open) {
        var month by remember { mutableStateOf(LocalDate(value.year, value.month, 1)) }
        val today = rememberNow().value.toLocalDateTime(zone).date
        TowAlongFullScreen(label, { open = false }) {
            TowAlongSheetHeader(label, { open = false })
            Calendar(month, value, today, allowed, onMonth = { month = it }) {
                open = false
                onChange(it)
            }
        }
    }
}

@Composable
private fun DateTimePicker(
    value: Instant?,
    now: Instant,
    zone: TimeZone,
    emptyText: String,
    onChoose: (Instant?) -> Unit,
    onDismiss: () -> Unit,
) {
    val today = now.toLocalDateTime(zone).date
    var picked by remember { mutableStateOf(value?.takeIf { it > now }) }
    // Late in the evening there is nothing left today, so start on the day of the next half hour.
    var date by remember { mutableStateOf((picked ?: (now + 30.minutes)).toLocalDateTime(zone).date) }
    var month by remember { mutableStateOf(LocalDate(date.year, date.month, 1)) }
    val rows = remember(date, zone) { timeSlots(date, zone).chunked(SLOTS_PER_ROW) }
    val times = rememberLazyListState()
    LaunchedEffect(date) {
        val first = rows.indexOfFirst { row -> row.any { (_, at) -> picked?.let { at == it } ?: (at > now) } }
        times.scrollToItem(first.coerceAtLeast(0))
    }

    val calendar: @Composable () -> Unit = {
        Calendar(
            month,
            date,
            today,
            // Nothing past, and as far ahead as anyone likes.
            today..LocalDate(9999, 12, 31),
            onMonth = { month = it },
            onDay = {
                date = it
                // The same clock time on the new day, if that is still to come.
                val clock = picked?.toLocalDateTime(zone)?.time
                picked = timeSlots(it, zone).firstOrNull { slot -> slot.first == clock && slot.second > now }?.second
            },
        )
    }
    val slot: @Composable (List<Pair<kotlinx.datetime.LocalTime, Instant>>) -> Unit = { row ->
        Row(
            Modifier.fillMaxWidth().padding(horizontal = TowAlong.spacing.lg),
            horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.sm),
        ) {
            row.forEach { (time, at) ->
                TowAlongChip(time.toString(), at == picked && at > now, { picked = at }, Modifier.weight(1f), enabled = at > now)
            }
        }
    }

    TowAlongFullScreen(stringResource(Res.string.pick_datetime), onDismiss) {
        TowAlongSheetHeader(stringResource(Res.string.datetime_title), onDismiss)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            val column = Modifier.widthIn(max = TowAlong.sizes.contentMaxWidth).fillMaxWidth()
            val spacing = Arrangement.spacedBy(TowAlong.spacing.sm)
            if (maxHeight >= SPLIT_HEIGHT) {
                // The calendar stays put and the times scroll, opening at the first one still to come.
                Column(column, verticalArrangement = spacing) {
                    calendar()
                    TowAlongDivider()
                    LazyColumn(Modifier.weight(1f), times, verticalArrangement = spacing) { items(rows) { slot(it) } }
                }
            } else {
                LazyColumn(column, verticalArrangement = spacing) {
                    item { calendar() }
                    items(rows) { slot(it) }
                }
            }
        }
        TowAlongDivider()
        Column(
            Modifier.fillMaxWidth().padding(TowAlong.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(TowAlong.spacing.xs),
        ) {
            val ready = picked?.takeIf { it > now }
            if (picked != null && ready == null) {
                TowAlongText(stringResource(Res.string.error_time_passed), role = TextRole.BodySmall, color = TowAlong.colors.danger)
            }
            TowAlongButton(
                ready?.let {
                    stringResource(Res.string.set_time, it.label(zone))
                } ?: stringResource(Res.string.choose_time),
                { onChoose(ready) },
                Modifier.fillMaxWidth(),
                enabled = ready != null,
            )
            TowAlongButton(emptyText, { onChoose(null) }, Modifier.fillMaxWidth(), variant = ButtonVariant.Ghost)
        }
    }
}

@Composable
private fun Calendar(
    month: LocalDate,
    selected: LocalDate,
    today: LocalDate,
    /** The days that can be chosen. */
    allowed: ClosedRange<LocalDate>,
    onMonth: (LocalDate) -> Unit,
    onDay: (LocalDate) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = TowAlong.spacing.lg)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TowAlongIconButton(
                TowAlongIcons.ChevronLeft,
                stringResource(Res.string.previous_month),
                { onMonth(month.minus(DatePeriod(months = 1))) },
                enabled = month > allowed.start,
            )
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                TowAlongText(
                    stringResource(
                        Res.string.month_year,
                        month.month.title().replaceFirstChar {
                            it.uppercase()
                        },
                        month.year,
                    ),
                    role = TextRole.Subtitle,
                )
            }
            TowAlongIconButton(
                TowAlongIcons.ChevronRight,
                stringResource(Res.string.next_month),
                { onMonth(month.plus(DatePeriod(months = 1))) },
                enabled = month.plus(DatePeriod(months = 1)) <= allowed.endInclusive,
            )
        }
        Row {
            stringArrayResource(Res.array.weekday_initials).forEach {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    TowAlongText(it, role = TextRole.BodySmall, muted = true)
                }
            }
        }
        monthCells(month).chunked(7).forEach { week ->
            Row {
                week.forEach { day ->
                    if (day == null) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        Day(day, day == selected, day == today, off = day !in allowed, Modifier.weight(1f)) { onDay(day) }
                    }
                }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Day(day: LocalDate, chosen: Boolean, today: Boolean, off: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val spoken = stringResource(Res.string.month_day, day.month.title(), day.day)
    Box(
        modifier.height(TowAlong.sizes.controlMd)
            .clickable(enabled = !off, role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = spoken
                selected = chosen
                if (off) disabled()
            },
        contentAlignment = Alignment.Center,
    ) {
        val circle = Modifier.size(36.dp)
        Box(
            when {
                chosen -> circle.background(TowAlong.colors.primary, CircleShape)
                today -> circle.border(TowAlong.sizes.focusBorder, TowAlong.colors.primary, CircleShape)
                else -> circle
            },
            contentAlignment = Alignment.Center,
        ) {
            TowAlongText(
                day.day.toString(),
                role = TextRole.Label,
                color = when {
                    chosen -> TowAlong.colors.onPrimary
                    off -> TowAlong.colors.content.copy(alpha = 0.3f)
                    else -> TowAlong.colors.content
                },
            )
        }
    }
}

@Composable
private fun kotlinx.datetime.Month.title() = stringArrayResource(Res.array.months)[ordinal]

private const val SLOTS_PER_ROW = 4
private val SPLIT_HEIGHT = 520.dp
