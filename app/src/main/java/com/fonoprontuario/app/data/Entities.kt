package com.fonoprontuario.app.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.fonoprontuario.app.domain.Attachment
import com.fonoprontuario.app.domain.AttachmentType
import com.fonoprontuario.app.domain.BillingMode
import com.fonoprontuario.app.domain.Patient
import com.fonoprontuario.app.domain.Session
import com.fonoprontuario.app.domain.SessionStatus
import com.fonoprontuario.app.domain.SessionWithPatient
import java.time.LocalDate
import java.time.LocalDateTime

@Entity(tableName = "patients")
data class PatientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    @ColumnInfo(name = "full_name") val fullName: String,
    @ColumnInfo(name = "birth_date") val birthDate: LocalDate?,
    @ColumnInfo(name = "guardian_name") val guardianName: String,
    val phone: String,
    val cpf: String,
    @ColumnInfo(name = "session_price_cents") val sessionPriceCents: Long,
    @ColumnInfo(name = "billing_mode") val billingMode: BillingMode,
    @ColumnInfo(name = "clinical_notes") val clinicalNotes: String,
    val archived: Boolean,
)

@Entity(
    tableName = "sessions",
    foreignKeys = [
        ForeignKey(
            entity = PatientEntity::class,
            parentColumns = ["id"],
            childColumns = ["patient_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("patient_id", "starts_at"), Index("starts_at")],
)
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    @ColumnInfo(name = "patient_id") val patientId: Long,
    @ColumnInfo(name = "starts_at") val startsAt: LocalDateTime,
    @ColumnInfo(name = "duration_minutes") val durationMinutes: Int,
    @ColumnInfo(name = "price_cents") val priceCents: Long,
    val status: SessionStatus,
    @ColumnInfo(name = "rescheduled_from") val rescheduledFrom: LocalDateTime?,
    @ColumnInfo(name = "paid_on") val paidOn: LocalDate?,
    val evolution: String,
    @ColumnInfo(name = "reminder_sent") val reminderSent: Boolean,
)

@Entity(
    tableName = "attachments",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("session_id")],
)
data class AttachmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    @ColumnInfo(name = "session_id") val sessionId: Long,
    val type: AttachmentType,
    @ColumnInfo(name = "file_name") val fileName: String,
    @ColumnInfo(name = "created_at") val createdAt: LocalDateTime,
)

data class SessionWithPatientRow(
    @Embedded val session: SessionEntity,
    @ColumnInfo(name = "patient_name") val patientName: String,
)

fun PatientEntity.toDomain() = Patient(
    id, fullName, birthDate, guardianName, phone, cpf, sessionPriceCents, billingMode, clinicalNotes, archived,
)

fun Patient.toEntity() = PatientEntity(
    id, fullName, birthDate, guardianName, phone, cpf, sessionPriceCents, billingMode, clinicalNotes, archived,
)

fun SessionEntity.toDomain() = Session(
    id, patientId, startsAt, durationMinutes, priceCents, status, rescheduledFrom, paidOn, evolution, reminderSent,
)

fun Session.toEntity() = SessionEntity(
    id, patientId, startsAt, durationMinutes, priceCents, status, rescheduledFrom, paidOn, evolution, reminderSent,
)

fun SessionWithPatientRow.toDomain() = SessionWithPatient(session.toDomain(), patientName)

fun AttachmentEntity.toDomain() = Attachment(id, sessionId, type, fileName, createdAt)

fun Attachment.toEntity() = AttachmentEntity(id, sessionId, type, fileName, createdAt)
