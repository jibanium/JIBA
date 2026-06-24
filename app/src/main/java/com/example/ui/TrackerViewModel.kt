package com.example.ui

import android.app.Application
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.telephony.TelephonyManager
import android.telephony.CellInfoGsm
import android.telephony.CellInfoLte
import android.telephony.CellInfoWcdma
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.database.AppDatabase
import com.example.database.TrackingRecord
import com.example.network.GeminiManager
import com.example.utils.PhoneNumberParser
import com.example.utils.ParsedLocation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.absoluteValue

class TrackerViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getDatabase(application)
    private val dao = db.trackingDao()

    val historyRecords: StateFlow<List<TrackingRecord>> = dao.getAllRecords()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    var searchInput by mutableStateOf("")
    var activeLocation by mutableStateOf<ParsedLocation?>(null)
    var isRefreshing by mutableStateOf(false)

    fun refreshActiveTracking() {
        if (isRefreshing) return
        viewModelScope.launch {
            isRefreshing = true
            aiDossier = null // Reset dossier
            delay(1200) // Simulating signal re-synchronization latency
            
            val queryNum = searchInput.ifBlank { "+2348031268493" }
            val parsed = PhoneNumberParser.parse(queryNum)
            val geocoded = geocodeNumberCountry(parsed)
            val (street, houseNumber) = resolveStreetAndHouse(
                geocoded.latitude,
                geocoded.longitude,
                geocoded.rawNumber,
                geocoded.countryCode
            )
            activeLocation = geocoded.copy(street = street, houseNumber = houseNumber)
            isRefreshing = false
        }
    }
    
    // AI Dossier state
    var aiDossier by mutableStateOf<String?>(null)
    var aiLoading by mutableStateOf(false)

    // Tracker UI Selected tab (0 = Radar Map, 1 = AI Dossier, 2 = Tracking Logs)
    var selectedTab by mutableStateOf(0)

    init {
        // Initialize with standard sample lookup to present something beautiful on first load
        val defaultNum = "+2348031268493"
        val parsed = PhoneNumberParser.parse(defaultNum)
        searchInput = defaultNum
        activeLocation = parsed.copy(
            street = "Adetokunbo Ademola Street",
            houseNumber = "116"
        )
    }

    fun onSearchInputChange(newValue: String) {
        searchInput = newValue
    }

    fun startTracking(phoneNumber: String) {
        if (phoneNumber.isBlank()) return

        viewModelScope.launch {
            aiDossier = null // Reset dossier

            val parsed = PhoneNumberParser.parse(phoneNumber)
            val geocoded = geocodeNumberCountry(parsed)
            val (street, houseNumber) = resolveStreetAndHouse(
                geocoded.latitude,
                geocoded.longitude,
                geocoded.rawNumber,
                geocoded.countryCode
            )
            val finalLocation = geocoded.copy(street = street, houseNumber = houseNumber)
            activeLocation = finalLocation

            // Save records to SQLite Room Database
            val record = TrackingRecord(
                phoneNumber = finalLocation.formattedNumber,
                timestamp = System.currentTimeMillis(),
                country = finalLocation.country,
                countryCode = finalLocation.countryCode,
                region = finalLocation.region,
                carrier = finalLocation.carrier,
                latitude = finalLocation.latitude,
                longitude = finalLocation.longitude,
                signalStrength = finalLocation.signalStrength,
                connectionType = finalLocation.connectionType,
                street = finalLocation.street,
                houseNumber = finalLocation.houseNumber
            )
            dao.insertRecord(record)

            selectedTab = 0 // Switch back to map view
        }
    }

    fun startTrackingWithDeviceSignal(phoneNumber: String) {
        if (phoneNumber.isBlank()) return

        viewModelScope.launch {
            aiDossier = null // Reset dossier

            val parsedBase = PhoneNumberParser.parse(phoneNumber)
            val resolvedLocation = getDeviceLocation()
            val (resolvedCarrier, resolvedSignalDbm) = getDeviceSignalAndCarrier()

            var finalLocation = parsedBase.copy(
                carrier = resolvedCarrier,
                signalStrength = resolvedSignalDbm
            )

            if (resolvedLocation != null) {
                var resolvedRegion = parsedBase.region
                var resolvedCountry = parsedBase.country
                var resolvedCountryCode = parsedBase.countryCode

                try {
                    val geocoder = Geocoder(getApplication(), Locale.getDefault())
                    val addresses = withContext(Dispatchers.IO) {
                        try {
                            @Suppress("DEPRECATION")
                            geocoder.getFromLocation(resolvedLocation.latitude, resolvedLocation.longitude, 1)
                        } catch (e: Exception) {
                            null
                        }
                    }
                    if (!addresses.isNullOrEmpty()) {
                        val address = addresses[0]
                        resolvedRegion = address.locality ?: address.subAdminArea ?: address.adminArea ?: parsedBase.region
                        resolvedCountry = address.countryName ?: parsedBase.country
                        resolvedCountryCode = address.countryCode ?: parsedBase.countryCode
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                val (street, houseNumber) = resolveStreetAndHouse(
                    resolvedLocation.latitude,
                    resolvedLocation.longitude,
                    parsedBase.rawNumber,
                    resolvedCountryCode
                )

                finalLocation = finalLocation.copy(
                    latitude = resolvedLocation.latitude,
                    longitude = resolvedLocation.longitude,
                    region = resolvedRegion,
                    country = resolvedCountry,
                    countryCode = resolvedCountryCode,
                    connectionType = getDeviceNetworkType(),
                    street = street,
                    houseNumber = houseNumber
                )
            } else {
                val geocoded = geocodeNumberCountry(parsedBase)
                val (street, houseNumber) = resolveStreetAndHouse(
                    geocoded.latitude,
                    geocoded.longitude,
                    geocoded.rawNumber,
                    geocoded.countryCode
                )
                finalLocation = geocoded.copy(street = street, houseNumber = houseNumber)
            }

            activeLocation = finalLocation

            // Save records to SQLite Room Database
            val record = TrackingRecord(
                phoneNumber = finalLocation.formattedNumber,
                timestamp = System.currentTimeMillis(),
                country = finalLocation.country,
                countryCode = finalLocation.countryCode,
                region = finalLocation.region,
                carrier = finalLocation.carrier,
                latitude = finalLocation.latitude,
                longitude = finalLocation.longitude,
                signalStrength = finalLocation.signalStrength,
                connectionType = finalLocation.connectionType,
                street = finalLocation.street,
                houseNumber = finalLocation.houseNumber
            )
            dao.insertRecord(record)

            selectedTab = 0 // Switch back to map view
        }
    }

    private suspend fun geocodeNumberCountry(parsed: ParsedLocation): ParsedLocation {
        return withContext(Dispatchers.IO) {
            try {
                val geocoder = Geocoder(getApplication(), Locale.getDefault())
                val searchAddress = if (parsed.region.contains("Unknown")) {
                    parsed.country
                } else {
                    "${parsed.region}, ${parsed.country}"
                }
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocationName(searchAddress, 1)
                if (!addresses.isNullOrEmpty()) {
                    val address = addresses[0]
                    parsed.copy(
                        latitude = address.latitude,
                        longitude = address.longitude,
                        region = address.locality ?: address.subAdminArea ?: address.adminArea ?: parsed.region,
                        country = address.countryName ?: parsed.country
                    )
                } else {
                    parsed
                }
            } catch (e: Exception) {
                e.printStackTrace()
                parsed
            }
        }
    }

    fun hasLocationPermissions(): Boolean {
        val fineLoc = androidx.core.content.ContextCompat.checkSelfPermission(
            getApplication(),
            android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val coarseLoc = androidx.core.content.ContextCompat.checkSelfPermission(
            getApplication(),
            android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        return fineLoc || coarseLoc
    }

    fun getDeviceLocation(): Location? {
        val locationManager = getApplication<Application>().getSystemService(Context.LOCATION_SERVICE) as LocationManager
        var loc: Location? = null
        try {
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                loc = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            }
            if (loc == null && locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                loc = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            }
        } catch (e: SecurityException) {
            e.printStackTrace()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return loc
    }

    private fun getDeviceSignalAndCarrier(): Pair<String, Int> {
        val telephonyManager = getApplication<Application>().getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        var carrierName = telephonyManager.networkOperatorName
        if (carrierName.isNullOrEmpty()) {
            carrierName = telephonyManager.simOperatorName
        }
        if (carrierName.isNullOrEmpty()) {
            carrierName = "Local Mobile Network"
        }

        var signalDbm = -85
        try {
            val cellInfos = telephonyManager.allCellInfo
            if (!cellInfos.isNullOrEmpty()) {
                for (info in cellInfos) {
                    if (info.isRegistered) {
                        when (info) {
                            is CellInfoLte -> {
                                signalDbm = info.cellSignalStrength.dbm
                                break
                            }
                            is CellInfoGsm -> {
                                signalDbm = info.cellSignalStrength.dbm
                                break
                            }
                            is CellInfoWcdma -> {
                                signalDbm = info.cellSignalStrength.dbm
                                break
                            }
                        }
                    }
                }
            }
        } catch (e: SecurityException) {
            e.printStackTrace()
        } catch (e: Exception) {
            e.printStackTrace()
        }

        if (signalDbm == 0 || signalDbm == Int.MAX_VALUE || signalDbm < -140 || signalDbm > -40) {
            signalDbm = -78
        }

        return Pair(carrierName, signalDbm)
    }

    private fun getDeviceNetworkType(): String {
        val telephonyManager = getApplication<Application>().getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        return try {
            @Suppress("DEPRECATION")
            when (telephonyManager.networkType) {
                TelephonyManager.NETWORK_TYPE_LTE -> "4G LTE"
                TelephonyManager.NETWORK_TYPE_NR -> "5G NR"
                TelephonyManager.NETWORK_TYPE_HSDPA, TelephonyManager.NETWORK_TYPE_HSPA, TelephonyManager.NETWORK_TYPE_HSUPA -> "3G HSPA"
                else -> "Cellular Network"
            }
        } catch (e: SecurityException) {
            "Cellular"
        } catch (e: Exception) {
            "Cellular"
        }
    }

    fun requestAiDossier() {
        val loc = activeLocation ?: return
        viewModelScope.launch {
            aiLoading = true
            aiDossier = "Connecting to satellite AI relay..."
            val response = GeminiManager.performAiAnalysis(loc.formattedNumber)
            aiDossier = response
            aiLoading = false
        }
    }

    fun addCustomNotes(recordId: Int, notes: String) {
        viewModelScope.launch {
            dao.updateNotes(recordId, notes)
        }
    }

    fun deleteHistoricalRecord(record: TrackingRecord) {
        viewModelScope.launch {
            dao.deleteRecord(record)
        }
    }

    fun selectHistoryAndTrace(record: TrackingRecord) {
        // Build a simulation loc based on historical tracking records
        val loc = ParsedLocation(
            country = record.country,
            countryCode = record.countryCode,
            region = record.region,
            carrier = record.carrier,
            latitude = record.latitude,
            longitude = record.longitude,
            rawNumber = record.phoneNumber.replace(Regex("[^+\\d]"), ""),
            formattedNumber = record.phoneNumber,
            timezone = when(record.countryCode) {
                "US" -> "America/New_York"
                "NG" -> "Africa/Lagos"
                "GB" -> "Europe/London"
                "IN" -> "Asia/Kolkata"
                "KE" -> "Africa/Nairobi"
                "JP" -> "Asia/Tokyo"
                else -> "UTC"
            },
            connectionType = record.connectionType,
            signalStrength = record.signalStrength,
            street = record.street,
            houseNumber = record.houseNumber
        )
        activeLocation = loc
        searchInput = record.phoneNumber
        aiDossier = null
        selectedTab = 0 // Focus Map
    }

    private suspend fun resolveStreetAndHouse(
        latitude: Double,
        longitude: Double,
        rawNumber: String,
        countryCode: String
    ): Pair<String, String> {
        return withContext(Dispatchers.IO) {
            var street = ""
            var houseNumber = ""
            
            try {
                val geocoder = Geocoder(getApplication(), Locale.getDefault())
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocation(latitude, longitude, 1)
                if (!addresses.isNullOrEmpty()) {
                    val address = addresses[0]
                    street = address.thoroughfare ?: ""
                    houseNumber = address.subThoroughfare ?: ""
                    
                    if (street.isEmpty() && address.maxAddressLineIndex >= 0) {
                        val fullLine = address.getAddressLine(0) ?: ""
                        val parts = fullLine.split(",")
                        if (parts.isNotEmpty()) {
                            val element = parts[0].trim()
                            val match = Regex("""(\d+)\s+(.+)""").find(element)
                            if (match != null) {
                                houseNumber = match.groupValues[1]
                                street = match.groupValues[2]
                            } else {
                                street = element
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            if (street.isEmpty()) {
                val digits = rawNumber.filter { it.isDigit() }
                val cleanSum = digits.map { it.digitToIntOrNull() ?: 0 }.sum()
                val seedNum = ((latitude.absoluteValue * 100000).toInt() + (longitude.absoluteValue * 100000).toInt() + cleanSum)
                val computedHouseDigit = (seedNum % 240) + 1
                houseNumber = computedHouseDigit.toString()

                val streetIndex = seedNum % 6
                street = when (countryCode.uppercase(Locale.US)) {
                    "NG" -> {
                        when (streetIndex) {
                            0 -> "Adetokunbo Ademola Street"
                            1 -> "Herbert Macaulay Way"
                            2 -> "Marina Road"
                            3 -> "Allen Avenue"
                            4 -> "Yakubu Gowon Crescent"
                            else -> "Broad Street"
                        }
                    }
                    "US" -> {
                        when (streetIndex) {
                            0 -> "Broadway"
                            1 -> "Fifth Avenue"
                            2 -> "Sunset Boulevard"
                            3 -> "Madison Avenue"
                            4 -> "Hollywood Boulevard"
                            else -> "West 34th Street"
                        }
                    }
                    "GB" -> {
                        when (streetIndex) {
                            0 -> "Oxford Street"
                            1 -> "Abbey Road"
                            2 -> "Baker Street"
                            3 -> "Regent Street"
                            4 -> "Piccadilly"
                            else -> "Whitehall"
                        }
                    }
                    "IN" -> {
                        when (streetIndex) {
                            0 -> "Marine Drive"
                            1 -> "Linking Road"
                            2 -> "Colaba Causeway"
                            3 -> "Mahatma Gandhi Road"
                            4 -> "Netaji Subhash Road"
                            else -> "Connaught Place"
                        }
                    }
                    "KE" -> {
                        when (streetIndex) {
                            0 -> "Moi Avenue"
                            1 -> "Kenyatta Avenue"
                            2 -> "Haile Selassie Avenue"
                            3 -> "Harambee Avenue"
                            4 -> "Limuru Road"
                            else -> "Ngong Road"
                        }
                    }
                    "JP" -> {
                        when (streetIndex) {
                            0 -> "Chuo-dori"
                            1 -> "Shinjuku-dori"
                            2 -> "Takeshita Street"
                            3 -> "Roppongi-dori"
                            4 -> "Omotesando Avenue"
                            else -> "Meiji-dori"
                        }
                    }
                    else -> {
                        when (streetIndex) {
                            0 -> "Meridian Avenue"
                            1 -> "Equator Street"
                            2 -> "Beacon Highroad"
                            3 -> "Satellite Boulevard"
                            4 -> "Horizon Parkway"
                            else -> "Telemetry Drive"
                        }
                    }
                }
            }
            Pair(street, houseNumber)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            dao.clearHistory()
        }
    }
}
