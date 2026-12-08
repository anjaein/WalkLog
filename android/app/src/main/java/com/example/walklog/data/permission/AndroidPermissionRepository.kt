package com.example.walklog.data.permission

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.edit

class AndroidPermissionRepository(context: Context) : PermissionRepository {
    private val appContext = context.applicationContext
    private val prefs by lazy { appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

    override fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(appContext, permission) == PackageManager.PERMISSION_GRANTED

    override fun locationAccess(): LocationAccess = locationAccessOf(
        fineGranted = isGranted(Manifest.permission.ACCESS_FINE_LOCATION),
        coarseGranted = isGranted(Manifest.permission.ACCESS_COARSE_LOCATION),
    )

    override fun hasBackgroundLocation(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || isGranted(Manifest.permission.ACCESS_BACKGROUND_LOCATION)

    override fun wasLocationRequested(): Boolean = prefs.getBoolean(KEY_LOCATION_REQUESTED, false)

    override fun markLocationRequested() {
        prefs.edit { putBoolean(KEY_LOCATION_REQUESTED, true) }
    }

    private companion object {
        const val PREFS_NAME = "permissions"
        const val KEY_LOCATION_REQUESTED = "location_requested"
    }
}
