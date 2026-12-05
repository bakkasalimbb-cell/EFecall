package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val countryCode: String = "+968",
    val countryName: String = "Oman",
    val phoneVerified: Boolean = false,
    val about: String = "Available on EFecall Free Calling",
    val photoUrl: String = "",
    val blocked: Boolean = false,
    val active: Boolean = true,
    val selectedServerId: String = "srv_oman_free_1",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CountryConfig(
    @DocumentId val id: String = "",
    val name: String = "",
    val dialCode: String = "+968",
    val flagEmoji: String = "🇴🇲",
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VoiceServer(
    @DocumentId val id: String = "",
    val name: String = "",
    val region: String = "",
    val host: String = "",
    val port: Long = 5060L,
    val freeServer: Boolean = true,
    val active: Boolean = true,
    val latencyMs: Long = 18L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ContactEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val countryCode: String = "+968",
    val phoneNumber: String = "",
    val statusNote: String = "On EFecall Free Calls",
    val favorite: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class CallType { VOICE, VIDEO }
enum class CallDirection { OUTGOING, INCOMING, MISSED }

@Keep
@IgnoreExtraProperties
data class CallSignal(
    @DocumentId val id: String = "",
    val callerUid: String = "",
    val callerName: String = "",
    val callerPhone: String = "",
    val calleeUid: String = "",
    val calleePhone: String = "",
    val callType: String = CallType.VOICE.name,
    val serverName: String = "Muscat Free VoIP #1",
    val freeCall: Boolean = true,
    val status: String = "RINGING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedCallType(): CallType =
        enumValues<CallType>().firstOrNull { it.name == callType } ?: CallType.VOICE
}

@Keep
@IgnoreExtraProperties
data class CallLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val peerName: String = "",
    val peerPhone: String = "",
    val callType: String = CallType.VOICE.name,
    val direction: String = CallDirection.OUTGOING.name,
    val durationSec: Long = 0L,
    val serverName: String = "Oman Free Relay #1",
    val freeCall: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun resolvedCallType(): CallType =
        enumValues<CallType>().firstOrNull { it.name == callType } ?: CallType.VOICE

    fun resolvedDirection(): CallDirection =
        enumValues<CallDirection>().firstOrNull { it.name == direction } ?: CallDirection.OUTGOING
}

enum class MessageType { TEXT, PHOTO, VIDEO, VOICE, FILE, CALL }

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val peerName: String = "",
    val peerPhone: String = "",
    val lastMessage: String = "",
    val lastMessageType: String = MessageType.TEXT.name,
    val unreadCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedLastMessageType(): MessageType =
        enumValues<MessageType>().firstOrNull { it.name == lastMessageType } ?: MessageType.TEXT
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val participantUids: List<String> = emptyList(),
    val messageType: String = MessageType.TEXT.name,
    val text: String = "",
    val mediaName: String = "",
    val mediaMeta: String = "",
    val durationSec: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun resolvedMessageType(): MessageType =
        enumValues<MessageType>().firstOrNull { it.name == messageType } ?: MessageType.TEXT
}

data class AppSettings(
    val hdAudio: Boolean = true,
    val lowDataMode: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val darkMode: Boolean? = null
)

object DefaultSeeds {
    val defaultCountries = listOf(
        CountryConfig(id = "om", name = "Oman", dialCode = "+968", flagEmoji = "\uD83C\uDDF4\uD83C\uDDF2", enabled = true),
        CountryConfig(id = "bd", name = "Bangladesh", dialCode = "+880", flagEmoji = "\uD83C\uDDE7\uD83C\uDDE9", enabled = true),
        CountryConfig(id = "ae", name = "United Arab Emirates", dialCode = "+971", flagEmoji = "\uD83C\uDDE6\uD83C\uDDEA", enabled = true),
        CountryConfig(id = "sa", name = "Saudi Arabia", dialCode = "+966", flagEmoji = "\uD83C\uDDF8\uD83C\uDDE6", enabled = true),
        CountryConfig(id = "qa", name = "Qatar", dialCode = "+974", flagEmoji = "\uD83C\uDDF6\uD83C\uDDE6", enabled = true),
        CountryConfig(id = "kw", name = "Kuwait", dialCode = "+965", flagEmoji = "\uD83C\uDDF0\uD83C\uDDFC", enabled = true),
        CountryConfig(id = "in", name = "India", dialCode = "+91", flagEmoji = "\uD83C\uDDEE\uD83C\uDDF3", enabled = true),
        CountryConfig(id = "my", name = "Malaysia", dialCode = "+60", flagEmoji = "\uD83C\uDDF2\uD83C\uDDFE", enabled = true),
        CountryConfig(id = "gb", name = "United Kingdom", dialCode = "+44", flagEmoji = "\uD83C\uDDEC\uD83C\uDDE7", enabled = true),
        CountryConfig(id = "us", name = "United States", dialCode = "+1", flagEmoji = "\uD83C\uDDFA\uD83C\uDDF8", enabled = true)
    )

    val defaultServers = listOf(
        VoiceServer(
            id = "srv_oman_free_1",
            name = "Muscat Free VoIP #1",
            region = "Oman (Gulf)",
            host = "free-mct1.efecall.net",
            port = 5060L,
            freeServer = true,
            active = true,
            latencyMs = 16L
        ),
        VoiceServer(
            id = "srv_dhaka_free_1",
            name = "Dhaka Free Relay",
            region = "Bangladesh (Asia)",
            host = "free-dac1.efecall.net",
            port = 5060L,
            freeServer = true,
            active = true,
            latencyMs = 24L
        ),
        VoiceServer(
            id = "srv_dubai_free_1",
            name = "Dubai Gulf Free Node",
            region = "UAE (Middle East)",
            host = "free-dxb1.efecall.net",
            port = 5062L,
            freeServer = true,
            active = true,
            latencyMs = 19L
        ),
        VoiceServer(
            id = "srv_sg_free_1",
            name = "Singapore Global Free",
            region = "Singapore (Global)",
            host = "free-sin1.efecall.net",
            port = 5064L,
            freeServer = true,
            active = true,
            latencyMs = 32L
        )
    )
}
