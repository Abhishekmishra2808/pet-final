package studio.manjupets.ui

import studio.manjupets.ui.theme.CardBorder
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import studio.manjupets.ui.theme.Danger
import studio.manjupets.ui.theme.DangerSoft
import studio.manjupets.ui.theme.Gold
import studio.manjupets.ui.theme.Ink
import studio.manjupets.ui.theme.InkSoft
import studio.manjupets.ui.theme.Navy
import studio.manjupets.ui.theme.NavySoft
import studio.manjupets.ui.theme.OrangeDeep
import studio.manjupets.ui.theme.OrangeSoft
import studio.manjupets.ui.theme.SoftGray
import studio.manjupets.ui.theme.Success
import studio.manjupets.ui.theme.SuccessSoft
import studio.manjupets.ui.theme.WarningSoft

@Composable
fun StudioScrollScreen(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 18 },
    ) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            content()
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun StudioSurfaceCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = StudioCardShape,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = studioCardBorder(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@Composable
fun StudioDarkHeroCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    badge: String? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Navy),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!badge.isNullOrBlank()) {
                Surface(shape = RoundedCornerShape(999.dp), color = Gold) {
                    Text(
                        text = badge.uppercase(),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.82f),
            )
            if (content != null) {
                Spacer(Modifier.height(6.dp))
                content()
            }
        }
    }
}

@Composable
fun StudioMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
) {
    Card(
        modifier = modifier,
        shape = StudioCardShape,
        colors = CardDefaults.cardColors(containerColor = if (accent) OrangeSoft else Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = if (accent) BorderStroke(1.dp, Gold.copy(alpha = 0.45f)) else studioCardBorder(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = InkSoft,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = if (accent) OrangeDeep else Ink,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun StudioStatusPill(
    text: String,
    highlighted: Boolean = false,
) {
    val tone = statusTone(text, highlighted)
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = tone.first,
    ) {
        Text(
            text = formatStatusLabel(text),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = tone.second,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** Background and text colours for a status label, matched on common booking and payment words. */
fun statusTone(text: String, highlighted: Boolean = false): Pair<Color, Color> {
    val t = text.lowercase()
    return when {
        listOf("cancel", "reject", "fail", "unpaid", "overdue", "disabled").any { it in t } -> DangerSoft to Danger
        listOf("complete", "paid", "done", "active", "approved", "confirmed", "success", "captured", "accepted").any { it in t } -> SuccessSoft to Success
        listOf("progress", "live", "assigned", "ongoing").any { it in t } -> NavySoft to Navy
        listOf("pending", "request", "review", "new", "waiting").any { it in t } -> WarningSoft to Color(0xFF9A5B00)
        highlighted -> OrangeSoft to OrangeDeep
        else -> SoftGray to Ink
    }
}

@Composable
fun StudioSectionHeader(title: String, trailing: String? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = Ink,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelMedium,
                color = Gold,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun StudioStateMessage(
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall, color = Ink)
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = InkSoft)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}

fun formatCurrencyMinorUnits(amountMinorUnits: Long, currencyCode: String): String {
    val sign = if (amountMinorUnits < 0) "-" else ""
    val abs = kotlin.math.abs(amountMinorUnits)
    val minor = abs % 100
    val currency = currencyCode.trim().uppercase().ifEmpty { "INR" }
    val isRupee = currency == "INR"
    val major = if (isRupee) groupIndian(abs / 100) else (abs / 100).toString()
    val fraction = if (minor == 0L) "" else "." + minor.toString().padStart(2, '0')
    return if (isRupee) "$sign\u20B9$major$fraction" else "$sign$currency $major$fraction"
}

/** 1234567 -> "12,34,567" (Indian lakh/crore grouping). */
private fun groupIndian(value: Long): String {
    val digits = value.toString()
    if (digits.length <= 3) return digits
    val head = digits.dropLast(3)
    val tail = digits.takeLast(3)
    return head.reversed().chunked(2).joinToString(",").reversed() + "," + tail
}

/** Shared card look: white, 14dp corners, one crisp 1dp edge and no blurred shadow. */
val StudioCardShape = RoundedCornerShape(14.dp)

fun studioCardBorder(selected: Boolean = false): BorderStroke =
    BorderStroke(1.dp, if (selected) Gold else CardBorder)

fun Modifier.studioCardOutline(shape: Shape = StudioCardShape): Modifier =
    this.border(1.dp, CardBorder, shape)

/** "2027-01-01" + "11:00" -> "Fri, 1 Jan · 11:00 AM"; falls back to the raw text if either part is unparseable. */
fun formatScheduleFriendly(isoDate: String, startTime: String): String {
    val date = runCatching { java.time.LocalDate.parse(isoDate.trim()) }.getOrNull()
    val time = runCatching { java.time.LocalTime.parse(startTime.trim()) }.getOrNull()
    val datePart = date?.format(java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM", java.util.Locale.ENGLISH)) ?: isoDate.trim()
    val timePart = time?.format(java.time.format.DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.ENGLISH)) ?: startTime.trim()
    return listOf(datePart, timePart).filter { it.isNotBlank() }.joinToString(" · ")
}

private val englishLocale = java.util.Locale.ENGLISH

/** "2027-01-01" -> "Fri, 1 Jan 2027"; raw text if unparseable. */
fun formatDateFriendly(isoDate: String): String =
    runCatching { java.time.LocalDate.parse(isoDate.trim()) }.getOrNull()
        ?.format(java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM yyyy", englishLocale))
        ?: isoDate.trim()

/** "2027-01" -> "Jan 2027"; raw text if unparseable. */
fun formatMonthFriendly(isoMonth: String): String =
    runCatching { java.time.YearMonth.parse(isoMonth.trim()) }.getOrNull()
        ?.format(java.time.format.DateTimeFormatter.ofPattern("MMM yyyy", englishLocale))
        ?: isoMonth.trim()

/** "2026-12-29", "09:00", "10:00" -> "Tue, 29 Dec · 9:00 – 10:00 AM". */
fun formatSlotFriendly(isoDate: String, start: String, end: String): String {
    val s = runCatching { java.time.LocalTime.parse(start.trim()) }.getOrNull()
    val e = runCatching { java.time.LocalTime.parse(end.trim()) }.getOrNull()
    val day = formatScheduleFriendly(isoDate, "")
    if (s == null || e == null) return "$day · ${start.trim()}–${end.trim()}"
    val full = java.time.format.DateTimeFormatter.ofPattern("h:mm a", englishLocale)
    val short = java.time.format.DateTimeFormatter.ofPattern("h:mm", englishLocale)
    val sameHalf = (s.hour < 12) == (e.hour < 12)
    return "$day · ${(if (sameHalf) short else full).format(s)} – ${full.format(e)}"
}

/** Raw codes like "IN_PROGRESS" or "PENDING" -> "In progress" / "Pending"; readable text is kept. */
fun formatStatusLabel(raw: String): String {
    val text = raw.trim()
    if (text.any { it.isLowerCase() }) return text
    return text.replace('_', ' ').lowercase(englishLocale).replaceFirstChar { it.titlecase(englishLocale) }
}

/** Short customer-facing booking reference: last 8 characters, upper case. */
fun formatBookingRef(bookingId: String): String = "#" + bookingId.trim().takeLast(8).uppercase(englishLocale)
