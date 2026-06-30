package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    // --- Patients ---
    @Query("SELECT * FROM patients ORDER BY tanggalGabung DESC")
    fun getAllPatients(): Flow<List<Patient>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPatient(patient: Patient)

    @Query("DELETE FROM patients WHERE id = :id")
    suspend fun deletePatientById(id: String)

    @Query("DELETE FROM patients")
    suspend fun deleteAllPatients()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPatientsBatch(patients: List<Patient>)


    // --- Medicines ---
    @Query("SELECT * FROM medicines ORDER BY namaObat ASC")
    fun getAllMedicines(): Flow<List<Medicine>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedicine(medicine: Medicine)

    @Query("DELETE FROM medicines WHERE id = :id")
    suspend fun deleteMedicineById(id: String)

    @Query("DELETE FROM medicines")
    suspend fun deleteAllMedicines()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedicinesBatch(medicines: List<Medicine>)


    // --- Members ---
    @Query("SELECT * FROM members ORDER BY nama ASC")
    fun getAllMembers(): Flow<List<Member>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: Member)

    @Query("DELETE FROM members WHERE id = :id")
    suspend fun deleteMemberById(id: String)

    @Query("DELETE FROM members")
    suspend fun deleteAllMembers()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMembersBatch(members: List<Member>)


    // --- Notifications ---
    @Query("SELECT * FROM app_notifications ORDER BY timestamp DESC")
    fun getAllNotifications(): Flow<List<AppNotification>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: AppNotification)

    @Delete
    suspend fun deleteNotification(notification: AppNotification)

    @Query("DELETE FROM app_notifications")
    suspend fun deleteAllNotifications()


    // --- Engagement Logs ---
    @Query("SELECT * FROM engagement_logs ORDER BY timestamp DESC")
    fun getAllEngagementLogs(): Flow<List<EngagementLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEngagementLog(log: EngagementLog)

    @Query("DELETE FROM engagement_logs")
    suspend fun deleteAllEngagementLogs()
}
