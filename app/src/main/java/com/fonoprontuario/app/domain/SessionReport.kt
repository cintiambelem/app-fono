package com.fonoprontuario.app.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

/**
 * Data printed on the patient PDF. It carries no clinical notes or evolution text, because the
 * file is meant to be shared with the patient or guardian.
 */
data class SessionReport(
    val patientName: String,
    val period: YearMonth?,
    val issuedOn: LocalDate,
    val lines: List<Line>,
) {
    data class Line(
        val startsAt: LocalDateTime,
        val status: SessionStatus,
        val chargedCents: Long,
        val paidOn: LocalDate?,
    )

    val attendedCount: Int = lines.count { it.status == SessionStatus.ATTENDED }
    val attendedDayCount: Int = lines
        .filter { it.status == SessionStatus.ATTENDED }
        .distinctBy { it.startsAt.toLocalDate() }
        .size
    val chargedMissCount: Int = lines.count { it.status == SessionStatus.MISSED_CHARGED }
    val chargedCents: Long = lines.sumOf(Line::chargedCents)
    val paidCents: Long = lines.filter { it.paidOn != null }.sumOf(Line::chargedCents)
    val openCents: Long = chargedCents - paidCents
}

private val REPORTED_STATUSES =
    setOf(SessionStatus.ATTENDED, SessionStatus.MISSED_CHARGED, SessionStatus.MISSED_WAIVED)

/** Builds the report for one month, or for the whole history when [period] is null. */
fun buildSessionReport(
    patient: Patient,
    sessions: List<Session>,
    period: YearMonth?,
    issuedOn: LocalDate,
): SessionReport = SessionReport(
    patientName = patient.fullName,
    period = period,
    issuedOn = issuedOn,
    lines = sessions
        .filter { it.status in REPORTED_STATUSES }
        .filter { period == null || YearMonth.from(it.startsAt) == period }
        .sortedBy(Session::startsAt)
        .map { session ->
            SessionReport.Line(
                startsAt = session.startsAt,
                status = session.status,
                chargedCents = if (session.status.billable) session.priceCents else 0,
                paidOn = session.paidOn,
            )
        },
)
