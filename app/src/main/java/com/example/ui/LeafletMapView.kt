package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.GeolocationPermissions
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.database.TrackingRecord
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LeafletMapControl(
    latitude: Double,
    longitude: Double,
    region: String,
    carrier: String,
    street: String,
    houseNumber: String,
    historyPins: List<TrackingRecord>,
    userDeviceLat: Double?,
    userDeviceLng: Double?,
    modifier: Modifier = Modifier
) {
    val historyPinsJs = historyPins.take(15).joinToString(",") { rec ->
        val dateStr = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(Date(rec.timestamp))
        val cleanNotes = rec.notes.replace("'", "\\'").replace("\"", "\\\"").replace("\n", " ")
        val cleanCarrier = rec.carrier.replace("'", "\\'").replace("\"", "\\\"")
        val cleanRegion = rec.region.replace("'", "\\'").replace("\"", "\\\"")
        val cleanStreet = rec.street.replace("'", "\\'").replace("\"", "\\\"")
        val cleanHouse = rec.houseNumber.replace("'", "\\'").replace("\"", "\\\"")
        """{ "lat": ${rec.latitude}, "lng": ${rec.longitude}, "phone": "${rec.phoneNumber}", "region": "$cleanRegion", "carrier": "$cleanCarrier", "street": "$cleanStreet", "houseNumber": "$cleanHouse", "date": "$dateStr", "notes": "$cleanNotes" }"""
    }

    val currentAddressText = if (street.isNotEmpty()) {
        "${houseNumber.replace("'", "\\'")} ${street.replace("'", "\\'")}"
    } else ""

    val startLatVal = userDeviceLat?.toString() ?: "null"
    val startLngVal = userDeviceLng?.toString() ?: "null"

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                webViewClient = WebViewClient()
                webChromeClient = object : WebChromeClient() {
                    override fun onGeolocationPermissionsShowPrompt(
                        origin: String?,
                        callback: GeolocationPermissions.Callback?
                    ) {
                        callback?.invoke(origin, true, false)
                    }
                }
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                settings.cacheMode = WebSettings.LOAD_DEFAULT
            }
        },
        update = { webView ->
            val htmlContent = """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
                    <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" />
                    <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
                    <style>
                        body, html, #map { margin: 0; padding: 0; width: 100%; height: 100%; background: #ffffff; }
                        .leaflet-popup-content-wrapper { background: #ffffff; color: #0e2218; border-radius: 8px; border: 1px solid #d4e6dc; }
                        .leaflet-popup-tip { background: #ffffff; }
                        .custom-pulse-marker { animation: pulse 1.5s infinite; }
                        @keyframes pulse {
                            0% { transform: scale(0.95); box-shadow: 0 0 0 0 rgba(0, 135, 90, 0.7); }
                            70% { transform: scale(1); box-shadow: 0 0 0 10px rgba(0, 135, 90, 0); }
                            100% { transform: scale(0.95); box-shadow: 0 0 0 0 rgba(0, 135, 90, 0); }
                        }
                    </style>
                </head>
                <body>
                    <div id="map"></div>
                    <script>
                        var map = L.map('map', { zoomControl: true }).setView([$latitude, $longitude], 13);
                        L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
                            maxZoom: 19,
                            attribution: '© OpenStreetMap contributors'
                        }).addTo(map);

                        var marker;
                        var circle;

                        function updateLocation(lat, lng, name, extra, addressText) {
                            if (marker) map.removeLayer(marker);
                            if (circle) map.removeLayer(circle);

                            map.setView([lat, lng], 13);
                            
                            var targetIcon = L.divIcon({
                                className: 'custom-pulse-marker',
                                html: '<div style="background-color: #00875a; width: 16px; height: 16px; border-radius: 50%; border: 3px solid #ffffff; box-shadow: 0 0 8px rgba(0, 135, 90, 0.8);"></div>',
                                iconSize: [16, 16],
                                iconAnchor: [8, 8]
                            });

                            marker = L.marker([lat, lng], { icon: targetIcon }).addTo(map);
                            var popupText = "<div style='font-family: sans-serif; font-size:12px;'><b>📡 Target Node:</b><br>" + name;
                            if (addressText) popupText += "<br>📍 " + addressText;
                            popupText += "<br><br><span style='color:#00875a; font-weight:bold;'>" + extra + "</span></div>";
                            marker.bindPopup(popupText).openPopup();

                            circle = L.circle([lat, lng], {
                                color: '#00875a',
                                fillColor: '#00875a',
                                fillOpacity: 0.12,
                                radius: 1500
                            }).addTo(map);

                            map.flyTo([lat, lng], 14, { animate: true, duration: 1.5 });
                        }

                        var pinsData = [$historyPinsJs];
                        pinsData.forEach(function(pin) {
                            if (!pin.lat || !pin.lng) return;
                            var customIcon = L.divIcon({
                                className: 'custom-history-marker',
                                html: '<div style="background-color: #0f9d58; width: 12px; height: 12px; border-radius: 50%; border: 2px solid white; box-shadow: 0 0 4px rgba(0,0,0,0.3);"></div>',
                                iconSize: [12, 12],
                                iconAnchor: [6, 6]
                            });

                            var hMarker = L.marker([pin.lat, pin.lng], { icon: customIcon }).addTo(map);
                            var popupContent = "<div style='font-family: sans-serif; font-size:11px;'>" +
                                "<b>📌 History Entry:</b><br>" +
                                "📞 " + pin.phone + "<br>" +
                                "🗺️ " + pin.region + "<br>";
                            if (pin.street) popupContent += "📍 " + pin.houseNumber + " " + pin.street + "<br>";
                            popupContent += "📶 " + pin.carrier + "<br>🕒 " + pin.date;
                            if (pin.notes) popupContent += "<br>📝 " + pin.notes;
                            popupContent += "</div>";
                            hMarker.bindPopup(popupContent);
                        });

                        var mAddressText = "$currentAddressText";
                        updateLocation($latitude, $longitude, "$region", "Carrier: $carrier", mAddressText);

                        var startLat = $startLatVal;
                        var startLng = $startLngVal;
                        var endLat = $latitude;
                        var endLng = $longitude;

                        if (startLat !== null && startLng !== null) {
                            var userIcon = L.divIcon({
                                className: 'custom-user-marker',
                                html: '<div style="background-color: #0f9d58; width: 14px; height: 14px; border-radius: 50%; border: 2px solid #ffffff; box-shadow: 0 0 8px #0f9d58;"></div>',
                                iconSize: [14, 14],
                                iconAnchor: [7, 7]
                            });
                            var userMarker = L.marker([startLat, startLng], { icon: userIcon }).addTo(map);
                            userMarker.bindPopup("<div style='font-family: sans-serif; font-size:11px;'><b>📡 Base Dispatch (Your Device Location)</b></div>");

                            var routeQueryUrl = 'https://router.project-osrm.org/route/v1/driving/' + startLng + ',' + startLat + ';' + endLng + ',' + endLat + '?overview=full&geometries=geojson';
                            fetch(routeQueryUrl)
                                .then(function(res) { return res.json(); })
                                .then(function(data) {
                                    if (data.code === 'Ok' && data.routes && data.routes.length > 0) {
                                        var coordinates = data.routes[0].geometry.coordinates;
                                        var pathCoords = coordinates.map(function(c) { return [c[1], c[0]]; });
                                        var routePath = L.polyline(pathCoords, {
                                            color: '#00875a',
                                            weight: 4,
                                            opacity: 0.9,
                                            dashArray: '3, 6'
                                        }).addTo(map);
                                        map.fitBounds(routePath.getBounds(), { padding: [40, 40] });
                                    }
                                })
                                .catch(function(err) { console.error("OSRM Route Error: ", err); });
                        }
                    </script>
                </body>
                </html>
            """.trimIndent()
            webView.loadDataWithBaseURL("https://openstreetmap.org", htmlContent, "text/html", "UTF-8", null)
        },
        modifier = modifier
    )
}

@Composable
fun GoogleDirectionMapControl(
    latitude: Double,
    longitude: Double,
    deviceLat: Double?,
    deviceLng: Double?,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                webViewClient = WebViewClient()
                webChromeClient = object : WebChromeClient() {
                    override fun onGeolocationPermissionsShowPrompt(
                        origin: String?,
                        callback: GeolocationPermissions.Callback?
                    ) {
                        callback?.invoke(origin, true, false)
                    }
                }
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.cacheMode = WebSettings.LOAD_DEFAULT
            }
        },
        update = { webView ->
            val originParam = if (deviceLat != null && deviceLng != null) "$deviceLat,$deviceLng" else "My+Location"
            val destParam = "$latitude,$longitude"
            val googleUrl = "https://www.google.com/maps/dir/?api=1&origin=$originParam&destination=$destParam&travelmode=driving"
            webView.loadUrl(googleUrl)
        },
        modifier = modifier
    )
}

fun launchGoogleMapsDirections(context: Context, destLat: Double, destLng: Double) {
    try {
        val intentUri = Uri.parse("google.navigation:q=$destLat,$destLng")
        val mapIntent = Intent(Intent.ACTION_VIEW, intentUri).apply {
            setPackage("com.google.android.apps.maps")
        }
        if (mapIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(mapIntent)
        } else {
            val fallbackUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$destLat,$destLng")
            val fallbackIntent = Intent(Intent.ACTION_VIEW, fallbackUri)
            context.startActivity(fallbackIntent)
        }
    } catch (e: Exception) {
        Toast.makeText(context, "Error launching Google Maps: " + e.localizedMessage, Toast.LENGTH_SHORT).show()
    }
}

fun launchGoogleMapsPlace(context: Context, query: String, lat: Double, lng: Double) {
    try {
        val uri = Uri.parse("geo:$lat,$lng?q=" + Uri.encode(query))
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.google.android.apps.maps")
        }
        if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
        } else {
            val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(query))
            context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
        }
    } catch (e: Exception) {
        val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(query))
        context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
    }
}

fun getFlagEmoji(countryCode: String): String {
    if (countryCode.length != 2) return "🌐"
    val code = countryCode.uppercase()
    val firstChar = Character.codePointAt(code, 0) - 0x41 + 0x1F1E6
    val secondChar = Character.codePointAt(code, 1) - 0x41 + 0x1F1E6
    return String(Character.toChars(firstChar)) + String(Character.toChars(secondChar))
}

fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText("Copied Telemetry", text)
    clipboard.setPrimaryClip(clip)
}
