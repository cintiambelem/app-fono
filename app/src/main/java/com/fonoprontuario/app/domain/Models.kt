package com.fonoprontuario.app.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period

enum class BillingMode { PER_SESSION, MONTHLY }

enum class SessionStatus(val billable: Boolean) {
    SCHEDULED(false),
    ATTENDED(true),
    MISSED_CHARGED(true),
    MISSED_WAIVED(false),
    CANCELLED(false),
}

enum class AttachmentType { PHOTO, AUDIO }

data class Patient(
    val id: Long = 0,
    val fullName: String,
    val birthDate: LocalDate? = null,
    val guardianName: String = "",
    val phone: String = "",
    val cpf: String = "",
    val sessionPriceCents: Long,
    val billingMode: BillingMode,
    val clinicalNotes: String = "",
    val archived: Boolean = false,
) {
    fun ageOn(date: LocalDate): Period? = birthDate?.takeIf { it <= date }?.until(date)
}

data class Session(
    val id: Long = 0,
    val patientId: Long,
    val startsAt: LocalDateTime,
    val durationMinutes: Int,
    /** Copied from the patient when scheduled, so later price changes never rewrite past debts. */
    val priceCents: Long,
    val status: SessionStatus = SessionStatus.SCHEDULED,
    val rescheduledFrom: LocalDateTime? = null,
    val paidOn: LocalDate? = null,
    val evolution: String = "",
    val reminderSent: Boolean = false,
) {
    val endsAt: LocalDateTime get() = startsAt.plusMinutes(durationMinutes.toLong())
    val isPaid: Boolean get() = paidOn != null
    val isOpenDebt: Boolean get() = status.billable && !isPaid
}

data class SessionWithPatient(
    val session: Session,
    val patientName: String,
)

data class Attachment(
    val id: Long = 0,
    val sessionId: Long,
    val type: AttachmentType,
    val fileName: String,
    val createdAt: LocalDateTime,
)

/** First letters of the first and last names, such as "AM" for "Ana Beatriz Moura". */
fun initialsOf(fullName: String): String {
    val names = fullName.split(' ').filter(String::isNotBlank)
    return listOfNotNull(names.firstOrNull(), names.drop(1).lastOrNull()).joinToString("") { it.take(1).uppercase() }
}
