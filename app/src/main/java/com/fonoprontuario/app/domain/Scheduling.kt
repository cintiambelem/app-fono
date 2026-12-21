package com.fonoprontuario.app.domain

import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

data class Appointment(
    val startsAt: LocalDateTime,
    val durationMinutes: Int,
    val priceCents: Long,
)

/** Expands one appointment into [occurrences] weekly ones, the first being the appointment itself. */
fun Appointment.repeatedWeekly(occurrences: Int): List<Appointment> {
    require(occurrences >= 1) { "At least one occurrence is required" }
    return List(occurrences) { week -> copy(startsAt = startsAt.plusWeeks(week.toLong())) }
}

fun Session.overlaps(appointment: Appointment): Boolean {
    val occupiesAgenda = status == SessionStatus.SCHEDULED || status == SessionStatus.ATTENDED
    val appointmentEnd = appointment.startsAt.plusMinutes(appointment.durationMinutes.toLong())
    return occupiesAgenda && startsAt < appointmentEnd && appointment.startsAt < endsAt
}

/**
 * Applies new date, duration and price.
 *
 * Moving a session that did not take place reschedules it. Moving one that is already billable
 * only corrects its date, because the charge refers to that same session.
 */
fun Session.updatedWith(appointment: Appointment): Session {
    check(!isPaid || appointment.priceCents == priceCents) { "The price of a paid session cannot change" }

    val newStart = appointment.startsAt.truncatedTo(ChronoUnit.MINUTES)
    val updated = copy(
        startsAt = newStart,
        durationMinutes = appointment.durationMinutes,
        priceCents = appointment.priceCents,
    )
    if (newStart == startsAt) return updated
    if (status.billable) return updated
    return updated.copy(
        status = SessionStatus.SCHEDULED,
        rescheduledFrom = startsAt,
        reminderSent = false,
    )
}

fun Session.withStatus(newStatus: SessionStatus): Session {
    check(!isPaid || newStatus.billable) { "Remove the payment before making a session non-billable" }
    return copy(status = newStatus)
}
