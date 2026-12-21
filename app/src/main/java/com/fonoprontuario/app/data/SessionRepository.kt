package com.fonoprontuario.app.data

import android.net.Uri
import com.fonoprontuario.app.domain.Appointment
import com.fonoprontuario.app.domain.Attachment
import com.fonoprontuario.app.domain.AttachmentType
import com.fonoprontuario.app.domain.Session
import com.fonoprontuario.app.domain.SessionStatus
import com.fonoprontuario.app.domain.SessionWithPatient
import com.fonoprontuario.app.domain.overlaps
import com.fonoprontuario.app.domain.updatedWith
import com.fonoprontuario.app.domain.withStatus
import com.fonoprontuario.app.reminder.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

class SessionRepository(
    private val sessionDao: SessionDao,
    private val attachmentDao: AttachmentDao,
    private val attachmentStore: AttachmentStore,
    private val reminderScheduler: ReminderScheduler,
) {
    fun observe(id: Long): Flow<SessionWithPatient?> = sessionDao.observe(id).map { it?.toDomain() }

    fun observeBetween(from: LocalDateTime, until: LocalDateTime): Flow<List<SessionWithPatient>> =
        sessionDao.observeBetween(from, until).map { rows -> rows.map(SessionWithPatientRow::toDomain) }

    fun observeByPatient(patientId: Long): Flow<List<Session>> =
        sessionDao.observeByPatient(patientId).map { rows -> rows.map(SessionEntity::toDomain) }

    fun observeOpenDebts(): Flow<List<Session>> =
        sessionDao.observeOpenDebts().map { rows -> rows.map(SessionEntity::toDomain) }

    fun observeAttachments(sessionId: Long): Flow<List<Attachment>> =
        attachmentDao.observeBySession(sessionId).map { rows -> rows.map(AttachmentEntity::toDomain) }

    suspend fun find(id: Long): Session? = sessionDao.find(id)?.toDomain()

    suspend fun findConflicts(appointments: List<Appointment>, ignoredSessionId: Long?): List<SessionWithPatient> =
        appointments.flatMap { appointment ->
            val day = appointment.startsAt.toLocalDate()
            sessionDao
                .findBetween(day.minusDays(1).atStartOfDay(), day.plusDays(2).atStartOfDay())
                .map(SessionWithPatientRow::toDomain)
                .filter { it.session.id != ignoredSessionId && it.session.overlaps(appointment) }
        }.distinctBy { it.session.id }

    suspend fun schedule(patientId: Long, appointments: List<Appointment>) {
        sessionDao.insertAll(
            appointments.map {
                Session(
                    patientId = patientId,
                    startsAt = it.startsAt,
                    durationMinutes = it.durationMinutes,
                    priceCents = it.priceCents,
                ).toEntity()
            },
        )
        reminderScheduler.scheduleNext()
    }

    suspend fun updateAppointment(id: Long, appointment: Appointment) =
        modify(id) { it.updatedWith(appointment) }

    suspend fun changeStatus(id: Long, status: SessionStatus) = modify(id) { it.withStatus(status) }

    suspend fun updateEvolution(id: Long, evolution: String) = sessionDao.updateEvolution(id, evolution)

    suspend fun markPaid(ids: List<Long>, paidOn: LocalDate) = sessionDao.markPaid(ids, paidOn)

    suspend fun clearPayment(id: Long) = sessionDao.clearPayment(id)

    /** Rows go first: an orphan file is harmless, while a row without its file is a broken record. */
    suspend fun delete(id: Long) {
        val attachments = attachmentDao.findBySession(id)
        sessionDao.delete(id)
        attachments.forEach { attachmentStore.delete(it.fileName) }
        reminderScheduler.scheduleNext()
    }

    suspend fun importAttachment(sessionId: Long, type: AttachmentType, source: Uri) =
        register(sessionId, type, attachmentStore.import(source, type))

    suspend fun addRecording(sessionId: Long, recording: File) =
        register(sessionId, AttachmentType.AUDIO, recording.name)

    suspend fun deleteAttachment(attachment: Attachment) {
        attachmentDao.delete(attachment.id)
        attachmentStore.delete(attachment.fileName)
    }

    private suspend fun register(sessionId: Long, type: AttachmentType, fileName: String) =
        attachmentDao.insert(
            Attachment(
                sessionId = sessionId,
                type = type,
                fileName = fileName,
                createdAt = LocalDateTime.now(),
            ).toEntity(),
        )

    private suspend fun modify(id: Long, change: (Session) -> Session) {
        val session = sessionDao.find(id)?.toDomain() ?: return
        sessionDao.update(change(session).toEntity())
        reminderScheduler.scheduleNext()
    }
}
