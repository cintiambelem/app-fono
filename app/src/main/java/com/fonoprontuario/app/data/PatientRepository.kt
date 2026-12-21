package com.fonoprontuario.app.data

import com.fonoprontuario.app.domain.Patient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PatientRepository(private val patientDao: PatientDao) {

    fun observeAll(): Flow<List<Patient>> =
        patientDao.observeAll().map { patients -> patients.map(PatientEntity::toDomain) }

    fun observe(id: Long): Flow<Patient?> = patientDao.observe(id).map { it?.toDomain() }

    suspend fun save(patient: Patient) {
        if (patient.id == 0L) patientDao.insert(patient.toEntity()) else patientDao.update(patient.toEntity())
    }

    suspend fun setArchived(id: Long, archived: Boolean) = patientDao.setArchived(id, archived)
}
