package com.example.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

enum class Screen {
    Login,
    Dashboard,
    Patients,
    Medicines,
    Members,
    EngagementAnalytics
}

data class ToastMessage(
    val message: String,
    val type: String = "success" // "success", "error", "info", "warning"
)

data class LiveAlert(
    val id: String = UUID.randomUUID().toString(),
    val message: String,
    val type: String, // "warning", "info", "danger", "success"
    val actionType: String, // "REFILL_MEDICINE", "PREScribe", "MEMBER_CHECK"
    val targetId: String,
    val quantity: Int = 0
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: AppRepository

    // --- Flows from Room ---
    val patients: StateFlow<List<Patient>>
    val medicines: StateFlow<List<Medicine>>
    val members: StateFlow<List<Member>>
    val notifications: StateFlow<List<AppNotification>>
    val engagementLogs: StateFlow<List<EngagementLog>>

    // --- UI States ---
    var currentScreen by mutableStateOf(Screen.Login)
    var isLoggedIn by mutableStateOf(false)
    var loggedInUser by mutableStateOf("Admin")

    // Theme state
    var isDarkTheme by mutableStateOf(true)

    // Search & Filter state
    var patientSearchQuery by mutableStateOf("")
    var patientGenderTab by mutableStateOf("Putra") // "Putra" or "Putri"

    var medicineSearchQuery by mutableStateOf("")
    var medicineGenderTab by mutableStateOf("Putra") // "Putra" or "Putri"

    var memberSearchQuery by mutableStateOf("")

    // Active Forms
    var editingPatientId by mutableStateOf<String?>(null)
    var editingMedicineId by mutableStateOf<String?>(null)
    var editingMemberId by mutableStateOf<String?>(null)

    // Interactive Notifications States
    var activeToast by mutableStateOf<ToastMessage?>(null)
    var activeLiveAlert by mutableStateOf<LiveAlert?>(null)

    // Engagement Metrics State (computed and logged)
    var sessionSeconds by mutableStateOf(0)
    var engagementScore by mutableStateOf(0)
    
    // Connectivity Simulation
    var syncStatus by mutableStateOf("offline") // "offline", "connecting", "online"

    private var timerJob: Job? = null
    private var alertSimulationJob: Job? = null

    init {
        val database = AppDatabase.getDatabase(application)
        repository = AppRepository(database.appDao())

        patients = repository.allPatients.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
        medicines = repository.allMedicines.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
        members = repository.allMembers.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
        notifications = repository.allNotifications.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
        engagementLogs = repository.allEngagementLogs.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

        // Prepopulate data if empty
        viewModelScope.launch {
            patients.collect { list ->
                if (list.isEmpty()) {
                    prepopulateDefaultData()
                }
            }
        }

        // Calculate engagement score from saved logs
        viewModelScope.launch {
            engagementLogs.collect { logs ->
                engagementScore = logs.sumOf { it.scoreWeight }
            }
        }
    }

    private fun startSessionTimer() {
        timerJob?.cancel()
        sessionSeconds = 0
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                sessionSeconds++
            }
        }
    }

    private fun stopSessionTimer() {
        timerJob?.cancel()
    }

    fun startLiveAlertSimulation() {
        alertSimulationJob?.cancel()
        alertSimulationJob = viewModelScope.launch {
            delay(15000) // Initial delay
            while (true) {
                if (isLoggedIn) {
                    triggerRandomAlert()
                }
                delay(45000) // Trigger alert every 45 seconds to keep it interactive
            }
        }
    }

    fun stopLiveAlertSimulation() {
        alertSimulationJob?.cancel()
    }

    private fun triggerRandomAlert() {
        val currentPatients = patients.value
        val currentMedicines = medicines.value
        val currentMembers = members.value

        if (currentPatients.isEmpty() || currentMedicines.isEmpty()) return

        val rand = Random()
        when (rand.nextInt(3)) {
            0 -> {
                // Patient needs medicine alert
                val patient = currentPatients[rand.nextInt(currentPatients.size)]
                val medicine = currentMedicines[rand.nextInt(currentMedicines.size)]
                activeLiveAlert = LiveAlert(
                    message = "⚠️ Darurat: Mahasantri ${patient.namaLengkap} (${patient.gedung}) memerlukan obat ${medicine.namaObat} segera!",
                    type = "warning",
                    actionType = "PREScribe",
                    targetId = "${patient.id}|${medicine.id}",
                    quantity = 1
                )
                triggerSystemNotification("Permintaan Obat Pasien", "success")
            }
            1 -> {
                // Low medicine stock alert
                val medicine = currentMedicines[rand.nextInt(currentMedicines.size)]
                activeLiveAlert = LiveAlert(
                    message = "🚨 Kritis: Stok obat ${medicine.namaObat} di Apotek ${medicine.tipe} menipis (${medicine.stok} unit tersisa)!",
                    type = "danger",
                    actionType = "REFILL_MEDICINE",
                    targetId = medicine.id,
                    quantity = 50
                )
                triggerSystemNotification("Persediaan Menipis", "warning")
            }
            2 -> {
                // Member verification request
                if (currentMembers.isNotEmpty()) {
                    val member = currentMembers[rand.nextInt(currentMembers.size)]
                    activeLiveAlert = LiveAlert(
                        message = "⏰ Jadwal Cek: Petugas ${member.nama} (${member.jabatan}) perlu melakukan inspeksi kesehatan harian.",
                        type = "info",
                        actionType = "MEMBER_CHECK",
                        targetId = member.id
                    )
                    triggerSystemNotification("Tugas Piket Harian", "info")
                }
            }
        }
    }

    private fun triggerSystemNotification(title: String, type: String) {
        viewModelScope.launch {
            val format = SimpleDateFormat("HH:mm", Locale.getDefault())
            val timeString = format.format(Date())
            repository.insertNotification(
                AppNotification(
                    message = "$title: ${activeLiveAlert?.message ?: ""}",
                    type = type,
                    time = timeString,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    fun showToast(message: String, type: String = "success") {
        activeToast = ToastMessage(message, type)
        viewModelScope.launch {
            delay(3000)
            if (activeToast?.message == message) {
                activeToast = null
            }
        }
    }

    // --- ENGAGEMENT TRACKING ENGINE ---
    fun logEngagement(type: String, desc: String, score: Int) {
        viewModelScope.launch {
            repository.insertEngagementLog(
                EngagementLog(
                    eventType = type,
                    description = desc,
                    timestamp = System.currentTimeMillis(),
                    scoreWeight = score
                )
            )
        }
    }

    // --- ACTIONS FOR LIVE ALERT ---
    fun dismissAlert() {
        activeLiveAlert?.let {
            logEngagement("NOTIF_DISMISS", "Mengabaikan alert: ${it.message}", 2)
            showToast("Alert diabaikan.", "info")
        }
        activeLiveAlert = null
    }

    fun handleAlert() {
        val alert = activeLiveAlert ?: return
        viewModelScope.launch {
            when (alert.actionType) {
                "REFILL_MEDICINE" -> {
                    // Refill stock
                    val medId = alert.targetId
                    val meds = medicines.value
                    val targetMed = meds.find { it.id == medId }
                    if (targetMed != null) {
                        val updated = targetMed.copy(stok = targetMed.stok + alert.quantity)
                        repository.insertMedicine(updated)
                        logEngagement("ALERT_RESOLVED", "Mengisi stok ${targetMed.namaObat} sebanyak ${alert.quantity} unit", 15)
                        showToast("Stok ${targetMed.namaObat} berhasil ditambah ${alert.quantity} unit!", "success")
                        
                        val format = SimpleDateFormat("HH:mm", Locale.getDefault())
                        repository.insertNotification(
                            AppNotification(
                                message = "Stok ${targetMed.namaObat} diisi ulang ${alert.quantity} unit.",
                                type = "success",
                                time = format.format(Date()),
                                timestamp = System.currentTimeMillis()
                            )
                        )
                    }
                }
                "PREScribe" -> {
                    // Give patient medicine
                    val parts = alert.targetId.split("|")
                    if (parts.size == 2) {
                        val patId = parts[0]
                        val medId = parts[1]
                        val targetPatient = patients.value.find { it.id == patId }
                        val targetMed = medicines.value.find { it.id == medId }

                        if (targetPatient != null && targetMed != null) {
                            if (targetMed.stok > 0) {
                                val updatedMed = targetMed.copy(stok = targetMed.stok - 1)
                                repository.insertMedicine(updatedMed)
                                logEngagement("ALERT_RESOLVED", "Memberikan ${targetMed.namaObat} ke pasien ${targetPatient.namaLengkap}", 15)
                                showToast("Obat ${targetMed.namaObat} berhasil diserahkan ke ${targetPatient.namaLengkap}!", "success")

                                val format = SimpleDateFormat("HH:mm", Locale.getDefault())
                                repository.insertNotification(
                                    AppNotification(
                                        message = "Pemberian obat ${targetMed.namaObat} ke ${targetPatient.namaLengkap} terverifikasi.",
                                        type = "success",
                                        time = format.format(Date()),
                                        timestamp = System.currentTimeMillis()
                                    )
                                )
                            } else {
                                showToast("Stok obat ${targetMed.namaObat} habis! Silakan isi ulang dahulu.", "error")
                            }
                        }
                    }
                }
                "MEMBER_CHECK" -> {
                    val targetMember = members.value.find { it.id == alert.targetId }
                    if (targetMember != null) {
                        logEngagement("ALERT_RESOLVED", "Piket diverifikasi untuk petugas ${targetMember.nama}", 15)
                        showToast("Inspeksi kesehatan oleh ${targetMember.nama} berhasil diverifikasi!", "success")

                        val format = SimpleDateFormat("HH:mm", Locale.getDefault())
                        repository.insertNotification(
                            AppNotification(
                                message = "Piket harian ${targetMember.nama} diverifikasi.",
                                type = "info",
                                time = format.format(Date()),
                                timestamp = System.currentTimeMillis()
                            )
                        )
                    }
                }
            }
            activeLiveAlert = null
        }
    }

    // --- AUTHENTICATION ---
    fun login(user: String, pass: String): Boolean {
        if (user == "admin" && pass == "ritmacare2026") {
            isLoggedIn = true
            loggedInUser = "Admin"
            currentScreen = Screen.Dashboard
            startSessionTimer()
            startLiveAlertSimulation()
            logEngagement("LOGIN", "Admin berhasil masuk ke dalam sistem", 5)
            showToast("Selamat datang di Ritma Care Link!", "success")
            simulateCloudSync()
            return true
        } else {
            showToast("Username atau password salah!", "error")
            return false
        }
    }

    fun logout() {
        logEngagement("LOGIN", "Admin keluar dari sistem", 2)
        isLoggedIn = false
        currentScreen = Screen.Login
        stopSessionTimer()
        stopLiveAlertSimulation()
        showToast("Berhasil keluar dari sistem.", "info")
    }

    // --- NAVIGATION ---
    fun navigateTo(screen: Screen) {
        if (currentScreen != screen) {
            currentScreen = screen
            logEngagement("TAB_SWITCH", "Membuka layar ${screen.name}", 1)
        }
    }

    // --- RESET DATA ---
    fun resetToDefaults() {
        viewModelScope.launch {
            repository.deleteAllPatients()
            repository.deleteAllMedicines()
            repository.deleteAllMembers()
            repository.deleteAllNotifications()
            repository.deleteAllEngagementLogs()
            prepopulateDefaultData()
            logEngagement("DB_WRITE", "Melakukan reset basis data ke kondisi bawaan", 10)
            showToast("Database berhasil di-reset ke data simulasi harian.", "success")
        }
    }

    fun simulateCloudSync() {
        viewModelScope.launch {
            syncStatus = "connecting"
            delay(2000)
            syncStatus = "online"
            showToast("Koneksi cloud disinkronkan.", "success")
            logEngagement("DB_WRITE", "Sinkronisasi database dengan cloud", 3)
            delay(1500)
            syncStatus = "offline" // back to local simulation
        }
    }

    // --- CRUD: PATIENTS ---
    fun savePatient(
        id: String?,
        nama: String,
        gedung: String,
        kamar: String,
        semester: String,
        obat: String,
        pj: String,
        tipe: String
    ) {
        viewModelScope.launch {
            val format = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val dateStr = format.format(Date())

            val patient = Patient(
                id = id ?: ("RM-" + (1000 + Random().nextInt(9000))),
                noRM = id ?: ("RM-" + (1000 + Random().nextInt(9000))),
                namaLengkap = nama,
                gedung = gedung,
                noKamar = kamar,
                semester = semester,
                obat = obat,
                namaPJ = pj,
                tanggalGabung = dateStr,
                tipe = tipe
            )
            repository.insertPatient(patient)
            editingPatientId = null
            
            val logMsg = if (id == null) "Menambahkan pasien baru: $nama" else "Mengubah profil pasien: $nama"
            logEngagement("DB_WRITE", logMsg, 10)
            showToast("Pasien $nama berhasil disimpan!", "success")

            val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
            repository.insertNotification(
                AppNotification(
                    message = "Rekam Medis: $nama (${patient.noRM}) disimpan.",
                    type = "success",
                    time = timeFormat.format(Date()),
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    fun deletePatient(patient: Patient) {
        viewModelScope.launch {
            repository.deletePatientById(patient.id)
            logEngagement("DB_WRITE", "Menghapus rekam medis pasien ${patient.namaLengkap}", 10)
            showToast("Rekam medis ${patient.namaLengkap} dihapus.", "error")
        }
    }

    // --- CRUD: MEDICINES ---
    fun saveMedicine(
        id: String?,
        kode: String,
        nama: String,
        kategori: String,
        stok: Int,
        kadaluarsa: String,
        tipe: String
    ) {
        viewModelScope.launch {
            val medicine = Medicine(
                id = id ?: ("OBT-" + (100 + Random().nextInt(900))),
                kodeObat = kode,
                namaObat = nama,
                kategori = kategori,
                stok = stok,
                kadaluarsa = if (kadaluarsa.isEmpty()) "—" else kadaluarsa,
                tipe = tipe
            )
            repository.insertMedicine(medicine)
            editingMedicineId = null

            val logMsg = if (id == null) "Menambahkan obat baru: $nama" else "Mengubah informasi obat: $nama"
            logEngagement("DB_WRITE", logMsg, 10)
            showToast("Obat $nama berhasil disimpan!", "success")

            val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
            repository.insertNotification(
                AppNotification(
                    message = "Apotek: Obat $nama (${kode}) diperbarui.",
                    type = "success",
                    time = timeFormat.format(Date()),
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    fun adjustStock(medicine: Medicine, delta: Int) {
        viewModelScope.launch {
            val newStock = (medicine.stok + delta).coerceAtLeast(0)
            repository.insertMedicine(medicine.copy(stok = newStock))
            
            if (newStock < 10) {
                triggerSystemNotification("Peringatan: Stok obat ${medicine.namaObat} menipis", "warning")
            }
            logEngagement("DB_WRITE", "Mengatur stok ${medicine.namaObat} menjadi $newStock unit", 5)
        }
    }

    fun deleteMedicine(medicine: Medicine) {
        viewModelScope.launch {
            repository.deleteMedicineById(medicine.id)
            logEngagement("DB_WRITE", "Menghapus obat ${medicine.namaObat} dari inventori", 10)
            showToast("Obat ${medicine.namaObat} dihapus.", "error")
        }
    }

    // --- CRUD: MEMBERS ---
    fun saveMember(
        id: String?,
        nama: String,
        jabatan: String,
        departemen: String,
        email: String,
        telepon: String,
        status: String
    ) {
        viewModelScope.launch {
            val format = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val dateStr = format.format(Date())

            val member = Member(
                id = id ?: ("STF-" + (100 + Random().nextInt(900))),
                nama = nama,
                jabatan = jabatan,
                departemen = departemen,
                email = email,
                telepon = telepon,
                status = status,
                tanggalGabung = dateStr
            )
            repository.insertMember(member)
            editingMemberId = null

            val logMsg = if (id == null) "Menambahkan anggota baru: $nama" else "Mengubah profil anggota: $nama"
            logEngagement("DB_WRITE", logMsg, 10)
            showToast("Anggota $nama berhasil disimpan!", "success")
        }
    }

    fun deleteMember(member: Member) {
        viewModelScope.launch {
            repository.deleteMemberById(member.id)
            logEngagement("DB_WRITE", "Mengeluarkan anggota ${member.nama}", 10)
            showToast("Anggota ${member.nama} dikeluarkan.", "error")
        }
    }

    fun clearNotifications() {
        viewModelScope.launch {
            repository.deleteAllNotifications()
            logEngagement("NOTIF_DISMISS", "Membersihkan daftar pemberitahuan", 2)
            showToast("Semua pemberitahuan dibersihkan.", "info")
        }
    }

    // --- IMPORT CSV/JSON LOGIC ---
    fun parseAndImportData(fileContent: String, fileName: String) {
        viewModelScope.launch {
            try {
                if (fileContent.trim().startsWith("{") || fileContent.trim().startsWith("[")) {
                    // Parse as JSON
                    val json = fileContent.trim()
                    if (json.startsWith("{")) {
                        val obj = JSONObject(json)
                        if (obj.has("patients")) {
                            val arr = obj.getJSONArray("patients")
                            importPatientsJson(arr)
                        }
                        if (obj.has("medicines")) {
                            val arr = obj.getJSONArray("medicines")
                            importMedicinesJson(arr)
                        }
                        if (obj.has("members")) {
                            val arr = obj.getJSONArray("members")
                            importMembersJson(arr)
                        }
                    } else {
                        // Flat array
                        val arr = JSONArray(json)
                        if (arr.length() > 0) {
                            val first = arr.getJSONObject(0)
                            if (first.has("noRM") || first.has("namaLengkap")) {
                                importPatientsJson(arr)
                            } else if (first.has("kodeObat") || first.has("namaObat")) {
                                importMedicinesJson(arr)
                            } else {
                                importMembersJson(arr)
                            }
                        }
                    }
                } else {
                    // Parse as CSV
                    parseCSV(fileContent)
                }
                logEngagement("DB_WRITE", "Mengimpor data dari berkas $fileName", 15)
                showToast("Berkas $fileName berhasil diimpor & disinkronkan!", "success")
            } catch (e: Exception) {
                showToast("Format berkas tidak valid atau tidak terbaca.", "error")
            }
        }
    }

    private suspend fun importPatientsJson(arr: JSONArray) {
        val list = mutableListOf<Patient>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val id = if (o.has("id")) o.getString("id") else "RM-" + (1000 + Random().nextInt(9000))
            list.add(
                Patient(
                    id = id,
                    noRM = if (o.has("noRM")) o.getString("noRM") else id,
                    namaLengkap = o.getString("namaLengkap"),
                    gedung = if (o.has("gedung")) o.getString("gedung") else "Gedung Utama",
                    noKamar = if (o.has("noKamar")) o.getString("noKamar") else "Umum",
                    semester = if (o.has("semester")) o.getString("semester") else "Semester 4",
                    obat = if (o.has("obat")) o.getString("obat") else "Tidak ada",
                    namaPJ = if (o.has("namaPJ")) o.getString("namaPJ") else "Petugas Jaga",
                    tanggalGabung = if (o.has("tanggalGabung")) o.getString("tanggalGabung") else SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()),
                    tipe = if (o.has("tipe")) o.getString("tipe") else "Putra"
                )
            )
        }
        repository.insertPatientsBatch(list)
    }

    private suspend fun importMedicinesJson(arr: JSONArray) {
        val list = mutableListOf<Medicine>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val id = if (o.has("id")) o.getString("id") else "OBT-" + (100 + Random().nextInt(900))
            list.add(
                Medicine(
                    id = id,
                    kodeObat = if (o.has("kodeObat")) o.getString("kodeObat") else "OBT-GEN",
                    namaObat = o.getString("namaObat"),
                    kategori = if (o.has("kategori")) o.getString("kategori") else "Tablet",
                    stok = if (o.has("stok")) o.getInt("stok") else 0,
                    kadaluarsa = if (o.has("kadaluarsa")) o.getString("kadaluarsa") else "—",
                    tipe = if (o.has("tipe")) o.getString("tipe") else "Putra"
                )
            )
        }
        repository.insertMedicinesBatch(list)
    }

    private suspend fun importMembersJson(arr: JSONArray) {
        val list = mutableListOf<Member>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val id = if (o.has("id")) o.getString("id") else "STF-" + (100 + Random().nextInt(900))
            list.add(
                Member(
                    id = id,
                    nama = o.getString("nama"),
                    jabatan = if (o.has("jabatan")) o.getString("jabatan") else "Tim Kesehatan",
                    departemen = if (o.has("departemen")) o.getString("departemen") else "Umum",
                    email = if (o.has("email")) o.getString("email") else "—",
                    telepon = if (o.has("telepon")) o.getString("telepon") else "—",
                    status = if (o.has("status")) o.getString("status") else "Aktif",
                    tanggalGabung = if (o.has("tanggalGabung")) o.getString("tanggalGabung") else SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                )
            )
        }
        repository.insertMembersBatch(list)
    }

    private suspend fun parseCSV(text: String) {
        val lines = text.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size < 2) return

        val headers = lines[0].split(",").map { it.replace("\"", "").trim() }
        
        // Let's detect which entity this is
        val isPatient = headers.any { it in listOf("namaLengkap", "noKamar", "noRM") }
        val isMedicine = headers.any { it in listOf("kodeObat", "namaObat", "stok") }
        val isMember = headers.any { it in listOf("nama", "jabatan", "departemen") }

        if (isPatient) {
            val list = mutableListOf<Patient>()
            for (i in 1 until lines.size) {
                val row = lines[i].split(",").map { it.replace("\"", "").trim() }
                if (row.size < headers.size) continue
                val genId = "RM-" + (1000 + Random().nextInt(9000))
                list.add(
                    Patient(
                        id = getCsvVal(headers, row, "id", genId),
                        noRM = getCsvVal(headers, row, "noRM", genId),
                        namaLengkap = getCsvVal(headers, row, "namaLengkap", "Tanpa Nama"),
                        gedung = getCsvVal(headers, row, "gedung", "Gedung Utama"),
                        noKamar = getCsvVal(headers, row, "noKamar", "Umum"),
                        semester = getCsvVal(headers, row, "semester", "Semester 4"),
                        obat = getCsvVal(headers, row, "obat", "Tidak ada"),
                        namaPJ = getCsvVal(headers, row, "namaPJ", "Petugas Jaga"),
                        tanggalGabung = getCsvVal(headers, row, "tanggalGabung", SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())),
                        tipe = getCsvVal(headers, row, "tipe", "Putra")
                    )
                )
            }
            repository.insertPatientsBatch(list)
        } else if (isMedicine) {
            val list = mutableListOf<Medicine>()
            for (i in 1 until lines.size) {
                val row = lines[i].split(",").map { it.replace("\"", "").trim() }
                if (row.size < headers.size) continue
                val genId = "OBT-" + (100 + Random().nextInt(900))
                list.add(
                    Medicine(
                        id = getCsvVal(headers, row, "id", genId),
                        kodeObat = getCsvVal(headers, row, "kodeObat", "OBT-GEN"),
                        namaObat = getCsvVal(headers, row, "namaObat", "Obat Baru"),
                        kategori = getCsvVal(headers, row, "kategori", "Tablet"),
                        stok = getCsvVal(headers, row, "stok", "0").toIntOrNull() ?: 0,
                        kadaluarsa = getCsvVal(headers, row, "kadaluarsa", "—"),
                        tipe = getCsvVal(headers, row, "tipe", "Putra")
                    )
                )
            }
            repository.insertMedicinesBatch(list)
        } else if (isMember) {
            val list = mutableListOf<Member>()
            for (i in 1 until lines.size) {
                val row = lines[i].split(",").map { it.replace("\"", "").trim() }
                if (row.size < headers.size) continue
                val genId = "STF-" + (100 + Random().nextInt(900))
                list.add(
                    Member(
                        id = getCsvVal(headers, row, "id", genId),
                        nama = getCsvVal(headers, row, "nama", "Anggota Baru"),
                        jabatan = getCsvVal(headers, row, "jabatan", "Tim Kesehatan"),
                        departemen = getCsvVal(headers, row, "departemen", "Umum"),
                        email = getCsvVal(headers, row, "email", "—"),
                        telepon = getCsvVal(headers, row, "telepon", "—"),
                        status = getCsvVal(headers, row, "status", "Aktif"),
                        tanggalGabung = getCsvVal(headers, row, "tanggalGabung", SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()))
                    )
                )
            }
            repository.insertMembersBatch(list)
        }
    }

    private fun getCsvVal(headers: List<String>, row: List<String>, key: String, default: String): String {
        val idx = headers.indexOf(key)
        if (idx != -1 && idx < row.size) return row[idx]
        return default
    }

    // --- PREPOPULATE DATA ---
    private suspend fun prepopulateDefaultData() {
        val defaultPatients = listOf(
            Patient("RM-1024", "RM-1024", "Ahmad Fauzi", "Gedung Al-Azhar", "Kamar 102", "Semester 4", "Paracetamol, Vitamin C", "Siti Rahma", "2026-06-15", "Putra"),
            Patient("RM-3041", "RM-3041", "Muhammad Ridwan", "Gedung Al-Azhar", "Kamar 205", "Semester 6", "Antasida Doen", "Siti Rahma", "2026-06-25", "Putra"),
            Patient("RM-5829", "RM-5829", "Dewi Lestari", "Asrama Khadijah", "Kamar A-03", "Semester 2", "Amoxicillin", "Budi Santoso", "2026-06-20", "Putri"),
            Patient("RM-9921", "RM-9921", "Siti Aminah", "Asrama Khadijah", "Kamar B-201", "Semester 8", "Vitamin B Complex", "Rian Hidayat", "2026-06-27", "Putri")
        )

        val defaultMedicines = listOf(
            Medicine("OBT-101", "OBT-101", "Paracetamol 500mg", "Tablet", 45, "2028-12-12", "Putra"),
            Medicine("OBT-103", "OBT-103", "Antasida Doen", "Tablet", 15, "2027-10-22", "Putra"),
            Medicine("OBT-105", "OBT-105", "Vitamin C 500mg", "Tablet", 120, "2029-01-01", "Putra"),
            Medicine("OBT-102", "OBT-102", "Amoxicillin 500mg", "Kapsul", 8, "2027-05-18", "Putri"),
            Medicine("OBT-104", "OBT-104", "OBH Sirup 100ml", "Sirup", 5, "2026-05-05", "Putri")
        )

        val defaultMembers = listOf(
            Member("STF-201", "Siti Rahma", "Apoteker Kepala", "Farmasi", "siti.rahma@ritma.com", "081234567890", "Aktif", "2025-01-10"),
            Member("STF-202", "Budi Santoso", "Perawat Jaga", "Poli Umum", "budi.s@ritma.com", "081298765432", "Aktif", "2025-03-15"),
            Member("STF-203", "Rian Hidayat", "Staf Medis", "IGD", "rian.h@ritma.com", "081345678901", "Aktif", "2025-06-20")
        )

        repository.insertPatientsBatch(defaultPatients)
        repository.insertMedicinesBatch(defaultMedicines)
        repository.insertMembersBatch(defaultMembers)

        val format = SimpleDateFormat("HH:mm", Locale.getDefault())
        repository.insertNotification(
            AppNotification(
                message = "Sistem Ritma Care Link diaktifkan. Data simulasi dimuat.",
                type = "info",
                time = format.format(Date()),
                timestamp = System.currentTimeMillis()
            )
        )
    }

    override fun onCleared() {
        super.onCleared()
        stopSessionTimer()
        stopLiveAlertSimulation()
    }
}
