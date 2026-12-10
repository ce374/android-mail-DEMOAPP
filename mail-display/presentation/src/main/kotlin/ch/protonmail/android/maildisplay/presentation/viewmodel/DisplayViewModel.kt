/*
 * Copyright (c) 2026 Proton Technologies AG
 */
package ch.protonmail.android.maildisplay.presentation.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ch.protonmail.android.maildisplay.domain.repository.DisplayMailManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DisplayViewModel @Inject constructor(
    private val manager: DisplayMailManager
) : ViewModel() {

    data class UiState(val busy: Boolean = false, val message: String? = null)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    fun onImport(uri: Uri) = viewModelScope.launch {
        _state.value = UiState(busy = true, message = null)
        val result = manager.importPackage(uri)
        _state.value = UiState(
            busy = false,
            message = result.fold(
                ifLeft = { it.javaClass.simpleName },
                ifRight = { "Imported ${it.emailCount} emails in ${it.conversationCount} conversations" }
            )
        )
    }

    fun onExport(uri: Uri) = viewModelScope.launch {
        _state.value = UiState(busy = true, message = null)
        val result = manager.exportPackage(uri)
        _state.value = UiState(
            busy = false,
            message = result.fold(
                ifLeft = { it.javaClass.simpleName },
                ifRight = { "Mailbox package exported (${it.emailCount} emails)" }
            )
        )
    }
}
