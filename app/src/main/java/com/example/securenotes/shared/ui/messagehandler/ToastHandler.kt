package com.example.securenotes.shared.ui.messagehandler

import android.content.Context
import android.widget.Toast

object ToastHandler {
    fun toast(ctx: Context, message: String) =
        Toast.makeText(ctx, message, Toast.LENGTH_SHORT).show()
}
