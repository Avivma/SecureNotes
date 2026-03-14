package com.example.securenotes.shared.ui.locals

import androidx.compose.runtime.compositionLocalOf
import com.example.securenotes.navigation.ActivityNavigationViewModel

val LocalNavigationViewModel = compositionLocalOf<ActivityNavigationViewModel> {
    error("LocalNavigationViewModel not provided")
}
