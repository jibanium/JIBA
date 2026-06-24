package com.example.utils

data class ParsedLocation(
    val country: String,
    val countryCode: String,
    val region: String,
    val carrier: String,
    val latitude: Double,
    val longitude: Double,
    val rawNumber: String,
    val formattedNumber: String,
    val timezone: String,
    val connectionType: String,
    val signalStrength: Int, // in dBm
    val street: String = "",
    val houseNumber: String = ""
)

object PhoneNumberParser {

    fun parse(number: String): ParsedLocation {
        // Normalize number
        val cleaned = number.replace(Regex("[^+\\d]"), "")
        
        // Default values
        var country = "Unknown Country"
        var countryCode = "UN"
        var region = "Unknown Region"
        var carrier = "Unknown Carrier"
        var latitude = 0.0
        var longitude = 0.0
        var timezone = "UTC"
        var connectionType = "LTE"
        var signalStrength = -75

        if (cleaned.startsWith("+1")) {
            country = "United States"
            countryCode = "US"
            connectionType = "5G NR"
            signalStrength = -62
            
            val rest = cleaned.substring(2)
            if (rest.length >= 3) {
                val areaCode = rest.substring(0, 3)
                when (areaCode) {
                    "212", "718", "917", "646" -> {
                        region = "New York City, NY"
                        latitude = 40.7128
                        longitude = -74.0060
                        timezone = "America/New_York"
                        carrier = "Verizon Wireless"
                    }
                    "310", "424", "213" -> {
                        region = "Los Angeles, CA"
                        latitude = 34.0522
                        longitude = -118.2437
                        timezone = "America/Los_Angeles"
                        carrier = "AT&T Mobility"
                    }
                    "312", "773" -> {
                        region = "Chicago, IL"
                        latitude = 41.8781
                        longitude = -87.6298
                        timezone = "America/Chicago"
                        carrier = "T-Mobile USA"
                    }
                    "415", "628" -> {
                        region = "San Francisco, CA"
                        latitude = 37.7749
                        longitude = -122.4194
                        timezone = "America/Los_Angeles"
                        carrier = "AT&T Mobility"
                    }
                    "305", "786" -> {
                        region = "Miami, FL"
                        latitude = 25.7617
                        longitude = -80.1918
                        timezone = "America/New_York"
                        carrier = "T-Mobile USA"
                    }
                    "206" -> {
                        region = "Seattle, WA"
                        latitude = 47.6062
                        longitude = -122.3321
                        timezone = "America/Los_Angeles"
                        carrier = "Verizon Wireless"
                    }
                    "416", "647" -> {
                        country = "Canada"
                        countryCode = "CA"
                        region = "Toronto, ON"
                        latitude = 43.6532
                        longitude = -79.3832
                        timezone = "America/Toronto"
                        carrier = "Rogers Wireless"
                    }
                    "604", "778" -> {
                        country = "Canada"
                        countryCode = "CA"
                        region = "Vancouver, BC"
                        latitude = 49.2827
                        longitude = -123.1207
                        timezone = "America/Vancouver"
                        carrier = "Bell Mobility"
                    }
                    else -> {
                        region = "North America Range"
                        latitude = 37.0902
                        longitude = -95.7129
                        timezone = "America/Chicago"
                        carrier = "Verizon Wireless"
                    }
                }
            } else {
                region = "North America Range"
                latitude = 37.0902
                longitude = -95.7129
                timezone = "America/Chicago"
                carrier = "Verizon Wireless"
            }
        } 
        else if (cleaned.startsWith("+234")) {
            country = "Nigeria"
            countryCode = "NG"
            timezone = "Africa/Lagos"
            connectionType = "4G LTE"
            signalStrength = -82

            val rest = cleaned.substring(4)
            if (rest.length >= 3) {
                val prefix = rest.substring(0, 3)
                carrier = when (prefix) {
                    "803", "806", "813", "816", "903", "906", "810", "814", "913" -> "MTN Nigeria"
                    "802", "808", "812", "708", "902", "907", "901", "912" -> "Airtel Nigeria"
                    "805", "807", "815", "705", "905", "811" -> "Globacom (Glo)"
                    "809", "817", "818", "909", "908" -> "9mobile"
                    else -> "MTN Nigeria"
                }

                // Match pseudo regions
                val digitSum = prefix.map { it.digitToIntOrNull() ?: 0 }.sum()
                when {
                    digitSum % 5 == 0 -> {
                        region = "Lagos, GSM Base"
                        latitude = 6.5244
                        longitude = 3.3792
                    }
                    digitSum % 5 == 1 -> {
                        region = "Abuja FCT"
                        latitude = 9.0765
                        longitude = 7.3986
                    }
                    digitSum % 5 == 2 -> {
                        region = "Port Harcourt, Rivers"
                        latitude = 4.8156
                        longitude = 7.0498
                    }
                    digitSum % 5 == 3 -> {
                        region = "Kano, Kano State"
                        latitude = 12.0022
                        longitude = 8.5919
                    }
                    else -> {
                        region = "Ibadan, Oyo State"
                        latitude = 7.3775
                        longitude = 3.9470
                    }
                }
            } else {
                region = "Lagos, GSM Base"
                latitude = 6.5244
                longitude = 3.3792
                carrier = "MTN Nigeria"
            }
        }
        else if (cleaned.startsWith("+44")) {
            country = "United Kingdom"
            countryCode = "GB"
            timezone = "Europe/London"
            connectionType = "5G NR"
            signalStrength = -68

            val rest = cleaned.substring(3)
            carrier = if (rest.startsWith("7")) "EE Mobile" else "O2 UK"

            if (rest.length >= 3) {
                val prefix = rest.substring(0, 3)
                val sum = prefix.map { it.digitToIntOrNull() ?: 0 }.sum()
                when {
                    sum % 4 == 0 -> {
                        region = "London Greater Area"
                        latitude = 51.5074
                        longitude = -0.1278
                    }
                    sum % 4 == 1 -> {
                        region = "Manchester Cluster"
                        latitude = 53.4808
                        longitude = -2.2426
                    }
                    sum % 4 == 2 -> {
                        region = "Birmingham Hub"
                        latitude = 52.4862
                        longitude = -1.8904
                    }
                    else -> {
                        region = "Edinburgh Metropolitan"
                        latitude = 55.9533
                        longitude = -3.1883
                    }
                }
            } else {
                region = "London Greater Area"
                latitude = 51.5074
                longitude = -0.1278
            }
        }
        else if (cleaned.startsWith("+91")) {
            country = "India"
            countryCode = "IN"
            timezone = "Asia/Kolkata"
            connectionType = "5G NR"
            signalStrength = -70
            carrier = "Reliance Jio Infocomm"

            val rest = cleaned.substring(3)
            if (rest.length >= 3) {
                val prefix = rest.substring(0, 3)
                val sum = prefix.map { it.digitToIntOrNull() ?: 0 }.sum()
                carrier = when {
                    sum % 3 == 0 -> "Reliance Jio"
                    sum % 3 == 1 -> "Bharti Airtel"
                    else -> "Vi (Vodafone Idea)"
                }

                when {
                    sum % 4 == 0 -> {
                        region = "Mumbai Circle"
                        latitude = 19.0760
                        longitude = 72.8777
                    }
                    sum % 4 == 1 -> {
                        region = "Delhi NCR"
                        latitude = 28.6139
                        longitude = 77.2090
                    }
                    sum % 4 == 2 -> {
                        region = "Bangalore, Karnataka"
                        latitude = 12.9716
                        longitude = 77.5946
                    }
                    else -> {
                        region = "Kolkata, West Bengal"
                        latitude = 22.5726
                        longitude = 88.3639
                    }
                }
            } else {
                region = "Delhi NCR"
                latitude = 28.6139
                longitude = 77.2090
            }
        }
        else if (cleaned.startsWith("+254")) {
            country = "Kenya"
            countryCode = "KE"
            timezone = "Africa/Nairobi"
            connectionType = "4G LTE"
            signalStrength = -81
            carrier = "Safaricom PLC"

            val rest = cleaned.substring(4)
            if (rest.length >= 3) {
                val prefix = rest.substring(0, 2)
                carrier = when (prefix) {
                    "70", "71", "72", "79", "11" -> "Safaricom"
                    "73", "78", "10" -> "Airtel Kenya"
                    "75", "76" -> "Telkom Kenya"
                    else -> "Safaricom"
                }
                
                val sum = prefix.map { it.digitToIntOrNull() ?: 0 }.sum()
                if (sum % 2 == 0) {
                    region = "Nairobi Central"
                    latitude = -1.2921
                    longitude = 36.8219
                } else {
                    region = "Mombasa Coast"
                    latitude = -4.0435
                    longitude = 39.6682
                }
            } else {
                region = "Nairobi Central"
                latitude = -1.2921
                longitude = 36.8219
            }
        }
        else if (cleaned.startsWith("+81")) {
            country = "Japan"
            countryCode = "JP"
            timezone = "Asia/Tokyo"
            connectionType = "5G NR"
            signalStrength = -58
            carrier = "NTT Docomo"

            val rest = cleaned.substring(3)
            if (rest.length >= 2) {
                val prefix = rest.substring(0, 2)
                val sum = prefix.map { it.digitToIntOrNull() ?: 0 }.sum()
                carrier = when {
                    sum % 3 == 0 -> "NTT Docomo"
                    sum % 3 == 1 -> "SoftBank Mobile"
                    else -> "KDDI (au)"
                }
                if (sum % 2 == 0) {
                    region = "Tokyo Kanto Area"
                    latitude = 35.6762
                    longitude = 139.6503
                } else {
                    region = "Osaka Kansai Region"
                    latitude = 34.6937
                    longitude = 135.5023
                }
            } else {
                region = "Tokyo Kanto Area"
                latitude = 35.6762
                longitude = 139.6503
            }
        }
        else {
            // General fallback matching based on length to make mock realistic
            val totalDigits = cleaned.length
            if (totalDigits >= 6) {
                val segment = cleaned.substring(1, 3)
                val code = segment.toIntOrNull() ?: 44
                when {
                    code in 30..39 -> {
                        country = "Western Europe"
                        countryCode = "EU"
                        region = "HQ Central Base"
                        latitude = 48.8566
                        longitude = 2.3522 // Paris as fallback
                        timezone = "Europe/Paris"
                        carrier = "Orange GSM"
                    }
                    code in 50..59 -> {
                        country = "Latin America"
                        countryCode = "BR"
                        region = "Central Region"
                        latitude = -23.5505
                        longitude = -46.6333 // Sao Paulo
                        timezone = "America/Sao_Paulo"
                        carrier = "Claro Mobile"
                    }
                    code in 60..69 -> {
                        country = "Asia-Pacific"
                        countryCode = "SG"
                        region = "Urban Sector"
                        latitude = 1.3521
                        longitude = 103.8198 // Singapore
                        timezone = "Asia/Singapore"
                        carrier = "Singtel"
                    }
                    code in 90..99 -> {
                        country = "Middle East Region"
                        countryCode = "AE"
                        region = "Primary Node"
                        latitude = 25.2048
                        longitude = 55.2708 // Dubai
                        timezone = "Asia/Dubai"
                        carrier = "Etisalat"
                    }
                    else -> {
                        country = "Global Network Node"
                        countryCode = "GL"
                        region = "Satellite Standard Base"
                        latitude = 20.0
                        longitude = 0.0
                        timezone = "UTC"
                        carrier = "Global StarLink"
                    }
                }
            } else {
                country = "Global Network Node"
                countryCode = "GL"
                region = "Satellite Standard Base"
                latitude = 15.0
                longitude = 10.0
                timezone = "UTC"
                carrier = "Global Link Rover"
            }
        }

        // Add small deterministic jitter based on clean number digits so two numbers don't show the exact same spot
        val sumDigits = cleaned.filter { it.isDigit() }.map { it.digitToInt() }.sum()
        val jitterLat = (sumDigits % 100) / 3000.0 - 0.015
        val jitterLng = ((sumDigits * 7) % 100) / 3000.0 - 0.015
        
        latitude += jitterLat
        longitude += jitterLng

        // Format clean phone number nicely
        val fmt = if (cleaned.startsWith("+")) {
            if (cleaned.length >= 7) {
                val codeLen = if (cleaned.startsWith("+1") || cleaned.startsWith("+7")) 2 else if (cleaned.startsWith("+44") || cleaned.startsWith("+91") || cleaned.startsWith("+49") || cleaned.startsWith("+33")) 3 else 4
                val countryCodeFmt = cleaned.substring(0, codeLen)
                val rest = cleaned.substring(codeLen)
                if (rest.length >= 7) {
                    val part1 = rest.substring(0, 3)
                    val part2 = rest.substring(3, 6)
                    val part3 = rest.substring(6)
                    "$countryCodeFmt $part1-$part2-$part3"
                } else {
                    "$countryCodeFmt $rest"
                }
            } else {
                cleaned
            }
        } else {
            if (cleaned.length >= 7) {
                val part1 = cleaned.substring(0, 3)
                val part2 = cleaned.substring(3, 6)
                val part3 = cleaned.substring(6)
                "($part1) $part2-$part3"
            } else cleaned
        }

        return ParsedLocation(
            country = country,
            countryCode = countryCode,
            region = region,
            carrier = carrier,
            latitude = latitude,
            longitude = longitude,
            rawNumber = cleaned,
            formattedNumber = fmt,
            timezone = timezone,
            connectionType = connectionType,
            signalStrength = signalStrength
        )
    }
}
