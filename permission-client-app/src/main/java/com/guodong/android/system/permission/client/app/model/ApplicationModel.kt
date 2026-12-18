package com.guodong.android.system.permission.client.app.model

import android.graphics.drawable.Drawable

data class ApplicationModel(
    val packageName: String,
    val icon: Drawable,
    val name: String,
    val version: String,
    val isSystem: Boolean,
)
