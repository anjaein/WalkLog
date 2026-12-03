package com.example.walklog.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.example.walklog.R
import com.example.walklog.ui.theme.WalkLogTheme

@Composable
internal fun WalkFeatureLayout(
    title: String,
    onBack: (() -> Unit)? = null,
    hasNavBar: Boolean = false,
    dark: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val sizes = WalkLogTheme.sizes
    val bottom = if (hasNavBar) sizes.navBarItemHeight + sizes.navBarPadding * 2 + sizes.navBarBottom else spacing.s16
    Column(
        modifier = Modifier.fillMaxSize()
            .background(if (dark) colors.mapBackground else colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = spacing.gutter, end = spacing.gutter, top = spacing.s12, bottom = bottom + spacing.s16),
        verticalArrangement = Arrangement.spacedBy(spacing.s16),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.s12), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                CircleIconButton(
                    icon = WalkLogIcons.Back,
                    contentDescription = stringResource(R.string.action_back),
                    onClick = onBack,
                    style = CircleIconButtonStyle.LINE,
                )
            }
            Text(title, color = if (dark) colors.mapInk else colors.ink, style = WalkLogTheme.typography.title)
        }
        content()
    }
}

@Composable
internal fun rememberLocationPermissionRequest(
    precise: Boolean = true,
    onGranted: () -> Unit,
    onDenied: () -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val latestGranted = rememberUpdatedState(onGranted)
    val latestDenied = rememberUpdatedState(onDenied)
    val fine = Manifest.permission.ACCESS_FINE_LOCATION
    val coarse = Manifest.permission.ACCESS_COARSE_LOCATION
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
        if (permissions[fine] == true || (!precise && permissions[coarse] == true)) {
            latestGranted.value()
        } else {
            latestDenied.value()
        }
    }
    return {
        val hasFine = ContextCompat.checkSelfPermission(context, fine) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, coarse) == PackageManager.PERMISSION_GRANTED
        if (hasFine || (!precise && hasCoarse)) onGranted()
        else launcher.launch(arrayOf(fine, coarse))
    }
}
