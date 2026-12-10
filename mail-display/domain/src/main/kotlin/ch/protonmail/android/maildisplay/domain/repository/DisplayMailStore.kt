/*
 * Copyright (c) 2026 Proton Technologies AG
 *
 * In-memory store backing the Display feature. Repository implementations consult it first:
 * when it holds data for the active user they serve/merge demo data, otherwise they fall
 * through to the real Rust-backed path untouched.
 */

package ch.protonmail.android.maildisplay.domain.repository

import android.net.Uri
import ch.protonmail.android.mailattachments.domain.model.AttachmentId
import ch.protonmail.android.mailattachments.domain.model.AttachmentMetadata
import ch.protonmail.android.mailcommon.domain.model.ConversationId
import ch.protonmail.android.mailconversation.domain.entity.Conversation
import ch.protonmail.android.mailconversation.domain.entity.ConversationWithMessages
import ch.protonmail.android.maillabel.domain.model.LabelId
import ch.protonmail.android.maildisplay.domain.model.DisplayAttachmentFile
import ch.protonmail.android.maildisplay.domain.model.DisplayBodyContent
import ch.protonmail.android.maildisplay.domain.model.DisplayPackage
import ch.protonmail.android.mailmessage.domain.model.Message
import ch.protonmail.android.mailmessage.domain.model.MessageId
import me.proton.core.domain.entity.UserId

interface DisplayMailStore {

    /** True when demo data is loaded for [userId]: repositories serve demo data then. */
    fun isActive(userId: UserId): Boolean

    /** True when any user has demo data: outbound real operations (send) are blocked then. */
    fun isBlockingSends(): Boolean

    fun replaceAll(userId: UserId, packageModel: DisplayPackage)

    fun packageForExport(userId: UserId): DisplayPackage?

    fun messages(userId: UserId, labelId: LabelId?): List<Message>

    fun findMessage(userId: UserId, messageId: MessageId): Message?

    fun conversations(userId: UserId, labelId: LabelId?): List<Conversation>

    fun findConversationWithMessages(
        userId: UserId,
        conversationId: ConversationId,
        labelId: LabelId?
    ): ConversationWithMessages?

    fun bodyContent(userId: UserId, messageId: MessageId): DisplayBodyContent?

    fun attachmentMetadata(userId: UserId, messageId: MessageId): List<AttachmentMetadata>

    fun inlineImage(userId: UserId, messageId: MessageId, contentId: String): Pair<ByteArray, String>?

    fun attachmentBytes(userId: UserId, attachmentId: AttachmentId): DisplayAttachmentFile?

    /** Applies read=true; returns the ids that were demo messages. */
    fun markRead(userId: UserId, messageIds: List<MessageId>, unread: Boolean): List<MessageId>

    /** Applies starred; returns the ids that were demo messages. */
    fun markStarred(userId: UserId, messageIds: List<MessageId>, starred: Boolean): List<MessageId>

    /** Moves to an exclusive location; returns the ids that were demo messages. */
    fun move(userId: UserId, messageIds: List<MessageId>, toLabelId: LabelId): List<MessageId>

    /** Deletes; returns the ids that were demo messages. */
    fun delete(userId: UserId, messageIds: List<MessageId>): List<MessageId>
}
