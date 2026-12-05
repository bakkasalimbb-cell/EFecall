package com.example.data

import android.content.Context
import com.example.R
import com.example.data.model.CallDirection
import com.example.data.model.CallLog
import com.example.data.model.CallSignal
import com.example.data.model.CallType
import com.example.data.model.ChatMessage
import com.example.data.model.ChatThread
import com.example.data.model.ContactEntry
import com.example.data.model.CountryConfig
import com.example.data.model.DefaultSeeds
import com.example.data.model.MessageType
import com.example.data.model.UserProfile
import com.example.data.model.VoiceServer
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class EfecallRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun isSafeId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return cleaned.ifBlank { UUID.randomUUID().toString().replace("-", "_") }.take(120)
    }

    private fun <T> Flow<T>.handleStreamErrors(uid: String, op: OperationType, path: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, op, path)
            }
            throw error
        }

    // --- USER PROFILE ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID required" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .handleStreamErrors(userId, OperationType.GET, path)
        )
    }

    suspend fun ensureUserProfileInitialized(
        displayName: String,
        email: String,
        photoUrl: String
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "EFecall User" }.take(80)
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "countryCode" to "+968",
                    "countryName" to "Oman",
                    "phoneVerified" to false,
                    "about" to "Available on EFecall Free Calling",
                    "blocked" to false,
                    "active" to true,
                    "selectedServerId" to "srv_oman_free_1",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (email.isNotBlank()) payload["email"] = email.take(160)
                if (photoUrl.isNotBlank()) payload["photoUrl"] = photoUrl.take(500)
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveVerifiedPhone(
        countryName: String,
        countryCode: String,
        phoneNumber: String
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val cleanCode = countryCode.trim().take(10)
            val cleanCountry = countryName.trim().ifBlank { "Oman" }.take(80)
            val cleanPhone = phoneNumber.trim().take(24)
            require(cleanPhone.length in 5..24) { "Invalid mobile number" }
            ref.update(
                mapOf(
                    "countryCode" to cleanCode,
                    "countryName" to cleanCountry,
                    "phoneNumber" to cleanPhone,
                    "phoneVerified" to true,
                    "active" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val phoneKey = isSafeId((cleanCode + cleanPhone).filter { it.isDigit() })
            if (phoneKey.isNotBlank()) {
                val userSnap = ref.get().await()
                val name = userSnap.getString("displayName")?.ifBlank { "EFecall User" } ?: "EFecall User"
                db.collection("phone_directory").document(phoneKey).set(
                    mapOf(
                        "ownerUid" to uid,
                        "displayName" to name.take(80),
                        "phoneDisplay" to "$cleanCode $cleanPhone".take(40),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfileDetails(
        displayName: String,
        about: String,
        photoUrl: String?
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val cleanName = displayName.trim().ifBlank { "EFecall User" }.take(80)
            val cleanAbout = about.trim().take(240)
            val updates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "about" to cleanAbout,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!photoUrl.isNullOrBlank()) {
                updates["photoUrl"] = photoUrl.take(500)
            }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSelectedServer(serverId: String): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "selectedServerId" to serverId.take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- COUNTRIES & SERVERS (PUBLIC ENABLED/ACTIVE READS) ---

    fun observeEnabledCountries(uid: String): Flow<List<CountryConfig>> =
        db.collection("countries")
            .whereEqualTo("enabled", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(CountryConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { if (it.dialCode == "+968") "0" else it.name }
            }
            .handleStreamErrors(uid, OperationType.LIST, "countries")

    fun observeActiveServers(uid: String): Flow<List<VoiceServer>> =
        db.collection("servers")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(VoiceServer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareByDescending<VoiceServer> { it.freeServer }.thenBy { it.latencyMs })
            }
            .handleStreamErrors(uid, OperationType.LIST, "servers")

    // --- CONTACTS ---

    fun observeContacts(uid: String): Flow<List<ContactEntry>> =
        db.collection("users").document(uid).collection("contacts")
            .snapshots()
            .map { snap ->
                snap.toObjects(ContactEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareByDescending<ContactEntry> { it.favorite }.thenBy { it.name.lowercase() })
            }
            .handleStreamErrors(uid, OperationType.LIST, "users/$uid/contacts")

    suspend fun addContact(
        name: String,
        countryCode: String,
        phoneNumber: String,
        statusNote: String = "On EFecall Free Calls"
    ): Result<Unit> {
        var docPath = "users/unknown/contacts"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            val cleanCode = countryCode.trim().take(10)
            val cleanPhone = phoneNumber.trim().take(24)
            require(cleanName.isNotEmpty() && cleanPhone.length >= 3) { "Name and phone number required" }
            val ref = db.collection("users").document(uid).collection("contacts").document()
            docPath = ref.path
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "countryCode" to cleanCode,
                "phoneNumber" to cleanPhone,
                "statusNote" to statusNote.trim().take(160),
                "favorite" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleContactFavorite(contactId: String, favorite: Boolean): Result<Unit> {
        var docPath = "users/unknown/contacts/$contactId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("contacts").document(contactId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "favorite" to favorite,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteContact(contactId: String): Result<Unit> {
        var docPath = "users/unknown/contacts/$contactId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("contacts").document(contactId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- REAL-TIME CALL SIGNALING ---

    fun observeIncomingCalls(uid: String): Flow<List<CallSignal>> =
        db.collection("call_signals")
            .whereEqualTo("calleeUid", uid)
            .whereEqualTo("status", "RINGING")
            .snapshots()
            .map { snap ->
                snap.toObjects(CallSignal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .handleStreamErrors(uid, OperationType.LIST, "call_signals")

    suspend fun dispatchRealTimeCallSignal(
        callerName: String,
        callerPhone: String,
        targetPhone: String,
        callType: CallType,
        serverName: String,
        freeCall: Boolean
    ): Result<String?> {
        return try {
            val uid = requireUserId()
            val phoneKey = targetPhone.filter { it.isDigit() }
            if (phoneKey.isBlank()) return Result.success(null)
            val dirSnap = db.collection("phone_directory").document(phoneKey).get().await()
            val calleeUid = dirSnap.getString("ownerUid") ?: return Result.success(null)
            val sigRef = db.collection("call_signals").document()
            sigRef.set(
                mapOf(
                    "callerUid" to uid,
                    "callerName" to callerName.trim().ifBlank { "EFecall User" }.take(80),
                    "callerPhone" to callerPhone.trim().ifBlank { "+968" }.take(40),
                    "calleeUid" to calleeUid,
                    "calleePhone" to targetPhone.trim().take(40),
                    "callType" to callType.name,
                    "serverName" to serverName.trim().ifBlank { "Muscat Free VoIP #1" }.take(80),
                    "freeCall" to freeCall,
                    "status" to "RINGING",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(sigRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "call_signals")
            Result.failure(e)
        }
    }

    suspend fun updateCallSignalStatus(signalId: String, status: String): Result<Unit> {
        val path = "call_signals/$signalId"
        return try {
            requireUserId()
            if (signalId.isBlank()) return Result.success(Unit)
            db.collection("call_signals").document(signalId).update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CALLS ---

    fun observeCalls(uid: String): Flow<List<CallLog>> =
        db.collection("users").document(uid).collection("calls")
            .snapshots()
            .map { snap ->
                snap.toObjects(CallLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .handleStreamErrors(uid, OperationType.LIST, "users/$uid/calls")

    suspend fun logCall(
        peerName: String,
        peerPhone: String,
        callType: CallType,
        direction: CallDirection,
        durationSec: Long,
        serverName: String,
        freeCall: Boolean
    ): Result<Unit> {
        var docPath = "users/unknown/calls"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("calls").document()
            docPath = ref.path
            val payload = mapOf(
                "userId" to uid,
                "peerName" to peerName.trim().ifBlank { "EFecall Contact" }.take(80),
                "peerPhone" to peerPhone.trim().ifBlank { "+968" }.take(40),
                "callType" to callType.name,
                "direction" to direction.name,
                "durationSec" to durationSec.coerceIn(0L, 86400L),
                "serverName" to serverName.trim().ifBlank { "Muscat Free VoIP #1" }.take(80),
                "freeCall" to freeCall,
                "createdAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- CHATS & MESSAGES ---

    fun observeChats(uid: String): Flow<List<ChatThread>> =
        db.collection("chats")
            .whereArrayContains("participantUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
            .handleStreamErrors(uid, OperationType.LIST, "chats")

    fun observeMessages(chatId: String, uid: String): Flow<List<ChatMessage>> =
        db.collection("chats").document(chatId).collection("messages")
            .whereArrayContains("participantUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }
            .handleStreamErrors(uid, OperationType.LIST, "chats/$chatId/messages")

    suspend fun createOrGetChat(peerName: String, peerPhone: String): Result<String> {
        var docPath = "chats"
        return try {
            val uid = requireUserId()
            val cleanPhone = peerPhone.trim().ifBlank { "+968" }.take(40)
            val cleanName = peerName.trim().ifBlank { cleanPhone }.take(80)
            val chatId = isSafeId("chat_${uid}_${cleanPhone}")
            val ref = db.collection("chats").document(chatId)
            docPath = ref.path
            val existing = ref.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "participantUids" to listOf(uid),
                    "peerName" to cleanName,
                    "peerPhone" to cleanPhone,
                    "lastMessage" to "Encrypted chat started via EFecall Free Server",
                    "lastMessageType" to MessageType.TEXT.name,
                    "unreadCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        chatId: String,
        messageType: MessageType,
        text: String,
        mediaName: String? = null,
        mediaMeta: String? = null,
        durationSec: Long = 0L
    ): Result<Unit> {
        var docPath = "chats/$chatId/messages"
        return try {
            val uid = requireUserId()
            val chatRef = db.collection("chats").document(chatId)
            val chatSnap = chatRef.get().await()
            val participants = (chatSnap.get("participantUids") as? List<*>)
                ?.filterIsInstance<String>()
                ?.take(10)
                ?.ifEmpty { listOf(uid) }
                ?: listOf(uid)

            val msgRef = chatRef.collection("messages").document()
            docPath = msgRef.path
            val cleanText = text.trim().take(2000)
            val msgPayload = mutableMapOf<String, Any>(
                "chatId" to chatId,
                "senderId" to uid,
                "participantUids" to participants,
                "messageType" to messageType.name,
                "text" to cleanText,
                "durationSec" to durationSec.coerceIn(0L, 86400L),
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (!mediaName.isNullOrBlank()) msgPayload["mediaName"] = mediaName.take(200)
            if (!mediaMeta.isNullOrBlank()) msgPayload["mediaMeta"] = mediaMeta.take(500)

            msgRef.set(msgPayload).await()

            val previewText = when (messageType) {
                MessageType.TEXT -> cleanText.take(500)
                MessageType.PHOTO -> "Photo: ${mediaName ?: "Image"}"
                MessageType.VIDEO -> "Video: ${mediaName ?: "Clip"}"
                MessageType.VOICE -> "Voice message (${durationSec}s)"
                MessageType.FILE -> "File: ${mediaName ?: "Document"}"
                MessageType.CALL -> cleanText.take(500)
            }
            chatRef.update(
                mapOf(
                    "lastMessage" to previewText,
                    "lastMessageType" to messageType.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- ADMIN PANEL OPERATIONS ---

    fun isCurrentUserAdmin(): Boolean {
        val email = auth.currentUser?.email ?: return false
        val verified = auth.currentUser?.isEmailVerified ?: false
        return email.equals("tv0664788@gmail.com", ignoreCase = true) && verified
    }

    fun observeAllUsersAdmin(uid: String): Flow<List<UserProfile>> =
        db.collection("users")
            .snapshots()
            .map { snap ->
                snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .handleStreamErrors(uid, OperationType.LIST, "users")

    fun observeAllCountriesAdmin(uid: String): Flow<List<CountryConfig>> =
        db.collection("countries")
            .snapshots()
            .map { snap ->
                snap.toObjects(CountryConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { if (it.dialCode == "+968") "0" else it.name }
            }
            .handleStreamErrors(uid, OperationType.LIST, "countries")

    fun observeAllServersAdmin(uid: String): Flow<List<VoiceServer>> =
        db.collection("servers")
            .snapshots()
            .map { snap ->
                snap.toObjects(VoiceServer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareByDescending<VoiceServer> { it.freeServer }.thenBy { it.latencyMs })
            }
            .handleStreamErrors(uid, OperationType.LIST, "servers")

    suspend fun seedAdminDefaultsIfEmpty(): Result<Unit> {
        return try {
            requireUserId()
            if (!isCurrentUserAdmin()) return Result.success(Unit)
            val existingCountries = db.collection("countries").limit(1).get().await()
            if (existingCountries.isEmpty) {
                DefaultSeeds.defaultCountries.forEach { country ->
                    db.collection("countries").document(country.id).set(
                        mapOf(
                            "name" to country.name,
                            "dialCode" to country.dialCode,
                            "flagEmoji" to country.flagEmoji,
                            "enabled" to country.enabled,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            val existingServers = db.collection("servers").limit(1).get().await()
            if (existingServers.isEmpty) {
                DefaultSeeds.defaultServers.forEach { srv ->
                    db.collection("servers").document(srv.id).set(
                        mapOf(
                            "name" to srv.name,
                            "region" to srv.region,
                            "host" to srv.host,
                            "port" to srv.port,
                            "freeServer" to srv.freeServer,
                            "active" to srv.active,
                            "latencyMs" to srv.latencyMs,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "admin_seed")
            Result.failure(e)
        }
    }

    suspend fun setUserBlocked(targetUserId: String, blocked: Boolean): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            db.collection("users").document(targetUserId).update(
                mapOf(
                    "blocked" to blocked,
                    "active" to !blocked,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addCountry(name: String, dialCode: String, flagEmoji: String): Result<Unit> {
        var path = "countries"
        return try {
            requireUserId()
            val cleanCode = if (dialCode.trim().startsWith("+")) dialCode.trim() else "+${dialCode.trim()}"
            val docId = isSafeId("cty_${cleanCode.removePrefix("+")}_${name.trim().lowercase()}")
            val ref = db.collection("countries").document(docId)
            path = ref.path
            ref.set(
                mapOf(
                    "name" to name.trim().take(80),
                    "dialCode" to cleanCode.take(10),
                    "flagEmoji" to flagEmoji.trim().ifBlank { "\uD83C\uDF10" }.take(16),
                    "enabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleCountryEnabled(countryId: String, enabled: Boolean): Result<Unit> {
        val path = "countries/$countryId"
        return try {
            requireUserId()
            db.collection("countries").document(countryId).update(
                mapOf(
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCountry(countryId: String): Result<Unit> {
        val path = "countries/$countryId"
        return try {
            requireUserId()
            db.collection("countries").document(countryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addServer(
        name: String,
        region: String,
        host: String,
        port: Long,
        freeServer: Boolean,
        latencyMs: Long
    ): Result<Unit> {
        var path = "servers"
        return try {
            requireUserId()
            val ref = db.collection("servers").document()
            path = ref.path
            ref.set(
                mapOf(
                    "name" to name.trim().take(80),
                    "region" to region.trim().take(80),
                    "host" to host.trim().take(160),
                    "port" to port.coerceIn(1L, 65535L),
                    "freeServer" to freeServer,
                    "active" to true,
                    "latencyMs" to latencyMs.coerceIn(0L, 9999L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleServerActive(serverId: String, active: Boolean): Result<Unit> {
        val path = "servers/$serverId"
        return try {
            requireUserId()
            db.collection("servers").document(serverId).update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteServer(serverId: String): Result<Unit> {
        val path = "servers/$serverId"
        return try {
            requireUserId()
            db.collection("servers").document(serverId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
