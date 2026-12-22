package com.nazzemli.app.sync
// منسوخ من نسخة الحاسوب (sync-spec/kotlin). أي تغيير بالبروتوكول لازم يصير بالطرفين.


import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Sync protocol, version 1.
 *
 * The computer listens on a TCP port and shows a QR code holding [PairingCode].
 * The phone scans it, connects to one of the addresses, and both sides talk in
 * encrypted frames (see [Crypto]) keyed by the QR secret:
 *
 *   phone → computer  Hello
 *   computer → phone  Hello
 *   phone → computer  Changes   (rows the phone changed since its last sync with this computer)
 *   computer → phone  Changes   (rows the computer changed since its last sync with this phone)
 *   each side         Want      (attachment files it is missing)
 *   each side         File...   (the files the other side asked for)  then FilesDone
 *   each side         Bye
 *
 * Rows are merged by "last edit wins" on updatedAt. Deletions travel as rows with deleted=true.
 */
@Serializable
data class PairingCode(
    val v: Int = 1,
    /** the computer's name, shown on the phone */
    val n: String,
    /** the computer's device id */
    val d: String,
    /** LAN addresses to try, in order */
    val ips: List<String>,
    val port: Int,
    /** one-time secret, base64url */
    val k: String,
    /** expires at (epoch ms) */
    val x: Long,
)

@Serializable
sealed interface Msg {
    @Serializable @SerialName("hello")
    data class Hello(val deviceId: String, val name: String, val platform: String, val protocol: Int = 1,
                     /** long-term key for Google Drive sync, sent by the computer once paired */
                     val driveKey: String? = null) : Msg
    @Serializable @SerialName("changes")
    data class Changes(val set: ChangeSet, val sentAt: Long) : Msg
    @Serializable @SerialName("want")
    data class Want(val files: List<String>) : Msg
    @Serializable @SerialName("file")
    data class File(val name: String, val index: Int, val last: Boolean, val data: String) : Msg
    @Serializable @SerialName("files_done")
    data object FilesDone : Msg
    @Serializable @SerialName("bye")
    data object Bye : Msg
    @Serializable @SerialName("error")
    data class Error(val message: String) : Msg
}

val SyncJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; classDiscriminator = "t" }

/** كل الأسطر اللي تغيّرت من وقت معيّن: هاد اللي بيبعته كل جهاز للتاني */
@Serializable
data class ChangeSet(
    val projects: List<com.nazzemli.app.data.Project> = emptyList(),
    val people: List<com.nazzemli.app.data.Person> = emptyList(),
    val items: List<com.nazzemli.app.data.Item> = emptyList(),
    val reminders: List<com.nazzemli.app.data.Reminder> = emptyList(),
    val attachments: List<com.nazzemli.app.data.Attachment> = emptyList(),
    val activity: List<com.nazzemli.app.data.Activity> = emptyList(),
    val steps: List<com.nazzemli.app.data.Step> = emptyList(),
    val links: List<com.nazzemli.app.data.ItemLink> = emptyList(),
) {
    val size: Int get() = projects.size + people.size + items.size + reminders.size + attachments.size + activity.size + steps.size + links.size
}
