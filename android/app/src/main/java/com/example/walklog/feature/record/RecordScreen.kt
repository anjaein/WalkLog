package com.example.walklog.feature.record

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.example.walklog.ui.theme.WalkRecordDimensions
import com.example.walklog.R
import com.example.walklog.data.map.WalkMapPin
import com.example.walklog.data.model.Visibility
import com.example.walklog.domain.PhotoPlacement
import com.example.walklog.domain.WalkRoute
import com.example.walklog.ui.components.*
import com.example.walklog.ui.theme.WalkLogTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun RecordHeader(step: Int, editing: Boolean, onBack: () -> Unit) {
    val spacing = WalkLogTheme.spacing
    Row(Modifier.fillMaxWidth().height(WalkRecordDimensions.headerHeight).padding(end = spacing.gutter), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onBack, Modifier.padding(start = spacing.s8)) {
            Icon(WalkLogIcons.Back, stringResource(R.string.action_back), tint = WalkLogTheme.colors.ink)
        }
        Text(stringResource(if (editing) R.string.screen_record_edit else R.string.screen_record_time),
            Modifier.weight(1f), style = WalkLogTheme.typography.title, color = WalkLogTheme.colors.ink)
        if (!editing) RecordStep(step)
    }
}

@Composable
internal fun RecordStep(step: Int) {
    val colors = WalkLogTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(WalkRecordDimensions.stageMarkSpacing)) {
        Text(stringResource(R.string.walk_record_step, step), style = WalkLogTheme.typography.numberMeta, color = colors.ink)
        for (index in 1..3) {
            Box(Modifier.size(WalkRecordDimensions.stageMarkWidth, WalkLogTheme.sizes.sheetHandleHeight).clip(WalkLogTheme.shapes.pill)
                .background(if (index <= step) colors.ink else colors.hairline))
        }
    }
}

@Composable
internal fun RecordTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = WalkLogTheme.colors
    Box(Modifier.fillMaxHeight().selectable(selected, role = Role.Tab, onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, style = WalkLogTheme.typography.labelBold, color = if (selected) colors.ink else colors.inkTertiary)
        if (selected) Box(Modifier.align(Alignment.BottomCenter).width(WalkRecordDimensions.tabUnderlineWidth).height(WalkLogTheme.spacing.s2).background(colors.ink))
    }
}

@Composable
internal fun PhotoStrip(
    state: RecordUiState, selected: String?, select: (String) -> Unit,
    remove: (String) -> Unit, add: () -> Unit, unplacedIds: Set<String>,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val shapes = WalkLogTheme.shapes
    LazyRow(
        contentPadding = PaddingValues(start = spacing.gutter, end = spacing.gutter, top = spacing.s16, bottom = spacing.s12),
        horizontalArrangement = Arrangement.spacedBy(spacing.s8),
    ) {
        item {
            Column(
                Modifier.size(WalkRecordDimensions.photoTileWidth, WalkRecordDimensions.photoTileHeight).clip(shapes.chip).background(colors.hairline)
                    .border(WalkLogTheme.sizes.hairline, colors.inkTertiary, shapes.chip)
                    .clickable(enabled = state.canEditDraft && !state.importingPhotos && state.photos.size < MAX_WALK_PHOTOS, onClick = add),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (state.importingPhotos) CircularProgressIndicator(Modifier.size(WalkLogTheme.sizes.icon))
                else Icon(WalkLogIcons.Plus, null, Modifier.size(WalkRecordDimensions.addPhotoIconSize), tint = colors.ink)
                Text(stringResource(R.string.walk_record_add), style = WalkLogTheme.typography.labelBold, color = colors.ink)
            }
        }
        items(state.photos, key = { it.id }) { photo ->
            Box(
                Modifier.size(WalkRecordDimensions.photoTileWidth, WalkRecordDimensions.photoTileHeight).clip(shapes.chip).clickable { select(photo.id) }
                    .then(if (selected == photo.id) Modifier.border(WalkRecordDimensions.selectedPhotoBorder, colors.ink, shapes.chip) else Modifier),
            ) {
                WalkPhotoThumbnail(photo.uri, photo.title.ifBlank { stringResource(R.string.walk_photo) }, Modifier.fillMaxSize(), shapes.chip)
                if (photo.id in unplacedIds) {
                    Text(stringResource(R.string.walk_record_no_pin),
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(colors.ink).padding(spacing.s4),
                        color = colors.onDark, style = WalkLogTheme.typography.caption, textAlign = TextAlign.Center)
                }
                if (state.canEditDraft) {
                    IconButton({ remove(photo.id) }, Modifier.align(Alignment.TopEnd).size(WalkLogTheme.sizes.pillSmall)) {
                        Box(Modifier.size(WalkLogTheme.sizes.iconSmall).clip(shapes.pill).background(colors.ink), contentAlignment = Alignment.Center) {
                            Icon(WalkLogIcons.Close, stringResource(R.string.walk_record_remove_photo), Modifier.size(WalkRecordDimensions.removePhotoIconSize), tint = colors.onDark)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun UnplacedPhotoNotice(placement: PhotoPlacement, modifier: Modifier = Modifier) {
    if (placement.unplacedPhotos.isEmpty()) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s4)) {
        Text(stringResource(R.string.walk_record_unplaced_photos, placement.unplacedPhotos.size),
            style = WalkLogTheme.typography.labelBold, color = WalkLogTheme.colors.ink)
        Text(stringResource(R.string.walk_record_unplaced_reason),
            style = WalkLogTheme.typography.caption, color = WalkLogTheme.colors.inkSecondary)
    }
}

@Composable
internal fun VisibilityPicker(value: Visibility, enabled: Boolean, onChange: (Visibility) -> Unit) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val type = WalkLogTheme.typography
    val shape = WalkLogTheme.shapes.pill
    Column(verticalArrangement = Arrangement.spacedBy(spacing.s8)) {
        Text(stringResource(R.string.walk_record_visibility), style = type.labelBold, color = colors.inkSecondary)
        Row(Modifier.fillMaxWidth().height(WalkRecordDimensions.visibilityHeight).clip(shape).background(colors.hairline).padding(WalkLogTheme.spacing.s4),
            horizontalArrangement = Arrangement.spacedBy(WalkLogTheme.spacing.s4)) {
            Visibility.entries.forEach { option ->
                val selected = option == value
                val public = option == Visibility.PUBLIC
                val tint = if (selected) colors.onDark else colors.inkSecondary
                Row(
                    Modifier.weight(1f).fillMaxHeight().clip(shape)
                        .then(if (selected) Modifier.background(colors.ink) else Modifier)
                        .selectable(selected, enabled, role = Role.RadioButton) { onChange(option) },
                    horizontalArrangement = Arrangement.spacedBy(spacing.s6, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(if (public) R.drawable.walk_record_globe else R.drawable.walk_record_lock), null,
                        Modifier.size(WalkRecordDimensions.visibilityIconSize), tint = tint)
                    Text(stringResource(if (public) R.string.walk_record_public else R.string.walk_record_private), style = type.labelBold, color = tint)
                }
            }
        }
    }
}

@Composable
internal fun rememberRecordPins(placement: PhotoPlacement, photos: List<RecordPhotoDraft>, selected: Int, selectedPhotoId: String? = null): List<WalkMapPin> =
    placement.pins.mapIndexed { index, pin ->
        val representative = pin.photos.firstOrNull { it.id == selectedPhotoId } ?: pin.photos.firstOrNull()
        val photo = photos.find { it.id == representative?.id }
        key(index, photo?.uri) {
            WalkMapPin(index, pin.position, pin.photoCount, rememberWalkPhotoBitmap(photo?.uri), index == selected)
        }
    }

@Composable
internal fun RecordField(label: Int, value: String, enabled: Boolean, onChange: (String) -> Unit,
    singleLine: Boolean = false, height: Dp = WalkRecordDimensions.titleFieldHeight) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val type = WalkLogTheme.typography
    Column(verticalArrangement = Arrangement.spacedBy(spacing.s8)) {
        Text(stringResource(label), style = type.labelBold, color = colors.inkSecondary)
        BasicTextField(value, onChange, enabled = enabled, singleLine = singleLine,
            modifier = Modifier.fillMaxWidth().heightIn(min = height)
                .clip(WalkLogTheme.shapes.card).background(colors.surface).padding(spacing.s16),
            cursorBrush = SolidColor(colors.ink), textStyle = type.body.copy(color = colors.ink))
    }
}

@Composable
internal fun routeSummary(route: WalkRoute): String =
    stringResource(R.string.walk_record_summary, route.distanceMeters / 1000, route.recordedMillis / 60_000, route.recordedMillis / 1000 % 60)

internal fun formatTime(epochMillis: Long): String = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(epochMillis))
