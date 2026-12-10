/*
 * Copyright (c) 2026 Proton Technologies AG
 *
 * Domain models for the Display (import/export ZIP mailbox) feature.
 */

package ch.protonmail.android.maildisplay.domain.model

data class DisplayParticipant(val name: String, val address: String)

data class DisplayAttachmentSpec(
    val filename: String,
    val mimeType: String,
    val disposition: String, // "attachment" | "inline"
    val bytes: ByteArray
)

data class DisplayInlineImageSpec(val contentId: String, val mimeType: String, val bytes: ByteArray)

data class DisplayEmailSpec(
    val id: String,
    val conversationId: String,
    val subject: String,
    val location: String,
    val starred: Boolean,
    val unread: Boolean,
    val timeEpochSeconds: Long,
    val sender: DisplayParticipant,
    val to: List<DisplayParticipant>,
    val cc: List<DisplayParticipant>,
    val bcc: List<DisplayParticipant>,
    val bodyHtml: String,
    val bodyIsHtml: Boolean,
    val headers: Map<String, String>,
    val attachments: List<DisplayAttachmentSpec>,
    val inlineImages: List<DisplayInlineImageSpec>
)

data class DisplayPackage(
    val formatVersion: Int,
    val generator: String?,
    val created: String?,
    val mailboxName: String?,
    val emails: List<DisplayEmailSpec>
)

data class DisplaySummary(val emailCount: Int, val conversationCount: Int, val packageName: String?)

data class DisplayBodyContent(val body: String, val isHtml: Boolean)

data class DisplayAttachmentFile(val filename: String, val mimeType: String, val bytes: ByteArray)

sealed interface DisplayError {
    data object NoActiveUser : DisplayError
    data class InvalidPackage(val issues: List<String>) : DisplayError
    data class Io(val message: String?) : DisplayError
}
