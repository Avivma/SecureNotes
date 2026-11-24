package com.example.securenotes.features.backup.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.securenotes.R
import com.example.securenotes.features.backup.domain.usecase.ObserveDriveAccountUseCase
import com.example.securenotes.shared.ui.theme.Nocturne
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Only knows whether Google Drive is connected, for the status mark on the cloud icon. */
@HiltViewModel
class DriveStatusViewModel @Inject constructor(
    observeDriveAccount: ObserveDriveAccountUseCase,
) : ViewModel() {
    val isConnected: StateFlow<Boolean> = observeDriveAccount()
        .map { it != null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
}

/**
 * The cloud icon that opens the Drive backup screen. A small mark on its corner
 * shows the connection: a check when connected, a cross when not.
 */
@Composable
fun DriveStatusButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DriveStatusViewModel = hiltViewModel(),
) {
    val isConnected by viewModel.isConnected.collectAsStateWithLifecycle()
    DriveStatusButton(isConnected = isConnected, onClick = onClick, modifier = modifier)
}

@Composable
private fun DriveStatusButton(isConnected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Box {
            Icon(
                painter = painterResource(R.drawable.ic_cloud),
                contentDescription = if (isConnected) "Drive backup, connected" else "Drive backup, not connected",
                tint = Nocturne.primary,
                modifier = Modifier.padding(2.dp),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(13.dp)
                    .background(if (isConnected) CONNECTED_COLOR else Nocturne.error, CircleShape)
                    .border(1.dp, Nocturne.surface, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(if (isConnected) R.drawable.ic_check_small else R.drawable.ic_close_small),
                    contentDescription = null,
                    tint = Nocturne.surface,
                    modifier = Modifier.size(9.dp),
                )
            }
        }
    }
}

private val CONNECTED_COLOR = Color(0xFF51CF66)

@Preview
@Composable
private fun DriveStatusConnectedPreview() {
    DriveStatusButton(isConnected = true, onClick = {})
}

@Preview
@Composable
private fun DriveStatusNotConnectedPreview() {
    DriveStatusButton(isConnected = false, onClick = {})
}
