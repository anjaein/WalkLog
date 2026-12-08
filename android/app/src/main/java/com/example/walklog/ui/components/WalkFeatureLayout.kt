package com.example.walklog.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.LocalActivity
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.ActivityCompat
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

/**
 * 위치 권한 묻기. [precise]면 정확한 위치까지 받아야 [onGranted]다.
 * 못 받으면 [onDenied]에 시스템이 더는 창을 띄우지 않는지(blocked)를 넘긴다. [askedBefore]는 전에 창을 띄운 적이 있는지 읽고,
 * [onAsked]는 창을 띄울 때 그 사실을 남긴다. 둘을 주지 않으면 이번에 '이유 안내'가 바뀐 것만으로 가른다.
 */
@Composable
internal fun rememberLocationPermissionRequest(
    precise: Boolean = true,
    askedBefore: () -> Boolean = { false },
    onAsked: () -> Unit = {},
    onGranted: () -> Unit,
    onDenied: (blocked: Boolean) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val latestGranted = rememberUpdatedState(onGranted)
    val latestDenied = rememberUpdatedState(onDenied)
    val fine = Manifest.permission.ACCESS_FINE_LOCATION
    val coarse = Manifest.permission.ACCESS_COARSE_LOCATION
    val needed = if (precise) fine else coarse
    // 창이 떠 있는 동안 화면이 다시 만들어져도 결과를 이 값과 맞춰 봐야 해서 저장해 둔다
    var rationaleBefore by rememberSaveable { mutableStateOf(false) }
    var requestedBefore by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
        if (permissions[fine] == true || (!precise && permissions[coarse] == true)) {
            latestGranted.value()
        } else {
            // 거절한 뒤에도 이유 안내가 필요 없다고 나오면 시스템이 창을 띄우지 않은 것이다.
            // 처음 묻는 창을 그냥 닫아도 그렇게 나오므로, 전에 이유 안내가 필요했거나 창을 띄운 적이 있을 때만 막힌 것으로 본다
            val rationaleAfter = activity == null || ActivityCompat.shouldShowRequestPermissionRationale(activity, needed)
            latestDenied.value(!rationaleAfter && (rationaleBefore || requestedBefore))
        }
    }
    return {
        val hasFine = ContextCompat.checkSelfPermission(context, fine) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, coarse) == PackageManager.PERMISSION_GRANTED
        if (hasFine || (!precise && hasCoarse)) {
            onGranted()
        } else {
            rationaleBefore = activity != null && ActivityCompat.shouldShowRequestPermissionRationale(activity, needed)
            requestedBefore = askedBefore()
            onAsked()
            // 정확한 위치와 대략적인 위치를 같이 물어야 12부터 대략적 → 정확으로 바꾸는 창이 뜬다
            launcher.launch(arrayOf(fine, coarse))
        }
    }
}
