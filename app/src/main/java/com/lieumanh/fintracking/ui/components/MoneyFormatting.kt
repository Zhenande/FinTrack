package com.lieumanh.fintracking.ui.components

import java.math.BigInteger
import java.text.NumberFormat
import java.util.Locale

fun money(amount: Long, style: String = "SYMBOL", locale: Locale = vndLocale): String =
    money(BigInteger.valueOf(amount), style, locale)

private val vndLocale = Locale.forLanguageTag("vi-VN")

fun money(amount: BigInteger, style: String = "SYMBOL", locale: Locale = vndLocale): String {
    val number = NumberFormat.getIntegerInstance(locale).format(amount)
    return "$number ${vndCurrencyLabel(style)}"
}

internal fun vndCurrencyLabel(style: String): String = if (style == "CODE") "VND" else "₫"

fun moneyMagnitude(amount: Long, style: String = "SYMBOL", locale: Locale = vndLocale): String =
    money(BigInteger.valueOf(amount).abs(), style, locale)
