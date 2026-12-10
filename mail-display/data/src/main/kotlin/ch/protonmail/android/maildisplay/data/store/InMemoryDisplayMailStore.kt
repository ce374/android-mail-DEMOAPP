/*
 * Copyright (c) 2026 Proton Technologies AG
 *
 * Default in-memory DisplayMailStore. Holds the imported package per user; serves
 * app domain models (Message/Conversation/...) built from the imported data.
 * No persistence beyond process lifetime; no network access anywhere.
 */

package ch.protonmail.android.maildisplay.data.store

import ch.protonmail.android.mailattachments.domain.model.AttachmentCount
import ch.protonmail.android.mailattachments.domain.model.AttachmentDisposition
import ch.protonmail.android.mailattachments.domain.model.AttachmentId
import ch.protonmail.android.mailattachments.domain.model.AttachmentMetadata
import ch.protonmail.android.mailattachments.domain.model.AttachmentMimeType
import ch.protonmail.android.mailattachments.domain.model.MimeTypeCategory
import ch.protonmail.android.mailcommon.domain.model.AvatarInformation
import ch.protonmail.android.mailcommon.domain.model.ConversationId
import ch.protonmail.android.mailconversation.domain.entity.Conversation
import ch.protonmail.android.mailconversation.domain.entity.ConversationMessages
import ch.protonmail.android.mailconversation.domain.entity.ConversationWithMessages
import ch.protonmail.android.maillabel.domain.model.CategoryLocation
import ch.protonmail.android.maillabel.domain.model.ExclusiveLocation
import ch.protonmail.android.maillabel.domain.model.Label
import ch.protonmail.android.maillabel.domain.model.LabelId
import ch.protonmail.android.maillabel.domain.model.LabelType
import ch.protonmail.android.maildisplay.domain.model.DisplayAttachmentFile
import ch.protonmail.android.maildisplay.domain.model.DisplayBodyContent
import ch.protonmail.android.maildisplay.domain.model.DisplayPackage
import ch.protonmail.android.maildisplay.domain.model.DisplayEmailSpec
import ch.protonmail.android.maildisplay.domain.repository.DisplayMailStore
import ch.protonmail.android.mailmessage.domain.model.Message
import ch.protonmail.android.mailmessage.domain.model.MessageId
import ch.protonmail.android.mailmessage.domain.model.Participant
import ch.protonmail.android.mailsnooze.domain.model.NoSnooze
import ch.protonmail.android.mailsnooze.domain.model.ConversationSnoozeStatus
import me.proton.core.domain.entity.UserId
import me.proton.core.user.domain.entity.AddressId
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InMemoryDisplayMailStore @Inject constructor() : DisplayMailStore {

    private data class Entry(val pkg: DisplayPackage) {
        val byMessageId: Map<String, DisplayEmailSpec> = pkg.emails.associateBy { it.id }
    }

    private val stores = ConcurrentHashMap<UserId, Entry>()

    // Mutations applied after import are kept here (id -> flags/location), so demo data
    // behaves like real data when the user interacts with it.
    private data class Overrides(var unread: Boolean? = null, var starred: Boolean? = null, var location: String? = null, var deleted: Boolean = false)

    private val overrides = ConcurrentHashMap<String, Overrides>()

    private fun entry(userId: UserId): Entry? = stores[userId]

    override fun isActive(userId: UserId) = entry(userId) != null

    override fun isBlockingSends() = stores.isNotEmpty()

    override fun replaceAll(userId: UserId, packageModel: DisplayPackage) {
        stores[userId] = Entry(packageModel)
    }

    override fun packageForExport(userId: UserId): DisplayPackage? = entry(userId)?.pkg

    private fun effectiveLocation(e: DisplayEmailSpec): String =
        overrides[e.id]?.location ?: e.location

    private fun effectiveUnread(e: DisplayEmailSpec): Boolean =
        overrides[e.id]?.unread ?: e.unread

    private fun effectiveStarred(e: DisplayEmailSpec): Boolean =
        overrides[e.id]?.starred ?: e.starred

    private fun isDeleted(e: DisplayEmailSpec) = overrides[e.id]?.deleted == true

    private fun liveEmails(userId: UserId): List<DisplayEmailSpec> =
        entry(userId)?.pkg?.emails?.filter { !isDeleted(it) } ?: emptyList()

    private fun labelMatches(e: DisplayEmailSpec, labelId: LabelId?): Boolean {
        if (labelId == null) return true
        val id = labelId.id
        val loc = effectiveLocation(e)
        return when (id) {
            "0" -> loc == "inbox"
            "2" -> loc == "sent"
            "3" -> loc == "trash"
            "4" -> loc == "spam"
            "5" -> true // AllMail
            "6" -> loc == "archive"
            "7" -> loc == "sent"
            "10" -> effectiveStarred(e) // Starred
            else -> loc == id
        }
    }

    private fun toLocation(labelIdString: String): String = when (labelIdString) {
        "0" -> "inbox"; "2", "7" -> "sent"; "3" -> "trash"; "4" -> "spam"; "6" -> "archive"; else -> labelIdString
    }

    private fun participant(name: String, address: String) = Participant(address = address, name = name.ifBlank { address })

    private fun avatar(e: DisplayEmailSpec) = AvatarInformation(
        initials = e.sender.name.take(2).uppercase().ifBlank { "P" },
        color = "#6d4aff"
    )

    private fun attachmentMetadata(e: DisplayEmailSpec): List<AttachmentMetadata> =
        e.attachments.mapIndexed { i, a ->
            AttachmentMetadata(
                attachmentId = AttachmentId("${e.id}-att-$i"),
                mimeType = AttachmentMimeType(a.mimeType, MimeTypeCategory.Default),
                disposition = if (a.disposition == "inline") AttachmentDisposition.Inline else AttachmentDisposition.Attachment,
                name = a.filename,
                size = a.bytes.size.toLong(),
                includeInPreview = true
            )
        }

    private fun toMessage(e: DisplayEmailSpec): Message = Message(
        messageId = MessageId(e.id),
        conversationId = ConversationId(e.conversationId),
        time = e.timeEpochSeconds,
        size = e.bodyHtml.toByteArray().size.toLong() + e.attachments.sumOf { it.bytes.size },
        order = e.timeEpochSeconds,
        subject = e.subject,
        isUnread = effectiveUnread(e),
        sender = ch.protonmail.android.mailmessage.domain.model.Sender(
            address = e.sender.address, name = e.sender.name
        ),
        toList = e.to.map { participant(it.name, it.address) },
        ccList = e.cc.map { participant(it.name, it.address) },
        bccList = e.bcc.map { participant(it.name, it.address) },
        expirationTime = 0,
        isReplied = false,
        isRepliedAll = false,
        isForwarded = false,
        isStarred = effectiveStarred(e),
        addressId = AddressId("display"),
        numAttachments = e.attachments.size,
        flags = 0,
        attachmentCount = AttachmentCount(calendar = 0),
        attachmentPreviews = attachmentMetadata(e),
        customLabels = emptyList(),
        avatarInformation = avatar(e),
        exclusiveLocation = ExclusiveLocation.System(
            systemLabelId = ch.protonmail.android.maillabel.domain.model.SystemLabelId.Inbox,
            labelId = LabelId("0")
        ),
        category = CategoryLocation.NoValue,
        isDraft = false,
        isScheduled = false,
        isReplyAllowed = true,
        snoozeInformation = NoSnooze
    )

    override fun messages(userId: UserId, labelId: LabelId?): List<Message> =
        liveEmails(userId).filter { labelMatches(it, labelId) }.sortedByDescending { it.timeEpochSeconds }
            .map { toMessage(it) }

    override fun findMessage(userId: UserId, messageId: MessageId): Message? =
        entry(userId)?.byMessageId?.get(messageId.id)?.let { if (!isDeleted(it)) toMessage(it) else null }

    private fun conversationOf(userId: UserId, group: List<DisplayEmailSpec>): Conversation = Conversation(
        conversationId = ConversationId(group.first().conversationId),
        order = group.maxOf { it.timeEpochSeconds },
        subject = group.first().subject,
        senders = group.map {
            ch.protonmail.android.mailmessage.domain.model.Sender(address = it.sender.address, name = it.sender.name)
        }.distinct(),
        recipients = group.flatMap { it.to }.distinct().map { participant(it.name, it.address) },
        expirationTime = 0,
        numMessages = group.size,
        numUnread = group.count { effectiveUnread(it) },
        numAttachments = group.sumOf { it.attachments.size },
        attachmentCount = AttachmentCount(calendar = 0),
        attachments = group.flatMap { attachmentMetadata(it) },
        isStarred = group.any { effectiveStarred(it) },
        time = group.maxOf { it.timeEpochSeconds },
        size = group.sumOf { it.bodyHtml.toByteArray().size + it.attachments.sumOf { a -> a.bytes.size } },
        customLabels = emptyList(),
        avatarInformation = avatar(group.first()),
        exclusiveLocation = emptyList(),
        snoozeInformation = NoSnooze,
        hiddenMessagesBanner = null
    )

    override fun conversations(userId: UserId, labelId: LabelId?): List<Conversation> =
        liveEmails(userId).filter { labelMatches(it, labelId) }
            .groupBy { it.conversationId }
            .map { (_, group) -> conversationOf(userId, group) }
            .sortedByDescending { it.time }

    override fun findConversationWithMessages(
        userId: UserId,
        conversationId: ConversationId,
        labelId: LabelId?
    ): ConversationWithMessages? {
        val group = liveEmails(userId).filter { it.conversationId == conversationId.id }
        if (group.isEmpty()) return null
        val conv = conversationOf(userId, group)
        val sorted = group.sortedBy { it.timeEpochSeconds }
        val messages = sorted.map { toMessage(it) }
        return ConversationWithMessages(
            conversation = conv,
            messages = ConversationMessages(
                messages = messages,
                messageIdToOpen = messages.lastOrNull()?.messageId
            )
        )
    }

    override fun bodyContent(userId: UserId, messageId: MessageId): DisplayBodyContent? =
        entry(userId)?.byMessageId?.get(messageId.id)?.let {
            DisplayBodyContent(body = it.bodyHtml, isHtml = it.bodyIsHtml)
        }

    override fun attachmentMetadata(userId: UserId, messageId: MessageId): List<AttachmentMetadata> =
        entry(userId)?.byMessageId?.get(messageId.id)?.let { attachmentMetadata(it) } ?: emptyList()

    override fun inlineImage(userId: UserId, messageId: MessageId, contentId: String): Pair<ByteArray, String>? =
        entry(userId)?.byMessageId?.get(messageId.id)?.inlineImages
            ?.firstOrNull { it.contentId == contentId }
            ?.let { it.bytes to it.mimeType }

    override fun attachmentBytes(userId: UserId, attachmentId: AttachmentId): DisplayAttachmentFile? {
        val m = Regex("^(.+)-att-(\\d+)$").find(attachmentId.id) ?: return null
        val (emailId, idx) = m.groupValues[1] to m.groupValues[2].toInt()
        val e = entry(userId)?.byMessageId?.get(emailId) ?: return null
        val a = e.attachments.getOrNull(idx) ?: return null
        return DisplayAttachmentFile(a.filename, a.mimeType, a.bytes)
    }

    private fun touch(id: String) = overrides.getOrPut(id) { Overrides() }

    override fun markRead(userId: UserId, messageIds: List<MessageId>): List<MessageId> {
        val known = entry(userId)?.byMessageId ?: return emptyList()
        return messageIds.filter { known.containsKey(it.id) }.onEach { touch(it.id).unread = false }
    }

    override fun markStarred(userId: UserId, messageIds: List<MessageId>, starred: Boolean): List<MessageId> {
        val known = entry(userId)?.byMessageId ?: return emptyList()
        return messageIds.filter { known.containsKey(it.id) }.onEach { touch(it.id).starred = starred }
    }

    override fun move(userId: UserId, messageIds: List<MessageId>, toLabelId: LabelId): List<MessageId> {
        val known = entry(userId)?.byMessageId ?: return emptyList()
        val target = toLocation(toLabelId.id)
        return messageIds.filter { known.containsKey(it.id) }.onEach { touch(it.id).location = target }
    }

    override fun delete(userId: UserId, messageIds: List<MessageId>): List<MessageId> {
        val known = entry(userId)?.byMessageId ?: return emptyList()
        return messageIds.filter { known.containsKey(it.id) }.onEach { touch(it.id).deleted = true }
    }
}
