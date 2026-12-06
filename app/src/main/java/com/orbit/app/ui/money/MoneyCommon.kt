package com.orbit.app.ui.money

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Redeem
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.orbit.app.R
import com.orbit.app.data.MoneyCategory
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

val LocalCurrency = staticCompositionLocalOf { "EUR" }

val CURRENCIES = listOf("EUR", "USD", "GBP", "CHF", "MXN", "ARS", "COP", "CLP", "PEN", "JPY")

object MoneyFmt {
    fun format(cents: Long, currency: String, signed: Boolean = false): String {
        val nf = NumberFormat.getCurrencyInstance(Locale.getDefault())
        runCatching { nf.currency = Currency.getInstance(currency) }
        val text = nf.format(BigDecimal.valueOf(kotlin.math.abs(cents), 2))
        return when {
            signed && cents > 0 -> "+$text"
            cents < 0 -> "−$text"
            else -> text
        }
    }

    /** Accepts "12", "12.5", "12,50" or "1.234,56". Returns cents, or null if it isn't a positive amount. */
    fun parse(text: String): Long? {
        val s = text.trim().replace(" ", "").replace(" ", "")
        if (s.isEmpty()) return null
        val normalized = if (s.contains(',')) s.replace(".", "").replace(',', '.') else s
        return runCatching { BigDecimal(normalized).movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact() }
            .getOrNull()?.takeIf { it > 0 }
    }

    fun toInput(cents: Long): String {
        val sep = java.text.DecimalFormatSymbols.getInstance(Locale.getDefault()).decimalSeparator
        return BigDecimal.valueOf(cents, 2).toPlainString().replace('.', sep)
    }
}

@Composable
fun MoneyCategory?.label(): String = when {
    this == null -> stringResource(R.string.money_uncategorized)
    builtInKey != null -> stringResource(categoryLabel(builtInKey))
    else -> name
}

fun categoryLabel(key: String): Int = when (key) {
    "groceries" -> R.string.cat_groceries
    "eating_out" -> R.string.cat_eating_out
    "transport" -> R.string.cat_transport
    "housing" -> R.string.cat_housing
    "leisure" -> R.string.cat_leisure
    "shopping" -> R.string.cat_shopping
    "health" -> R.string.cat_health
    "education" -> R.string.cat_education
    "subscriptions" -> R.string.cat_subscriptions
    "gifts" -> R.string.cat_gifts
    "salary" -> R.string.cat_salary
    "family" -> R.string.cat_family
    "grant" -> R.string.cat_grant
    "sales" -> R.string.cat_sales
    "gift_in" -> R.string.cat_gifts
    else -> R.string.cat_other
}

fun categoryIcon(category: MoneyCategory?): ImageVector = when (category?.builtInKey) {
    "groceries" -> Icons.Outlined.ShoppingCart
    "eating_out" -> Icons.Outlined.Restaurant
    "transport" -> Icons.Outlined.DirectionsBus
    "housing" -> Icons.Outlined.Home
    "leisure" -> Icons.Outlined.SportsEsports
    "shopping" -> Icons.Outlined.ShoppingBag
    "health" -> Icons.Outlined.LocalHospital
    "education" -> Icons.Outlined.School
    "subscriptions" -> Icons.Outlined.Subscriptions
    "gifts" -> Icons.Outlined.CardGiftcard
    "salary" -> Icons.Outlined.Work
    "family" -> Icons.Outlined.Groups
    "grant" -> Icons.Outlined.EmojiEvents
    "sales" -> Icons.Outlined.Sell
    "gift_in" -> Icons.Outlined.Redeem
    "other", "other_in" -> Icons.Outlined.MoreHoriz
    null -> if (category == null) Icons.Outlined.Payments else Icons.AutoMirrored.Outlined.Label
    else -> Icons.AutoMirrored.Outlined.Label
}

/** Chart colours: a colour-blind-safe blue/orange pair, stepped separately for light and dark surfaces. */
object ChartColors {
    @Composable fun income(): Color = if (dark()) Color(0xFF338CED) else Color(0xFF257DE0)
    @Composable fun expense(): Color = if (dark()) Color(0xFFE76624) else Color(0xFFF47230)
    @Composable private fun dark() = MaterialTheme.colorScheme.surface.luminance() < 0.5f
}
