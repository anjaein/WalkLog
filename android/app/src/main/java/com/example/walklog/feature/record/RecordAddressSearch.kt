package com.example.walklog.feature.record

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walklog.R
import com.example.walklog.data.place.isAddressSearchConfigured
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.WalkRoute
import com.example.walklog.ui.components.WalkLogIcons
import com.example.walklog.ui.components.WalkLogToastHost
import com.example.walklog.ui.components.rememberWalkLogToastState
import com.example.walklog.ui.theme.RecordPickDimensions
import com.example.walklog.ui.theme.WalkLogTheme

/** 주소 찾기 키가 없으면 부르는 쪽이 검색 칸을 숨긴다. */
internal fun isAddressSearchAvailable(): Boolean = isAddressSearchConfigured()

/**
 * ② 위치 정하기 위에 뜨는 주소 찾기 판 (프로토타입 openAddr). 결과는 코스에서 가까운 순이고,
 * 코스에서 너무 먼 줄은 흐리게 두고 누르면 토스트만 띄운다.
 * [onPicked] 에는 찾은 곳([place])과 그곳에서 가장 가까운 코스 위 점([onCourse])을 넘긴다.
 */
@Composable
internal fun RecordAddressSearch(
    route: WalkRoute,
    onCancel: () -> Unit,
    onPicked: (place: GeoPoint, onCourse: GeoPoint) -> Unit,
) {
    val viewModel: RecordAddressSearchViewModel = viewModel(key = ADDRESS_VIEW_MODEL_KEY, factory = RecordAddressSearchViewModel.Factory)
    val state by viewModel.state.collectAsStateWithLifecycle()
    // 이 판이 화면에서 빠지면 함께 사라져서, 다음에 열 때는 빈 칸부터 시작한다
    var opened by rememberSaveable { mutableStateOf(false) }
    // 한글 조합 중인 글자가 끊기지 않게 입력 칸 글은 화면이 들고, ViewModel 에는 바뀔 때마다 알려 준다
    var query by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(route) {
        viewModel.open(route, fresh = !opened)
        opened = true
        viewModel.onQueryChange(query)
    }
    BackHandler(onBack = onCancel)

    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val type = WalkLogTheme.typography
    val toast = rememberWalkLogToastState()
    val tooFar = stringResource(R.string.walk_record_address_too_far)
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { focus.requestFocus() }

    Box(Modifier.fillMaxSize().background(colors.background).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = spacing.gutter, end = spacing.gutter, top = RecordPickDimensions.addressTop, bottom = spacing.gutter),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.s12)) {
                AddressField(
                    query = query,
                    onQueryChange = {
                        query = it
                        viewModel.onQueryChange(it)
                    },
                    onSearch = { keyboard?.hide() },
                    modifier = Modifier.weight(1f).focusRequester(focus),
                )
                Box(
                    Modifier
                        .height(WalkLogTheme.sizes.pillMedium)
                        .clickable(role = Role.Button, onClick = onCancel)
                        .padding(horizontal = RecordPickDimensions.cancelPaddingH),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.action_cancel), style = type.bodyBold, color = colors.ink)
                }
            }
            if (state.searched) {
                Text(
                    stringResource(R.string.walk_record_address_sort),
                    Modifier.padding(top = RecordPickDimensions.captionTop, bottom = spacing.s8),
                    style = type.caption,
                    color = colors.inkSecondary,
                )
                Column(Modifier.fillMaxWidth().clip(WalkLogTheme.shapes.modal).background(colors.surface)) {
                    if (state.rows.isEmpty()) {
                        Text(
                            stringResource(R.string.walk_record_address_empty),
                            Modifier.padding(horizontal = spacing.s16, vertical = spacing.s20),
                            style = type.label,
                            color = colors.inkTertiary,
                        )
                    }
                    state.rows.forEachIndexed { index, row ->
                        if (index > 0) Box(Modifier.fillMaxWidth().height(WalkLogTheme.sizes.hairline).background(colors.hairline))
                        AddressRowItem(row) {
                            val point = row.onCourse
                            if (row.far || point == null) {
                                toast.show(tooFar)
                            } else {
                                keyboard?.hide()
                                onPicked(row.place, point)
                            }
                        }
                    }
                }
            }
        }
        WalkLogToastHost(toast, Modifier.align(Alignment.BottomCenter).padding(bottom = RecordPickDimensions.toastBottom))
    }
}

/** 프로토타입 .rc-addr-in: 먹색 테 알약 안에 돋보기와 입력 칸. 미리 채운 글은 없다. */
@Composable
private fun AddressField(query: String, onQueryChange: (String) -> Unit, onSearch: () -> Unit, modifier: Modifier = Modifier) {
    val colors = WalkLogTheme.colors
    val shapes = WalkLogTheme.shapes
    val label = stringResource(R.string.walk_record_address)
    Row(
        modifier
            .height(WalkLogTheme.sizes.pillMedium)
            .clip(shapes.pill)
            .background(colors.surface)
            .border(RecordPickDimensions.addressFieldBorder, colors.ink, shapes.pill)
            .padding(horizontal = WalkLogTheme.spacing.s16),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RecordPickDimensions.addressIconGap),
    ) {
        Icon(WalkLogIcons.Search, null, Modifier.size(RecordPickDimensions.addressIcon), tint = colors.ink)
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.weight(1f).semantics { contentDescription = label },
            singleLine = true,
            textStyle = WalkLogTheme.typography.body.copy(color = colors.ink),
            cursorBrush = SolidColor(colors.ink),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        )
    }
}

/** 프로토타입 .rc-addr-row: 핀 · 주소 두 줄 · 코스까지 거리. 먼 줄은 흐리다. */
@Composable
private fun AddressRowItem(row: AddressRow, onClick: () -> Unit) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val type = WalkLogTheme.typography
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (pressed) colors.background else colors.surface)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .alpha(if (row.far) RecordPickDimensions.farRowAlpha else 1f)
            .padding(horizontal = spacing.s16, vertical = RecordPickDimensions.rowPaddingV),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.s12),
    ) {
        Icon(WalkLogIcons.Pin, null, Modifier.size(RecordPickDimensions.addressIcon), tint = colors.inkSecondary)
        Column(Modifier.weight(1f)) {
            Text(row.title, style = type.subhead, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (row.subtitle.isNotEmpty()) {
                Text(row.subtitle, style = type.caption, color = colors.inkTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        row.distanceMeters?.let { meters ->
            Text(distanceText(courseDistance(meters)), style = type.label, color = colors.inkSecondary, maxLines = 1)
        }
    }
}

/** "코스까지 20m" 에서 숫자만 먹색 Bricolage 로 (프로토타입 .rc-far b.mp-num). */
@Composable
private fun distanceText(distance: CourseDistance): AnnotatedString {
    val text = stringResource(
        if (distance.kilometers) R.string.walk_record_address_km else R.string.walk_record_address_meters,
        distance.number,
    )
    val numberStyle = WalkLogTheme.typography.numberMeta
    val ink = WalkLogTheme.colors.ink
    return buildAnnotatedString {
        val start = text.indexOf(distance.number)
        if (start < 0) {
            append(text)
        } else {
            append(text.substring(0, start))
            withStyle(SpanStyle(fontFamily = numberStyle.fontFamily, fontWeight = numberStyle.fontWeight, color = ink)) {
                append(distance.number)
            }
            append(text.substring(start + distance.number.length))
        }
    }
}

private const val ADDRESS_VIEW_MODEL_KEY = "record_address_search"
