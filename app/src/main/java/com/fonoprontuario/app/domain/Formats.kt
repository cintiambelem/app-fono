package com.fonoprontuario.app.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.util.Locale

private val PT_BR: Locale = Locale.forLanguageTag("pt-BR")
private val DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu", PT_BR).withResolverStyle(ResolverStyle.STRICT)
private val TIME = DateTimeFormatter.ofPattern("HH:mm", PT_BR)
private val DAY_HEADER = DateTimeFormatter.ofPattern("EEEE, dd/MM", PT_BR)
private val MONTH = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", PT_BR)
private val PRICE_INPUT = Regex("""\d{1,6}([.,]\d{1,2})?""")

fun formatCents(cents: Long): String =
    NumberFormat.getCurrencyInstance(PT_BR).format(BigDecimal.valueOf(cents, 2))

/** Text for an editable price field, such as "120,50". */
fun centsToInput(cents: Long): String = BigDecimal.valueOf(cents, 2).toPlainString().replace('.', ',')

/** Accepts "120", "120,5" and "120.50". Returns null for anything else, including "1.200,00". */
fun parseCents(input: String): Long? {
    val text = input.trim()
    if (!PRICE_INPUT.matches(text)) return null
    return BigDecimal(text.replace(',', '.')).setScale(2, RoundingMode.UNNECESSARY).unscaledValue().toLong()
}

fun parseDate(input: String): LocalDate? = try {
    LocalDate.parse(input.trim(), DATE)
} catch (_: DateTimeParseException) {
    null
}

fun LocalDate.formatted(): String = format(DATE)
fun LocalDate.formattedDayHeader(): String = format(DAY_HEADER).replaceFirstChar { it.titlecase(PT_BR) }
fun LocalDateTime.formattedTime(): String = format(TIME)
fun LocalDateTime.formattedDateTime(): String = "${format(DATE)} ${format(TIME)}"
fun YearMonth.formatted(): String = format(MONTH).replaceFirstChar { it.titlecase(PT_BR) }
