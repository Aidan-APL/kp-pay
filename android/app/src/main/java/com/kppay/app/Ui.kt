package com.kppay.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToLong

object KP {
    val Background = Color(0xFF0E1011)
    val Card = Color(0xFF1A1D1F)
    val Divider = Color(0xFF2A2E31)
    val Text = Color(0xFFF2F4F3)
    val Secondary = Color(0xFF9BA1A6)
    val Accent = Color(0xFF34C98E)
    val OnAccent = Color(0xFF0B1A14)
    val Hero = Color(0xFF0B6E4F)
    val HeroOver = Color(0xFF8A2C2C)
    val SoftGreen = Color(0xFF13392B)
    val SoftGreenText = Color(0xFF8BE8C0)
    val Warning = Color(0xFFF0A15E)
    val WarningBg = Color(0xFF3A2615)
    val Danger = Color(0xFFFF8A80)
}

val PayCategory.color: Color
    get() = when (this) {
        PayCategory.BILLS -> KP.Secondary
        PayCategory.FOOD -> Color(0xFFF0A15E)
        PayCategory.PERSONAL -> Color(0xFF7FA8F0)
        PayCategory.OTHER -> Color(0xFFC9A7F0)
    }

val PayCategory.selectedBackground: Color
    get() = when (this) {
        PayCategory.BILLS -> Color(0xFF2A2E31)
        PayCategory.FOOD -> Color(0xFF3A2615)
        PayCategory.PERSONAL -> Color(0xFF1C2A44)
        PayCategory.OTHER -> Color(0xFF2E2440)
    }

val PayCategory.icon: ImageVector
    get() = when (this) {
        PayCategory.BILLS -> Icons.Filled.Home
        PayCategory.FOOD -> Icons.Filled.ShoppingCart
        PayCategory.PERSONAL -> Icons.Filled.Person
        PayCategory.OTHER -> Icons.Filled.MoreVert
    }

private val ukMoney: NumberFormat = NumberFormat.getCurrencyInstance(Locale.UK)

/** £855.00 */
fun money(value: Double): String {
    ukMoney.minimumFractionDigits = 2
    ukMoney.maximumFractionDigits = 2
    return ukMoney.format(value)
}

/** £855 for whole pounds, £855.50 otherwise. */
fun moneyShort(value: Double): String {
    val whole = (value * 100).roundToLong() % 100 == 0L
    ukMoney.minimumFractionDigits = if (whole) 0 else 2
    ukMoney.maximumFractionDigits = if (whole) 0 else 2
    return ukMoney.format(value)
}

/** Turns what was typed ("£2,450.50") into a number. */
fun parseAmount(text: String): Double? =
    text.replace("£", "").replace(",", "").trim().toDoubleOrNull()

/** A number ready to edit: "2450" or "2450.50". */
fun editText(value: Double): String =
    if ((value * 100).roundToLong() % 100 == 0L) value.roundToLong().toString() else String.format(Locale.UK, "%.2f", value)

/** 1 → "1st", 22 → "22nd" */
fun ordinal(n: Int): String {
    val suffix = if (n % 100 in 11..13) "th" else when (n % 10) {
        1 -> "st"
        2 -> "nd"
        3 -> "rd"
        else -> "th"
    }
    return "$n$suffix"
}

@Composable
fun KPTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = KP.Accent,
            onPrimary = KP.OnAccent,
            background = KP.Background,
            onBackground = KP.Text,
            surface = KP.Card,
            onSurface = KP.Text,
            surfaceVariant = KP.Card,
            onSurfaceVariant = KP.Secondary,
            surfaceContainer = KP.Card,
            surfaceContainerHigh = KP.Card,
            surfaceContainerHighest = KP.Divider,
            outline = KP.Divider,
            secondaryContainer = KP.SoftGreen,
            onSecondaryContainer = KP.SoftGreenText,
            error = KP.Danger,
        ),
        content = content,
    )
}

@Composable
fun KPCard(modifier: Modifier = Modifier, radius: Int = 18, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(radius.dp))
            .background(KP.Card),
        content = content,
    )
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        color = KP.Secondary,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.6.sp,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
    )
}

@Composable
fun CardDivider() {
    HorizontalDivider(color = KP.Divider, thickness = 1.dp)
}

@Composable
fun ChoiceRow(title: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, color = KP.Text, fontSize = 16.sp, modifier = Modifier.weight(1f))
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = KP.Accent, unselectedColor = KP.Secondary),
        )
    }
}

@Composable
fun PrimaryButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = RoundedCornerShape(28.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = KP.Accent,
            contentColor = KP.OnAccent,
            disabledContainerColor = KP.Divider,
            disabledContentColor = KP.Secondary,
        ),
    ) {
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ProgressBar(progress: Float, track: Color, fill: Color, height: Int = 8) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height.dp)
            .clip(RoundedCornerShape(height.dp))
            .background(track),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(height.dp)
                .clip(RoundedCornerShape(height.dp))
                .background(fill),
        )
    }
}

@Composable
fun ScreenColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier.padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}
