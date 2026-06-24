package com.example.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tracking_records")
data class TrackingRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val phoneNumber: String,
    val timestamp: Long,
    val country: String,
    val countryCode: String,
    val region: String,
    val carrier: String,
    val latitude: Double,
    val longitude: Double,
    val notes: String = "",
    val signalStrength: Int = -60, // dBm
    val connectionType: String = "5G NR",
    val street: String = "",
    val houseNumber: String = ""
)
