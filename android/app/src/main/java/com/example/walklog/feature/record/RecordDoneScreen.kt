package com.example.walklog.feature.record

import android.animation.ValueAnimator
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.walklog.R
import com.example.walklog.domain.RoutePoint
import com.example.walklog.domain.placePhotos
import com.example.walklog.ui.components.PillButton
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.components.WalkRouteMap
import com.example.walklog.ui.theme.WalkLogTheme
import kotlinx.coroutines.launch

@Composable
internal fun RecordDoneScreen(viewModel: RecordViewModel?, onClose: () -> Unit, onViewLog: (() -> Unit)?) {
    BackHandler(onBack = onClose)
    val current = viewModel?.state?.collectAsStateWithLifecycle()?.value
    val route = current?.route?.cutToFraction(current.range)
    val photos = current?.photos.orEmpty()
    val placement = route?.let { placePhotos(it, photos.map(RecordPhotoDraft::domainPhoto)) }
    val pins = placement?.let { rememberRecordPins(it, photos, -1) }.orEmpty()
    val phase = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val reduced = remember { Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled() }
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val type = WalkLogTheme.typography
    var skipped by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (reduced) phase.snapTo(2f) else phase.animateTo(2f, tween(2_000, easing = LinearEasing))
    }
    LaunchedEffect(phase.value >= 1.22f) {
        if (!reduced && !skipped && phase.value >= 1.22f) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding().navigationBarsPadding()
        .clickable(enabled = phase.value < 2f) { skipped = true; scope.launch { phase.snapTo(2f) } }
        .padding(horizontal = spacing.gutter).padding(top = spacing.s12, bottom = spacing.s24), horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClose, Modifier.align(Alignment.End)) {
            Icon(WalkLogIcons.Close, stringResource(R.string.action_close), tint = colors.ink)
        }
        WalkRouteMap(route?.segments.orEmpty().map { it.map(RoutePoint::position) },
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = spacing.s24),
            pins = pins, accent = colors.tomato, preview = true, showEmpty = false, previewBackground = colors.background,
            revealFraction = ((phase.value - .12f) / 1.1f).coerceIn(0f, 1f), completionPhase = phase.value)
        AnimatedVisibility(phase.value >= 1.52f) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacing.s8)) {
                Text(stringResource(R.string.walk_record_saved), style = type.title, color = colors.ink, textAlign = TextAlign.Center)
                current?.title?.let { Text(it, style = type.subhead, color = colors.inkSecondary) }
                if (route != null) Text(stringResource(R.string.walk_record_write_summary, routeSummary(route), photos.size), style = type.caption, color = colors.inkSecondary)
            }
        }
        Spacer(Modifier.weight(.35f))
        AnimatedVisibility(phase.value >= 1.67f) {
            PillButton(stringResource(if (onViewLog == null) R.string.action_close else R.string.link_view_log), onViewLog ?: onClose, Modifier.fillMaxWidth())
        }
    }
}
