package com.fonoprontuario.app.domain

import java.time.LocalDate
import java.time.YearMonth

/** [dueCents] can be collected today; [upcomingCents] belongs to a month that has not closed yet. */
data class Balance(val dueCents: Long, val upcomingCents: Long) {
    val totalCents: Long get() = dueCents + upcomingCents
}

data class PatientBalance(val patient: Patient, val balance: Balance)

data class OpenMonth(val month: YearMonth, val sessionIds: List<Long>, val totalCents: Long)

fun Session.dueDate(billingMode: BillingMode): LocalDate = when (billingMode) {
    BillingMode.PER_SESSION -> startsAt.toLocalDate()
    BillingMode.MONTHLY -> YearMonth.from(startsAt).plusMonths(1).atDay(1)
}

fun calculateBalance(sessions: List<Session>, billingMode: BillingMode, today: LocalDate): Balance {
    val (due, upcoming) = sessions
        .filter(Session::isOpenDebt)
        .partition { !it.dueDate(billingMode).isAfter(today) }
    return Balance(due.sumOf(Session::priceCents), upcoming.sumOf(Session::priceCents))
}

fun openMonths(sessions: List<Session>): List<OpenMonth> = sessions
    .filter(Session::isOpenDebt)
    .groupBy { YearMonth.from(it.startsAt) }
    .map { (month, items) -> OpenMonth(month, items.map(Session::id), items.sumOf(Session::priceCents)) }
    .sortedBy(OpenMonth::month)
