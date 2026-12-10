/*
 * Copyright (c) 2026 Proton Technologies AG
 *
 * ZIP codec for the Display mailbox package (see mail-display/docs/PACKAGE_FORMAT.md).
 * Reads and writes manifest.json + emails/*.json + attachments/ + inline/.
 * kotlinx.serialization Json with lenient mode; fully local, no network.
 */

package ch.protonmail.android.maildisplay.data.codec

import ch.protonmail.android.maildisplay.domain.model.DisplayAttachmentSpec
import ch.protonmail.android.maildisplay.domain.model.DisplayEmailSpec
import ch.protonmail.android.maildisplay.domain.model.DisplayInlineImageSpec
import ch.protonmail.android.maildisplay.domain.model.DisplayPackage
import ch.protonmail.android.maildisplay.domain.model.DisplayParticipant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class ManifestJson(
    val formatVersion: Int = 1,
    val generator: String? = null,
    val created: String? = null,
    @SerialName("mailbox") val mailbox: MailboxJson? = null
) {
    @Serializable
    data class MailboxJson(val name: String? = null)
}

@Serializable
data class EmailJson(
    val id: String,
    @SerialName("conversationId") val conversationId: String? = null,
    val subject: String = "",
    val location: String = "inbox",
    val starred: Boolean = false,
    val unread: Boolean = false,
    val time: String,
    val sender: StringJson? = null,
    val to: List<StringJson> = emptyList(),
    val cc: List<StringJson> = emptyList(),
    val bcc: List<StringJson> = emptyList(),
    val body: BodyJson? = null,
    val attachments: List<AttachmentJson> = emptyList(),
    @SerialName("inlineImages") val inlineImages: List<InlineJson> = emptyList(),
    val headers: Map<String, String> = emptyMap()
) {
    @Serializable
    data class BodyJson(
        val mimeType: String = "text/html",
        val html: String? = null,
        @SerialName("contentFile") val contentFile: String? = null
    )

    @Serializable
    data class AttachmentJson(
        val filename: String,
        val mimeType: String,
        val disposition: String = "attachment",
        @SerialName("contentFile") val contentFile: String
    )

    @Serializable
    data class InlineJson(
        @SerialName("contentId") val contentId: String,
        val mimeType: String,
        @SerialName("contentFile") val contentFile: String
    )
}

/** Addresses can be either a plain string or {"name":..., "address":...}; normalize both. */
@Serializable(with = StringJson.Companion::class)
data class StringJson(val raw: String, val name: String = "", val address: String = "") {
    companion object : kotlinx.serialization.KSerializer<StringJson> by run {
        val delegate = kotlinx.serialization.builtins.String.serializer()
        object : kotlinx.serialization.KSerializer<StringJson> {
            override val descriptor = delegate.descriptor
            override fun deserialize(decoder: kotlinx.serialization.encoding.Decoder) = parse(delegate.deserialize(decoder))
            override fun serialize(encoder: kotlinx.serialization.encoding.Encoder, value: StringJson) =
                delegate.serialize(encoder, value.raw)
        }
    }

    val parsedName get() = name
    val parsedAddress get() = address

    companion object {
        private val pattern = Regex("""^(.*?)\s*<([^>]*)>\s*$""")
        fun parse(raw: String): StringJson {
            val m = pattern.find(raw.trim())
            return if (m != null) StringJson(raw, m.groupValues[1].trim(), m.groupValues[2].trim())
            else StringJson(raw, "", raw.trim())
        }
    }
}

private val json = Json { ignoreUnknownKeys = true; isLenient = true }

object DisplayPackageCodec {

    fun read(input: InputStream, issues: MutableList<String>): DisplayPackage? {
        val files = mutableMapOf<String, ByteArray>()
        ZipInputStream(input.buffered()).use { zis ->
            while (true) {
                val entry: ZipEntry? = zis.nextEntry ?: break
                if (!entry.isDirectory) {
                    files[entry.name] = zis.readBytes()
                }
            }
        }
        val manifestBytes = files["manifest.json"] ?: run {
            issues.add("manifest.json is missing"); return null
        }
        val manifest = try {
            json.decodeFromString(ManifestJson.serializer(), manifestBytes.decodeUTF8())
        } catch (t: Throwable) {
            issues.add("manifest.json is not valid JSON: ${t.message}"); return null
        }
        if (manifest.formatVersion != 1) issues.add("Unexpected formatVersion ${manifest.formatVersion}, expected 1 (continuing)")

        val emailFiles = files.filterKeys { it.startsWith("emails/") && it.endsWith(".json") }
        if (emailFiles.isEmpty()) issues.add("No emails/*.json entries found")
        val emails = mutableListOf<DisplayEmailSpec>()
        for ((path, bytes) in emailFiles) {
            try {
                val e = json.decodeFromString(EmailJson.serializer(), bytes.decodeUTF8())
                val bodyHtml: String = when {
                    e.body?.contentFile != null -> files[e.body.contentFile]?.decodeUTF8() ?: run {
                        issues.add("$path: body.contentFile ${e.body.contentFile} missing from ZIP"); continue
                    }
                    e.body?.html != null -> e.body.html
                    else -> ""
                }
                val isHtml = (e.body?.mimeType ?: "text/html").contains("html", ignoreCase = true)
                val sender = e.sender ?: StringJson.parse("display@local")
                val senderP = DisplayParticipant(
                    name = sender.parsedName.ifBlank { sender.parsedAddress },
                    address = sender.parsedAddress
                )
                fun toP(x: StringJson) = DisplayParticipant(name = x.parsedName.ifBlank { x.parsedAddress }, address = x.parsedAddress)

                val attachments = e.attachments.map { a ->
                    val data = files[a.contentFile] ?: run {
                        issues.add("$path: attachment ${a.contentFile} missing from ZIP"); ByteArray(0)
                    }
                    DisplayAttachmentSpec(a.filename, a.mimeType, a.disposition, data)
                }
                val inline = e.inlineImages.map { i ->
                    val data = files[i.contentFile] ?: run {
                        issues.add("$path: inline image ${i.contentFile} missing from ZIP"); ByteArray(0)
                    }
                    DisplayInlineImageSpec(i.contentId, i.mimeType, data)
                }
                val timeEpoch = try {
                    java.time.Instant.parse(e.time).epochSecond
                } catch (t: Throwable) {
                    issues.add("$path: cannot parse time '${e.time}' (ISO-8601 expected); defaulting to now")
                    java.time.Instant.now().epochSecond
                }
                emails.add(
                    DisplayEmailSpec(
                        id = e.id,
                        conversationId = e.conversationId ?: e.id,
                        subject = e.subject,
                        location = e.location.lowercase(),
                        starred = e.starred,
                        unread = e.unread,
                        timeEpochSeconds = timeEpoch,
                        sender = senderP,
                        to = e.to.map { toP(it) },
                        cc = e.cc.map { toP(it) },
                        bcc = e.bcc.map { toP(it) },
                        bodyHtml = bodyHtml,
                        bodyIsHtml = isHtml,
                        headers = e.headers,
                        attachments = attachments,
                        inlineImages = inline
                    )
                )
            } catch (t: Throwable) {
                issues.add("$path: ${t.message}")
            }
        }
        if (emails.isEmpty()) return null
        return DisplayPackage(
            formatVersion = manifest.formatVersion,
            generator = manifest.generator,
            created = manifest.created,
            mailboxName = manifest.mailbox?.name,
            emails = emails
        )
    }

    fun write(output: OutputStream, pkg: DisplayPackage) {
        ZipOutputStream(output.buffered()).use { zos ->
            fun entry(name: String, bytes: ByteArray) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
            val manifest = ManifestJson(
                formatVersion = pkg.formatVersion,
                generator = pkg.generator ?: "proton-mail-android-display",
                created = pkg.created ?: java.time.Instant.now().toString(),
                mailbox = ManifestJson.MailboxJson(pkg.mailboxName)
            )
            entry("manifest.json", json.encodeToString(ManifestJson.serializer(), manifest).toByteArray())
            pkg.emails.forEach { e ->
                fun p(x: DisplayParticipant): StringJson =
                    if (x.name.isBlank() || x.name == x.address) StringJson(x.address)
                    else StringJson("${x.name} <${x.address}>")
                val bodyJson = EmailJson.BodyJson(
                    mimeType = if (e.bodyIsHtml) "text/html" else "text/plain",
                    html = e.bodyHtml
                )
                val emailJson = EmailJson(
                    id = e.id,
                    conversationId = if (e.conversationId == e.id) null else e.conversationId,
                    subject = e.subject,
                    location = e.location,
                    starred = e.starred,
                    unread = e.unread,
                    time = java.time.Instant.ofEpochSecond(e.timeEpochSeconds).toString(),
                    sender = p(e.sender),
                    to = e.to.map { p(it) },
                    cc = e.cc.map { p(it) },
                    bcc = e.bcc.map { p(it) },
                    body = bodyJson,
                    attachments = e.attachments.map {
                        EmailJson.AttachmentJson(it.filename, it.mimeType, it.disposition, "attachments/${e.id}/${it.filename}")
                    },
                    inlineImages = e.inlineImages.map {
                        EmailJson.InlineJson(it.contentId, it.mimeType, "inline/${e.id}/${it.contentId}")
                    },
                    headers = e.headers
                )
                entry("emails/${e.id}.json", json.encodeToString(EmailJson.serializer(), emailJson).toByteArray())
                e.attachments.forEach { a -> entry("attachments/${e.id}/${a.filename}", a.bytes) }
                e.inlineImages.forEach { i -> entry("inline/${e.id}/${i.contentId}", i.bytes) }
            }
        }
    }
}

private fun ByteArray.decodeUTF8(): String = toString(Charsets.UTF_8)
