package com.example.walklog.feature.record

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walklog.R
import com.example.walklog.data.photo.GalleryAccess
import com.example.walklog.data.photo.GalleryPhoto
import com.example.walklog.data.photo.photoKey
import com.example.walklog.data.photo.galleryPermissions
import com.example.walklog.ui.components.PillButton
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.components.WalkLogPhoto
import com.example.walklog.ui.theme.RecordPickDimensions
import com.example.walklog.ui.theme.WalkLogTheme
import com.example.walklog.ui.theme.WalkRecordDimensions
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * ② 위치 정하기에서 '사진 넣기'로 여는 사진 고르기 판 (프로토타입 openPick).
 * 위에 [aroundMillis] 앞뒤 10분에 찍은 사진, 아래에 그날 나머지 사진을 보여 주고, 누른 차례대로 번호를 붙여 고른다.
 * 이미 넣은 [excluded]는 빼고 보여 주고, 남은 칸 [remaining]장까지만 고를 수 있다.
 *
 * 사진첩 권한을 받지 못하면 시스템 사진 선택 창을 대신 띄우고, 그 결과를 [onPicked]로 돌려준다(아무것도 안 고르면 [onBack]).
 * ②에서 고른 주소는 초안에서만 쓰고 앱이 켜져 있는 동안 등록까지 마치므로 계속 읽기 권한은 받지 않는다.
 * 기록 중 지도에서 고른 주소는 기록 저장소가 붙일 때 받을 수 있는 만큼 받아 둔다.
 */
@Composable
internal fun RecordPhotoPicker(
    aroundMillis: Long,
    dayStartMillis: Long,
    isYesterday: Boolean,
    excluded: Set<Uri>,
    remaining: Int,
    onBack: () -> Unit,
    onPicked: (List<Uri>) -> Unit,
) {
    val viewModel: RecordPhotoPickerViewModel = viewModel(key = PICKER_VIEW_MODEL_KEY, factory = RecordPhotoPickerViewModel.Factory)
    val state by viewModel.state.collectAsStateWithLifecycle()
    // 이 판이 화면에서 빠지면 함께 사라져서, 다음에 열 때는 다시 처음부터 시작한다
    var opened by rememberSaveable { mutableStateOf(false) }
    var systemPicker by rememberSaveable { mutableStateOf(false) }

    // 시스템 선택 창은 2장 아래로 줄일 수 없어서, 남은 칸이 1장이면 받은 뒤에 자른다
    val pickContract = remember(remaining) { ActivityResultContracts.PickMultipleVisualMedia(remaining.coerceAtLeast(2)) }
    val pickLauncher = rememberLauncherForActivityResult(pickContract) { uris ->
        val excludedKeys = excluded.mapTo(HashSet()) { it.photoKey() }
        val picked = uris.distinctBy { it.photoKey() }.filterNot { it.photoKey() in excludedKeys }.take(remaining)
        if (picked.isEmpty()) onBack() else onPicked(picked)
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (viewModel.access() != GalleryAccess.NONE) {
            viewModel.reload()
        } else {
            systemPicker = true
            pickLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
    }
    LaunchedEffect(Unit) {
        val fresh = !opened
        opened = true
        viewModel.open(aroundMillis, dayStartMillis, excluded, fresh)
        // 14부터 '일부 사진만 허용'이면 열 때마다 다시 물어야 시스템이 사진을 더 고르는 창을 띄운다
        // 사진 권한만 받아 둔 경우에도 사진 위치 권한을 묻는다. 창 없이 받거나 거부돼도 아래 결과 처리는 같다
        if (fresh && (viewModel.access() != GalleryAccess.FULL || !viewModel.canReadPhotoLocation())) {
            permissionLauncher.launch(galleryPermissions())
        }
    }
    BackHandler(onBack = onBack)

    val colors = WalkLogTheme.colors
    if (systemPicker) {
        Box(Modifier.fillMaxSize().background(colors.background))
        return
    }
    PhotoPickerContent(
        state = state,
        aroundMillis = aroundMillis,
        dayStartMillis = dayStartMillis,
        isYesterday = isYesterday,
        onBack = onBack,
        onToggle = { viewModel.toggle(it, remaining) },
        onDone = { if (state.selected.isNotEmpty()) onPicked(state.selected) },
    )
}

@Composable
private fun PhotoPickerContent(
    state: RecordPhotoPickerUiState,
    aroundMillis: Long,
    dayStartMillis: Long,
    isYesterday: Boolean,
    onBack: () -> Unit,
    onToggle: (Uri) -> Unit,
    onDone: () -> Unit,
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val type = WalkLogTheme.typography
    val order = remember(state.selected) { state.selected.withIndex().associate { (index, uri) -> uri to index + 1 } }
    val clock = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val format: (Long) -> String = { clock.format(Date(it)) }
    val (month, day) = remember(dayStartMillis) {
        Calendar.getInstance().apply { timeInMillis = dayStartMillis }.let { it.get(Calendar.MONTH) + 1 to it.get(Calendar.DAY_OF_MONTH) }
    }
    val dayLabel = stringResource(if (isYesterday) R.string.walk_record_pick_day_yesterday else R.string.walk_record_pick_day_today, month, day)

    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding().navigationBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().height(WalkRecordDimensions.headerHeight).padding(end = spacing.gutter),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onBack, Modifier.padding(start = spacing.s8)) {
                Icon(WalkLogIcons.Back, stringResource(R.string.action_back), tint = colors.ink)
            }
            Text(stringResource(R.string.walk_record_pick_photos), Modifier.weight(1f), style = type.title, color = colors.ink)
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(RecordPickDimensions.gridColumns),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = spacing.gutter),
            horizontalArrangement = Arrangement.spacedBy(RecordPickDimensions.gridGap),
            verticalArrangement = Arrangement.spacedBy(RecordPickDimensions.gridGap),
        ) {
            if (state.near.isNotEmpty()) {
                sectionHeader("near") {
                    Text(stringResource(R.string.walk_record_pick_near), style = type.labelBold, color = colors.ink)
                    Text(
                        stringResource(
                            R.string.walk_record_pick_near_range,
                            format(aroundMillis - NEAR_PHOTO_WINDOW_MILLIS),
                            format(aroundMillis + NEAR_PHOTO_WINDOW_MILLIS),
                        ),
                        style = type.dotStamp,
                        color = colors.inkTertiary,
                    )
                }
                photoTiles(state.near, order, format, onToggle, stamped = true)
            }
            sectionHeader("day") {
                Text(dayLabel, style = type.labelBold, color = colors.ink)
            }
            photoTiles(state.day, order, format, onToggle, stamped = false)
        }
        Box(
            Modifier.fillMaxWidth().background(colors.background)
                .padding(start = spacing.gutter, end = spacing.gutter, top = RecordPickDimensions.footTop, bottom = RecordPickDimensions.footBottom),
        ) {
            PillButton(
                text = if (state.selected.isEmpty()) {
                    stringResource(R.string.walk_record_pick_none)
                } else {
                    stringResource(R.string.walk_record_pick_add, state.selected.size)
                },
                onClick = onDone,
                modifier = Modifier.fillMaxWidth(),
                enabled = state.selected.isNotEmpty(),
            )
        }
    }
}

private fun LazyGridScope.sectionHeader(key: String, content: @Composable () -> Unit) {
    item(key = "header-$key", span = { GridItemSpan(maxLineSpan) }) {
        val spacing = WalkLogTheme.spacing
        // 칸 사이 간격(4)이 아래에 더해져서 프로토타입 아래 여백 8 이 된다
        Row(
            Modifier.fillMaxWidth().padding(top = spacing.s12, bottom = spacing.s4),
            horizontalArrangement = Arrangement.spacedBy(spacing.s8),
            verticalAlignment = Alignment.Bottom,
        ) { content() }
    }
}

private fun LazyGridScope.photoTiles(
    photos: List<GalleryPhoto>,
    order: Map<Uri, Int>,
    format: (Long) -> String,
    onToggle: (Uri) -> Unit,
    stamped: Boolean,
) {
    items(photos, key = { it.uri.toString() }) { photo ->
        PickTile(photo.uri, format(photo.takenAt), stamped, order[photo.uri]) { onToggle(photo.uri) }
    }
}

/**
 * 프로토타입 .rc-tile: 고르면 먹색 안쪽 테 안으로 사진이 살짝 줄고, 오른쪽 위 동그라미에 고른 차례가 뜬다.
 * 찍은 시각 꼬리표는 '이 시각 즈음' 칸에만 붙인다([stamped]).
 */
@Composable
private fun PickTile(uri: Uri, time: String, stamped: Boolean, order: Int?, onToggle: () -> Unit) {
    val colors = WalkLogTheme.colors
    val shapes = WalkLogTheme.shapes
    val motion = WalkLogTheme.motion
    val spacing = WalkLogTheme.spacing
    val selected = order != null
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        if (pressed) motion.pressScale else 1f,
        tween(motion.durationFast, easing = motion.easeOut),
        label = "pickTilePress",
    )
    val photoScale by animateFloatAsState(
        if (selected) RecordPickDimensions.selectedPhotoScale else 1f,
        tween(motion.duration, easing = motion.easeOut),
        label = "pickTilePhoto",
    )
    val description = stringResource(R.string.walk_record_photo_time, time)
    Box(
        Modifier
            .aspectRatio(1f)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shapes.photo)
            .toggleable(selected, interaction, indication = null, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { contentDescription = description },
    ) {
        WalkLogPhoto(
            uri.toString(),
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = photoScale
                    scaleY = photoScale
                }
                .clip(if (selected) RecordPickDimensions.selectedPhotoShape else shapes.photo),
        )
        if (selected) Box(Modifier.fillMaxSize().border(RecordPickDimensions.selectedBorder, colors.ink, shapes.photo))
        if (stamped) Text(
            time,
            Modifier
                .align(Alignment.BottomStart)
                .padding(spacing.s8)
                .clip(shapes.tag)
                .background(colors.photoMoreOverlay)
                .padding(horizontal = RecordPickDimensions.stampPaddingH, vertical = RecordPickDimensions.stampPaddingV),
            style = WalkLogTheme.typography.dotTag,
            color = colors.onDark,
        )
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(spacing.s8)
                .size(RecordPickDimensions.check)
                .clip(shapes.pill)
                .then(if (selected) Modifier.background(colors.ink) else Modifier)
                .border(RecordPickDimensions.checkRing, colors.surface, shapes.pill),
            contentAlignment = Alignment.Center,
        ) {
            if (order != null) Text(order.toString(), style = WalkLogTheme.typography.numberMeta, color = colors.background)
        }
    }
}

private const val PICKER_VIEW_MODEL_KEY = "record_photo_picker"
