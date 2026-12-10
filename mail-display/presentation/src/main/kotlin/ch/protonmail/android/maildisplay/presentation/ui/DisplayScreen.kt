/*
 * Copyright (c) 2026 Proton Technologies AG
 */
package ch.protonmail.android.maildisplay.presentation.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ch.protonmail.android.design.compose.component.ProtonMainSettingsItem
import ch.protonmail.android.design.compose.component.ProtonSettingsTopBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import ch.protonmail.android.design.compose.theme.ProtonInvertedTheme
import androidx.compose.material3.Text
import ch.protonmail.android.maildisplay.presentation.R
import ch.protonmail.android.maildisplay.presentation.viewmodel.DisplayViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisplayScreen(
    modifier: Modifier = Modifier,
    onBackClick: () -> Unit,
    viewModel: DisplayViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.onImport(it) } }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> uri?.let { viewModel.onExport(it) } }

    ProtonInvertedTheme {
        Scaffold(
            modifier = modifier,
            topBar = {
                ProtonSettingsTopBar(
                    title = stringResource(id = R.string.mail_display_title),
                    onBackClick = onBackClick
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                ProtonMainSettingsItem(
                    name = stringResource(id = R.string.mail_display_import),
                    iconRes = R.drawable.ic_display_import,
                    onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream")) }
                )
                ProtonMainSettingsItem(
                    name = stringResource(id = R.string.mail_display_export),
                    iconRes = R.drawable.ic_display_export,
                    onClick = { exportLauncher.launch("mailbox.zip") }
                )
                state.message?.let { msg ->
                    Text(
                        text = msg,
                        modifier = Modifier.fillMaxWidth().padding(16.dp)
                    )
                }
            }
        }
    }
}
