package com.bloo.bluelink.data

import android.content.Context
import android.content.SharedPreferences

/** A private SharedPreferences file via the application context, so short-lived components never hold an Activity or Service. */
fun Context.privatePrefs(name: String): SharedPreferences =
    applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE)
