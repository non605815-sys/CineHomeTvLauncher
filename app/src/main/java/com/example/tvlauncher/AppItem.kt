package com.example.tvlauncher

import android.graphics.drawable.Drawable

data class AppItem(
    val packageName: String,
    val activityName: String,
    val label: String,
    val icon: Drawable?,
    val banner: Drawable?,
    val isTvApp: Boolean
)
