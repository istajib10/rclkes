package com.example.data

import kotlinx.coroutines.flow.Flow

class AppRepository(private val appDao: AppDao) {
    // Patients
    val allPatients: Flow<List<Patient>> = appDao.getAllPatients()
    suspend fun insertPatient(patient: Patient) = appDao.insertPatient(patient)
    suspend fun deletePatientById(id: String) = appDao.deletePatientById(id)
    suspend fun deleteAllPatients() = appDao.deleteAllPatients()
    suspend fun insertPatientsBatch(patients: List<Patient>) = appDao.insertPatientsBatch(patients)

    // Medicines
    val allMedicines: Flow<List<Medicine>> = appDao.getAllMedicines()
    suspend fun insertMedicine(medicine: Medicine) = appDao.insertMedicine(medicine)
    suspend fun deleteMedicineById(id: String) = appDao.deleteMedicineById(id)
    suspend fun deleteAllMedicines() = appDao.deleteAllMedicines()
    suspend fun insertMedicinesBatch(medicines: List<Medicine>) = appDao.insertMedicinesBatch(medicines)

    // Members
    val allMembers: Flow<List<Member>> = appDao.getAllMembers()
    suspend fun insertMember(member: Member) = appDao.insertMember(member)
    suspend fun deleteMemberById(id: String) = appDao.deleteMemberById(id)
    suspend fun deleteAllMembers() = appDao.deleteAllMembers()
    suspend fun insertMembersBatch(members: List<Member>) = appDao.insertMembersBatch(members)

    // Notifications
    val allNotifications: Flow<List<AppNotification>> = appDao.getAllNotifications()
    suspend fun insertNotification(notification: AppNotification) = appDao.insertNotification(notification)
    suspend fun deleteNotification(notification: AppNotification) = appDao.deleteNotification(notification)
    suspend fun deleteAllNotifications() = appDao.deleteAllNotifications()

    // Engagement Logs
    val allEngagementLogs: Flow<List<EngagementLog>> = appDao.getAllEngagementLogs()
    suspend fun insertEngagementLog(log: EngagementLog) = appDao.insertEngagementLog(log)
    suspend fun deleteAllEngagementLogs() = appDao.deleteAllEngagementLogs()
}
