package com.fonoprontuario.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

private const val SESSION_WITH_PATIENT =
    "SELECT s.*, p.full_name AS patient_name FROM sessions s JOIN patients p ON p.id = s.patient_id"

@Dao
interface PatientDao {
    @Query("SELECT * FROM patients ORDER BY full_name COLLATE NOCASE")
    fun observeAll(): Flow<List<PatientEntity>>

    @Query("SELECT * FROM patients WHERE id = :id")
    fun observe(id: Long): Flow<PatientEntity?>

    @Insert
    suspend fun insert(patient: PatientEntity): Long

    @Update
    suspend fun update(patient: PatientEntity)

    @Query("UPDATE patients SET archived = :archived WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean)
}

@Dao
interface SessionDao {
    @Query("$SESSION_WITH_PATIENT WHERE s.id = :id")
    fun observe(id: Long): Flow<SessionWithPatientRow?>

    @Query("$SESSION_WITH_PATIENT WHERE s.starts_at >= :from AND s.starts_at < :until ORDER BY s.starts_at")
    fun observeBetween(from: LocalDateTime, until: LocalDateTime): Flow<List<SessionWithPatientRow>>

    @Query("SELECT * FROM sessions WHERE patient_id = :patientId ORDER BY starts_at DESC")
    fun observeByPatient(patientId: Long): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions WHERE paid_on IS NULL AND status IN ('ATTENDED', 'MISSED_CHARGED')")
    fun observeOpenDebts(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun find(id: Long): SessionEntity?

    @Query("$SESSION_WITH_PATIENT WHERE s.starts_at >= :from AND s.starts_at < :until ORDER BY s.starts_at")
    suspend fun findBetween(from: LocalDateTime, until: LocalDateTime): List<SessionWithPatientRow>

    @Query(
        "$SESSION_WITH_PATIENT WHERE s.status = 'SCHEDULED' AND s.reminder_sent = 0 " +
            "AND s.starts_at > :after AND s.starts_at <= :until ORDER BY s.starts_at",
    )
    suspend fun findPendingReminders(after: LocalDateTime, until: LocalDateTime): List<SessionWithPatientRow>

    @Query(
        "SELECT MIN(starts_at) FROM sessions " +
            "WHERE status = 'SCHEDULED' AND reminder_sent = 0 AND starts_at > :after",
    )
    suspend fun findNextStart(after: LocalDateTime): LocalDateTime?

    @Insert
    suspend fun insertAll(sessions: List<SessionEntity>)

    @Update
    suspend fun update(session: SessionEntity)

    /** Runs in one transaction, so text autosaved in the meantime is not overwritten. */
    @Transaction
    suspend fun modify(id: Long, change: (SessionEntity) -> SessionEntity) {
        find(id)?.let { update(change(it)) }
    }

    @Query("UPDATE sessions SET evolution = :evolution WHERE id = :id")
    suspend fun updateEvolution(id: Long, evolution: String)

    @Query("UPDATE sessions SET reminder_sent = 1 WHERE id IN (:ids)")
    suspend fun markReminded(ids: List<Long>)

    @Query(
        "UPDATE sessions SET paid_on = :paidOn " +
            "WHERE id IN (:ids) AND paid_on IS NULL AND status IN ('ATTENDED', 'MISSED_CHARGED')",
    )
    suspend fun markPaid(ids: List<Long>, paidOn: LocalDate)

    @Query("UPDATE sessions SET paid_on = NULL WHERE id = :id")
    suspend fun clearPayment(id: Long)

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface AttachmentDao {
    @Query("SELECT * FROM attachments WHERE session_id = :sessionId ORDER BY id")
    fun observeBySession(sessionId: Long): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments WHERE session_id = :sessionId")
    suspend fun findBySession(sessionId: Long): List<AttachmentEntity>

    @Insert
    suspend fun insert(attachment: AttachmentEntity)

    @Query("DELETE FROM attachments WHERE id = :id")
    suspend fun delete(id: Long)
}

/** Dates are stored as fixed-width ISO text, so SQL comparisons follow chronological order. */
class DateConverters {
    @TypeConverter
    fun dateToText(value: LocalDate?): String? = value?.toString()

    @TypeConverter
    fun textToDate(value: String?): LocalDate? = value?.let(LocalDate::parse)

    @TypeConverter
    fun dateTimeToText(value: LocalDateTime?): String? = value?.truncatedTo(ChronoUnit.MINUTES)?.toString()

    @TypeConverter
    fun textToDateTime(value: String?): LocalDateTime? = value?.let(LocalDateTime::parse)
}

@Database(
    entities = [PatientEntity::class, SessionEntity::class, AttachmentEntity::class],
    version = AppDatabase.VERSION,
)
@TypeConverters(DateConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun patientDao(): PatientDao
    abstract fun sessionDao(): SessionDao
    abstract fun attachmentDao(): AttachmentDao

    companion object {
        const val VERSION = 1
        const val FILE_NAME = "fono.db"

        /**
         * TRUNCATE journaling keeps all committed data in one file, which the backup copies.
         * There is no destructive migration on purpose: a missing migration must fail, not wipe records.
         */
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, FILE_NAME)
                .setJournalMode(JournalMode.TRUNCATE)
                .build()
    }
}
