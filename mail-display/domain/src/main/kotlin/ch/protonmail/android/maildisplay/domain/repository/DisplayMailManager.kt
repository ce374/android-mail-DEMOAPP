/*
 * Copyright (c) 2026 Proton Technologies AG
 *
 * Facade used by the Display screen. Import/export read and write ZIP packages through SAF
 * URIs; no network access ever happens here.
 */

package ch.protonmail.android.maildisplay.domain.repository

import android.net.Uri
import arrow.core.Either
import ch.protonmail.android.maildisplay.domain.model.DisplayError
import ch.protonmail.android.maildisplay.domain.model.DisplaySummary

interface DisplayMailManager {

    /** Parses the ZIP at [uri] and loads it for the active user. Local only. */
    suspend fun importPackage(uri: Uri): Either<DisplayError, DisplaySummary>

    /** Writes the currently loaded package for the active user to [uri] in the same format. */
    suspend fun exportPackage(uri: Uri): Either<DisplayError, DisplaySummary>

    fun currentSummary(): DisplaySummary?
}
