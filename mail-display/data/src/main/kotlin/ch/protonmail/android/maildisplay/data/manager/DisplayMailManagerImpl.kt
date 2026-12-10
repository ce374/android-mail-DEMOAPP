/*
 * Copyright (c) 2026 Proton Technologies AG
 *
 * DisplayMailManager implementation: SAF stream -> codec -> store, and back.
 * Entirely local; never performs any mail or network operation.
 */

package ch.protonmail.android.maildisplay.data.manager

import android.content.Context
import android.net.Uri
import arrow.core.Either
import ch.protonmail.android.mailcommon.domain.model.DataError
import ch.protonmail.android.maildisplay.data.codec.DisplayPackageCodec
import ch.protonmail.android.maildisplay.data.store.InMemoryDisplayMailStore
import ch.protonmail.android.maildisplay.domain.model.DisplayError
import ch.protonmail.android.maildisplay.domain.model.DisplaySummary
import ch.protonmail.android.maildisplay.domain.repository.DisplayMailManager
import ch.protonmail.android.maildisplay.domain.repository.DisplayMailStore
import ch.protonmail.android.mailsession.domain.usecase.ObservePrimaryUserId
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DisplayMailManagerImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val observePrimaryUserId: ObservePrimaryUserId,
    private val store: InMemoryDisplayMailStore
) : DisplayMailManager {

    override suspend fun importPackage(uri: Uri): Either<DisplayError, DisplaySummary> = withContext(Dispatchers.IO) {
        val userId = observePrimaryUserId().firstOrNull() ?: return@withContext Either.Left(DisplayError.NoActiveUser)
        val issues = mutableListOf<String>()
        val pkg = try {
            context.contentResolver.openInputStream(uri)?.use { DisplayPackageCodec.read(it, issues) }
        } catch (t: Throwable) {
            null
        } ?: return@withContext Either.Left(
            DisplayError.InvalidPackage(issues.ifEmpty { listOf("Could not read ZIP") })
        )
        if (issues.isNotEmpty()) {
            // Recoverable issues were recorded; import continues when data was produced.
        }
        store.replaceAll(userId, pkg)
        Either.Right(
            DisplaySummary(
                emailCount = pkg.emails.size,
                conversationCount = pkg.emails.map { it.conversationId }.distinct().size,
                packageName = pkg.mailboxName
            )
        )
    }

    override suspend fun exportPackage(uri: Uri): Either<DisplayError, DisplaySummary> = withContext(Dispatchers.IO) {
        val userId = observePrimaryUserId().firstOrNull() ?: return@withContext Either.Left(DisplayError.NoActiveUser)
        val pkg = store.packageForExport(userId)
            ?: return@withContext Either.Left(DisplayError.InvalidPackage(listOf("Nothing imported to export")))
        try {
            context.contentResolver.openOutputStream(uri)?.use { DisplayPackageCodec.write(it, pkg) }
                ?: return@withContext Either.Left(DisplayError.Io(null))
        } catch (t: Throwable) {
            return@withContext Either.Left(DisplayError.Io(t.message))
        }
        Either.Right(
            DisplaySummary(
                emailCount = pkg.emails.size,
                conversationCount = pkg.emails.map { it.conversationId }.distinct().size,
                packageName = pkg.mailboxName
            )
        )
    }

    override fun currentSummary(): DisplaySummary? = null
}
