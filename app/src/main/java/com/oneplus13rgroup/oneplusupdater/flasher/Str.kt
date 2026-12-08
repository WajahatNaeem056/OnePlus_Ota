package com.oneplus13rgroup.oneplusupdater.flasher

import android.content.Context
import androidx.annotation.StringRes

/** App context so non-UI code (engines, service) can get string resources. */
object Str {
    private lateinit var app: Context

    fun init(context: Context) { app = context.applicationContext }

    fun get(@StringRes id: Int, vararg args: Any): String = app.getString(id, *args)
}
