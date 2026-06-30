package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "patients")
data class Patient(
    @PrimaryKey val id: String,
    val noRM: String,
    val namaLengkap: String,
    val gedung: String,
    val noKamar: String,
    val semester: String,
    val obat: String,
    val namaPJ: String,
    val tanggalGabung: String,
    val tipe: String // "Putra" or "Putri"
)

@Entity(tableName = "medicines")
data class Medicine(
    @PrimaryKey val id: String,
    val kodeObat: String,
    val namaObat: String,
    val kategori: String,
    val stok: Int,
    val kadaluarsa: String,
    val tipe: String // "Putra" or "Putri"
)

@Entity(tableName = "members")
data class Member(
    @PrimaryKey val id: String,
    val nama: String,
    val jabatan: String,
    val departemen: String,
    val email: String,
    val telepon: String,
    val status: String, // "Aktif" or "Non-aktif"
    val tanggalGabung: String
)

@Entity(tableName = "app_notifications")
data class AppNotification(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val message: String,
    val type: String, // "success", "info", "warning", "error"
    val time: String, // e.g., "15:30"
    val timestamp: Long,
    val handled: Boolean = false
)

@Entity(tableName = "engagement_logs")
data class EngagementLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventType: String, // "TAB_SWITCH", "DB_WRITE", "SEARCH", "ALERT_RESOLVED", "LOGIN", "NOTIF_DISMISS"
    val description: String,
    val timestamp: Long,
    val scoreWeight: Int
)
