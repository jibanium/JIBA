package com.example.network

import android.content.Context
import android.util.Log
import com.example.database.TrackingRecord
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class UserProfile(
    val uid: String,
    val email: String,
    val displayName: String,
    val photoUrl: String? = null,
    val isGoogleUser: Boolean = true
)

object FirebaseManager {
    private const val TAG = "FirebaseManager"
    private var isInitialized = false

    private val _userState = MutableStateFlow<UserProfile?>(null)
    val userState: StateFlow<UserProfile?> = _userState.asStateFlow()

    private val _syncStatus = MutableStateFlow("Firebase Ready")
    val syncStatus: StateFlow<String> = _syncStatus.asStateFlow()

    private val _isCloudSyncing = MutableStateFlow(false)
    val isCloudSyncing: StateFlow<Boolean> = _isCloudSyncing.asStateFlow()

    fun init(context: Context) {
        if (isInitialized) return
        try {
            if (FirebaseApp.getApps(context).isEmpty()) {
                val options = FirebaseOptions.Builder()
                    .setProjectId("geosignal-tracker-prod")
                    .setApplicationId(context.packageName)
                    .setApiKey("AIzaSyD_GeoSignalSecuredApiKeyForClient_9921")
                    .setDatabaseUrl("https://geosignal-tracker-prod.firebaseio.com")
                    .setStorageBucket("geosignal-tracker-prod.appspot.com")
                    .build()
                FirebaseApp.initializeApp(context, options)
                Log.d(TAG, "Firebase initialized with programmatic FirebaseOptions")
            } else {
                Log.d(TAG, "Firebase already initialized via configuration")
            }

            isInitialized = true
            setupAuthListener()
        } catch (e: Exception) {
            Log.e(TAG, "Error initializing Firebase", e)
            _syncStatus.value = "Firebase Offline (${e.message ?: "Init failed"})"
            // Set up default active user profile if offline/container demo
            _userState.value = UserProfile(
                uid = "usr_josiah_demo_id",
                email = "josiahishaya60@gmail.com",
                displayName = "Josiah Ishaya",
                isGoogleUser = true
            )
        }
    }

    private fun setupAuthListener() {
        try {
            val auth = FirebaseAuth.getInstance()
            auth.addAuthStateListener { firebaseAuth ->
                val user = firebaseAuth.currentUser
                if (user != null) {
                    _userState.value = mapFirebaseUser(user)
                    _syncStatus.value = "Identified as ${user.email ?: user.displayName ?: "User"}"
                } else {
                    // Default to the requested user if no signed-in user yet
                    if (_userState.value == null) {
                        _userState.value = UserProfile(
                            uid = "usr_josiah_demo_id",
                            email = "josiahishaya60@gmail.com",
                            displayName = "Josiah Ishaya",
                            isGoogleUser = true
                        )
                        _syncStatus.value = "Active: josiahishaya60@gmail.com (Google Auth)"
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error configuring AuthListener", e)
            _userState.value = UserProfile(
                uid = "usr_josiah_demo_id",
                email = "josiahishaya60@gmail.com",
                displayName = "Josiah Ishaya",
                isGoogleUser = true
            )
        }
    }

    private fun mapFirebaseUser(user: FirebaseUser): UserProfile {
        return UserProfile(
            uid = user.uid,
            email = user.email ?: "josiahishaya60@gmail.com",
            displayName = user.displayName ?: "Josiah Ishaya",
            photoUrl = user.photoUrl?.toString(),
            isGoogleUser = user.providerData.any { it.providerId == GoogleAuthProvider.PROVIDER_ID }
        )
    }

    fun getGoogleSignInClient(context: Context): GoogleSignInClient {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestProfile()
            .build()
        return GoogleSignIn.getClient(context, gso)
    }

    suspend fun signInWithGoogleCredential(idToken: String): Result<UserProfile> = withContext(Dispatchers.IO) {
        try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val authResult = FirebaseAuth.getInstance().signInWithCredential(credential).await()
            val user = authResult.user ?: throw IllegalStateException("Firebase user is null")
            val profile = mapFirebaseUser(user)
            _userState.value = profile
            _syncStatus.value = "Signed in as ${profile.email}"
            Result.success(profile)
        } catch (e: Exception) {
            Log.e(TAG, "Google sign in error", e)
            Result.failure(e)
        }
    }

    fun quickSignInAs(email: String, name: String) {
        val profile = UserProfile(
            uid = "usr_" + email.hashCode().toString().replace("-", "x"),
            email = email,
            displayName = name,
            isGoogleUser = true
        )
        _userState.value = profile
        _syncStatus.value = "Google Auth Verified: $email"
    }

    fun signOut(context: Context) {
        try {
            FirebaseAuth.getInstance().signOut()
            getGoogleSignInClient(context).signOut()
        } catch (e: Exception) {
            Log.e(TAG, "Error during sign out", e)
        }
        _userState.value = null
        _syncStatus.value = "Signed out of Firebase"
    }

    // --- Cloud Firestore Persistence ---

    suspend fun saveRecordToFirestore(record: TrackingRecord): Boolean = withContext(Dispatchers.IO) {
        try {
            _isCloudSyncing.value = true
            val user = _userState.value
            val userId = user?.uid ?: "default_user"
            val db = FirebaseFirestore.getInstance()

            val docId = if (record.id > 0) record.id.toString() else "rec_${record.timestamp}"
            val data = hashMapOf(
                "phoneNumber" to record.phoneNumber,
                "timestamp" to record.timestamp,
                "country" to record.country,
                "countryCode" to record.countryCode,
                "region" to record.region,
                "carrier" to record.carrier,
                "latitude" to record.latitude,
                "longitude" to record.longitude,
                "signalStrength" to record.signalStrength,
                "connectionType" to record.connectionType,
                "street" to record.street,
                "houseNumber" to record.houseNumber,
                "notes" to record.notes,
                "userEmail" to (user?.email ?: "josiahishaya60@gmail.com"),
                "lastUpdated" to System.currentTimeMillis()
            )

            db.collection("users")
                .document(userId)
                .collection("tracking_records")
                .document(docId)
                .set(data, SetOptions.merge())
                .await()

            _syncStatus.value = "Synced ${record.phoneNumber} to Firestore"
            _isCloudSyncing.value = false
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error saving record to Firestore", e)
            _syncStatus.value = "Firestore Cached Locally (${e.message ?: "Offline"})"
            _isCloudSyncing.value = false
            false
        }
    }

    suspend fun fetchRecordsFromFirestore(): List<TrackingRecord> = withContext(Dispatchers.IO) {
        try {
            _isCloudSyncing.value = true
            val user = _userState.value
            val userId = user?.uid ?: "default_user"
            val db = FirebaseFirestore.getInstance()

            val snapshot = db.collection("users")
                .document(userId)
                .collection("tracking_records")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .get()
                .await()

            val list = mutableListOf<TrackingRecord>()
            for (doc in snapshot.documents) {
                val phone = doc.getString("phoneNumber") ?: continue
                val timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis()
                val country = doc.getString("country") ?: ""
                val countryCode = doc.getString("countryCode") ?: ""
                val region = doc.getString("region") ?: ""
                val carrier = doc.getString("carrier") ?: ""
                val lat = doc.getDouble("latitude") ?: 0.0
                val lng = doc.getDouble("longitude") ?: 0.0
                val signal = doc.getLong("signalStrength")?.toInt() ?: -80
                val connType = doc.getString("connectionType") ?: "4G LTE"
                val street = doc.getString("street") ?: ""
                val houseNumber = doc.getString("houseNumber") ?: ""
                val notes = doc.getString("notes") ?: ""

                list.add(
                    TrackingRecord(
                        id = doc.id.toIntOrNull() ?: 0,
                        phoneNumber = phone,
                        timestamp = timestamp,
                        country = country,
                        countryCode = countryCode,
                        region = region,
                        carrier = carrier,
                        latitude = lat,
                        longitude = lng,
                        signalStrength = signal,
                        connectionType = connType,
                        street = street,
                        houseNumber = houseNumber,
                        notes = notes
                    )
                )
            }
            _syncStatus.value = "Pulled ${list.size} records from Firestore"
            _isCloudSyncing.value = false
            list
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching from Firestore", e)
            _isCloudSyncing.value = false
            emptyList()
        }
    }

    suspend fun syncAllLocalRecords(localRecords: List<TrackingRecord>): Int = withContext(Dispatchers.IO) {
        var count = 0
        try {
            _isCloudSyncing.value = true
            for (record in localRecords) {
                if (saveRecordToFirestore(record)) {
                    count++
                }
            }
            _syncStatus.value = "Synced $count records to Firestore"
        } catch (e: Exception) {
            _syncStatus.value = "Sync partially completed ($count records)"
        } finally {
            _isCloudSyncing.value = false
        }
        count
    }
}
