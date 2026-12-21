package id.tsi.imip.workcalendar.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import id.tsi.imip.workcalendar.domain.CalendarEngine
import id.tsi.imip.workcalendar.domain.DayInfo
import id.tsi.imip.workcalendar.domain.DayStatus
import id.tsi.imip.workcalendar.domain.ShiftPattern
import id.tsi.imip.workcalendar.domain.fullDate
import id.tsi.imip.workcalendar.domain.ID_LOCALE
import id.tsi.imip.workcalendar.ui.theme.color
import java.time.LocalDate
import java.time.YearMonth

private val WEEKDAYS = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")

/** Kalender bulanan (Senin pertama) dengan swipe kiri/kanan untuk berganti bulan. */
@Composable
fun MonthGrid(
    month: YearMonth,
    engine: CalendarEngine,
    today: LocalDate,
    selected: LocalDate?,
    onDayClick: (LocalDate) -> Unit,
    onSwipe: (Long) -> Unit,
    modifier: Modifier = Modifier,
) = RangeGrid(month.atDay(1), month.atEndOfMonth(), engine, today, selected, onDayClick, onSwipe, modifier)

/**
 * Grid kalender untuk rentang tanggal mana pun (mis. periode gaji 21–20).
 * Tanggal 1 dan tanggal pertama rentang diberi label bulan agar pergantian bulan terlihat.
 */
@Composable
fun RangeGrid(
    start: LocalDate,
    end: LocalDate,
    engine: CalendarEngine,
    today: LocalDate,
    selected: LocalDate?,
    onDayClick: (LocalDate) -> Unit,
    onSwipe: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            WEEKDAYS.forEachIndexed { i, d ->
                Text(
                    d,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (i == 6) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        AnimatedContent(
            targetState = start to end,
            transitionSpec = {
                val forward = targetState.first > initialState.first
                (slideInHorizontally(tween(200)) { w -> if (forward) w / 3 else -w / 3 } + fadeIn(tween(200)))
                    .togetherWith(slideOutHorizontally(tween(150)) { w -> if (forward) -w / 3 else w / 3 } + fadeOut(tween(150)))
            },
            label = "range",
            modifier = Modifier.pointerInput(Unit) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        if (total > 120f) onSwipe(-1) else if (total < -120f) onSwipe(1)
                    },
                    onHorizontalDrag = { _, amount -> total += amount },
                )
            },
        ) { (s, e) ->
            val offset = s.dayOfWeek.value - 1
            val count = (e.toEpochDay() - s.toEpochDay() + 1).toInt()
            val rows = (offset + count + 6) / 7
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (r in 0 until rows) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (c in 0 until 7) {
                            val index = r * 7 + c - offset
                            Box(Modifier.weight(1f)) {
                                if (index in 0 until count) {
                                    val date = s.plusDays(index.toLong())
                                    val showMonth = s.month != e.month && (index == 0 || date.dayOfMonth == 1)
                                    DayCell(engine.dayInfo(date), date == today, date == selected, showMonth) { onDayClick(date) }
                                } else {
                                    Spacer(Modifier.height(52.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(info: DayInfo, isToday: Boolean, isSelected: Boolean, showMonth: Boolean, onClick: () -> Unit) {
    val statusColor = info.status.color
    val shape = MaterialTheme.shapes.small
    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.onSurface
        isToday -> MaterialTheme.colorScheme.primary
        else -> Color.Transparent
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(shape)
            .background(statusColor.copy(alpha = 0.16f))
            .border(if (isToday || isSelected) 2.dp else 0.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "${info.date.fullDate()}, ${info.status.label}" }
            .padding(top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            if (showMonth) "${info.date.dayOfMonth} ${info.date.month.getDisplayName(java.time.format.TextStyle.SHORT, ID_LOCALE)}" else info.date.dayOfMonth.toString(),
            maxLines = 1,
            style = if (showMonth) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
            val code = info.shift.slot.code
            val showCode = code.isNotEmpty() && info.shift.plan.pattern != ShiftPattern.REGULAR &&
                info.leave == null && info.status !in DayInfo.HOLIDAY_STATUSES
            if (showCode && info.status != DayStatus.SPL) {
                Text(code, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = statusColor, maxLines = 1)
            } else {
                Box(Modifier.size(width = 14.dp, height = 4.dp).background(statusColor, CircleShape))
            }
            if (info.hasExtraMarkers) {
                val dot = when {
                    info.isFamilyEntitlementDate -> Color(0xFFDB2777)
                    info.holidays.isNotEmpty() -> Color(0xFFDC2626)
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Box(Modifier.size(4.dp).background(dot, CircleShape))
            }
        }
    }
}
