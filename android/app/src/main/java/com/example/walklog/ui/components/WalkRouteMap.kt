package com.example.walklog.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
import com.example.walklog.ui.theme.WalkMapDimensions
import com.example.walklog.R
import com.example.walklog.BuildConfig
import com.example.walklog.data.map.KakaoWalkMap
import com.example.walklog.data.map.WalkMapCamera
import com.example.walklog.data.map.WalkMapPin
import com.example.walklog.data.map.WalkMapProjection
import com.example.walklog.data.map.WalkMapMarkers
import com.example.walklog.data.map.drawEndpoint
import com.example.walklog.data.map.drawHere
import com.example.walklog.data.map.drawPhotoPin
import com.example.walklog.data.map.isWalkMapAvailable
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.splitWalkLine
import com.example.walklog.ui.theme.WalkLogTheme
import kotlin.math.cos

/** DEFAULT: 숫자 배지 핀. PHOTO_PINS: 사진 핀만 따라 걷기 모양(프로토타입 .mp-thumb). FOLLOW: 사진 핀에 시작 · 끝 · 지금 위치 표시까지 따라 걷기 모양. */
internal enum class WalkMapLook { DEFAULT, PHOTO_PINS, FOLLOW }

@Composable
internal fun WalkRouteMap(
    segments: List<List<GeoPoint>>,
    modifier: Modifier = Modifier,
    pins: List<WalkMapPin> = emptyList(),
    position: GeoPoint? = null,
    focusPosition: GeoPoint? = null,
    preview: Boolean = false,
    dark: Boolean = false,
    rounded: Boolean = true,
    mini: Boolean = false,
    showEmpty: Boolean = true,
    accent: Color? = null,
    previewBackground: Color? = null,
    coveredMeters: Double? = null,
    previewMapOffset: Int = WalkMapDimensions.mapArtworkTop,
    topInset: Dp = Dp.Hairline,
    bottomInset: Dp = Dp.Hairline,
    pinSize: Dp = WalkMapDimensions.photoPinSize,
    /** 값이 바뀌면 지금 칸 크기에 맞춰 길을 다시 맞춘다. 칸 크기를 바꾼 뒤에 함께 바꾼다. */
    fitKey: Any? = null,
    /** 칸 양옆으로 width, 위아래로 height(px)만큼 지도를 더 그린다(칸으로 자르지 않는다). 길은 칸에 맞추고, [onProjection] 좌표도 칸 기준이다. */
    bleed: IntSize = IntSize.Zero,
    /** true 인 동안은 길이 바뀌어도 카메라를 옮기지 않는다(지도 위를 덮은 판이 카메라를 쓰는 동안). 미리보기 그림에는 쓰지 않는다. */
    holdCamera: Boolean = false,
    onPinClick: (Int) -> Unit = {},
    onMapClick: ((GeoPoint) -> Unit)? = null,
    /** 지도 화면 좌표 변환. 지도가 화면에서 빠지면 null 로 다시 알린다. */
    onProjection: ((WalkMapProjection?) -> Unit)? = null,
    /** 지도 위를 덮은 화면이 카메라를 옮길 때 쓴다. 지도 SDK 를 못 쓰는 미리보기 그림에서는 null. */
    onCamera: ((WalkMapCamera?) -> Unit)? = null,
    look: WalkMapLook = WalkMapLook.DEFAULT,
    endScale: () -> Float = { 1f },
) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val sizes = WalkLogTheme.sizes
    val shapes = WalkLogTheme.shapes
    val typography = WalkLogTheme.typography
    val density = LocalDensity.current
    val background = previewBackground ?: if (dark) colors.mapBackground else colors.mapLand
    val routeColor = accent ?: if (dark) colors.mapInk else colors.cobalt
    val markerColor = if (dark) colors.mapInkSecondary else colors.ink
    val numberStyle = typography.labelBold.copy(color = colors.onDark)
    val measurer = rememberTextMeasurer()
    var mapFailed by remember { mutableStateOf(false) }
    if (onProjection != null) {
        val latestProjection by rememberUpdatedState(onProjection)
        DisposableEffect(Unit) { onDispose { latestProjection(null) } }
    }
    val follow = look == WalkMapLook.FOLLOW
    val markers = remember(look, density, colors) {
        if (look == WalkMapLook.DEFAULT) null else with(density) {
            WalkMapMarkers(
                photoPinSize = WalkMapDimensions.followPhotoPin.roundToPx(),
                photoPinBorder = WalkMapDimensions.followPhotoPinBorder.toPx(),
                emptyPhoto = colors.hairline.toArgb(),
                surface = colors.surface.toArgb(),
                shadowRadius = WalkMapDimensions.markerShadowRadius.toPx(),
                shadowY = WalkMapDimensions.markerShadowY.toPx(),
                shadowColor = colors.ink.copy(alpha = WalkMapDimensions.markerShadowAlpha).toArgb(),
                endpointSize = WalkMapDimensions.followEndpoint.roundToPx(),
                startRing = WalkMapDimensions.followStartRing.toPx(),
                hereSize = WalkMapDimensions.followHere.roundToPx(),
                hereBorder = WalkMapDimensions.followHereBorder.toPx(),
                hereHaloSize = WalkMapDimensions.followHereHalo.roundToPx(),
                hereColor = colors.ink.toArgb(),
                hereHaloColor = colors.ink.copy(alpha = WalkMapDimensions.followHereHaloAlpha).toArgb(),
                endpoints = follow,
            )
        }
    }

    val frame = when {
        bleed != IntSize.Zero -> Modifier.drawBehind {
            drawRect(background, Offset(-bleed.width.toFloat(), -bleed.height.toFloat()),
                Size(size.width + bleed.width * 2, size.height + bleed.height * 2))
        }
        rounded -> Modifier.clip(shapes.card).background(background)
        else -> Modifier.clipToBounds().background(background)
    }
    Box(modifier.then(frame)) {
        if (!preview && isWalkMapAvailable() && !mapFailed) {
            KakaoWalkMap(
                segments = segments,
                pins = pins,
                position = position,
                focusPosition = focusPosition,
                routeColor = routeColor.toArgb(),
                markerColor = markerColor.toArgb(),
                markerTextColor = colors.onDark.toArgb(),
                lineWidth = with(density) { spacing.s4.toPx() },
                pinSize = with(density) { pinSize.roundToPx() },
                padding = with(density) { spacing.s32.roundToPx() },
                coveredMeters = coveredMeters,
                fitKey = fitKey,
                bleed = bleed,
                holdCamera = holdCamera,
                onPinClick = onPinClick,
                onMapClick = onMapClick,
                onProjection = onProjection,
                onCamera = onCamera,
                onError = { mapFailed = true },
                modifier = Modifier.fillMaxSize(),
                markers = markers,
                endScale = endScale,
                insetTop = if (markers != null) with(density) { topInset.roundToPx() } else 0,
                insetBottom = if (markers != null) with(density) { bottomInset.roundToPx() } else 0,
            )
        } else {
            val mapArtwork = if (BuildConfig.USE_EMULATOR && !dark && previewBackground == null) {
                ImageBitmap.imageResource(R.drawable.walk_map_preview)
            } else null
            val points = remember(segments, position) { segments.flatten().ifEmpty { listOfNotNull(position) } }
            val projection = remember(points) { RoutePreviewProjection(points) }
            val padding = with(density) { if (mini) spacing.s8.toPx() else spacing.s16.toPx() }
            val markerRadius = with(density) { pinSize.toPx() / 2 }
            val top = with(density) { topInset.toPx() }
            val bottom = with(density) { bottomInset.toPx() }
            fun project(point: GeoPoint, area: Size): Offset = projection.project(
                point, Size(area.width, (area.height - top - bottom).coerceAtLeast(1f)), padding,
            ) + Offset(0f, top)
            val lines = remember(segments, coveredMeters) { splitWalkLine(segments, coveredMeters) }
            var canvasSize by remember { mutableStateOf(Size.Zero) }
            if (onProjection != null && canvasSize != Size.Zero) {
                val area = canvasSize
                val screen = remember(projection, area, top, bottom, padding) {
                    object : WalkMapProjection {
                        override fun toScreen(point: GeoPoint): Offset = project(point, area)
                        override fun fromScreen(offset: Offset): GeoPoint? = projection.unproject(offset - Offset(0f, top),
                            Size(area.width, (area.height - top - bottom).coerceAtLeast(1f)), padding)
                    }
                }
                LaunchedEffect(screen) { onProjection(screen) }
            }
            val followImages = remember(markers, routeColor) {
                markers?.takeIf { it.endpoints }?.let {
                    FollowImages(
                        start = drawEndpoint(it, routeColor.toArgb(), filled = false).asImageBitmap(),
                        end = drawEndpoint(it, routeColor.toArgb(), filled = true).asImageBitmap(),
                        here = drawHere(it).asImageBitmap(),
                    )
                }
            }
            val pinImages = remember(markers, pins) { markers?.let { m -> pins.map { drawPhotoPin(m, it.photo).asImageBitmap() } } }
            Canvas(
                Modifier.fillMaxSize().onSizeChanged { canvasSize = Size(it.width.toFloat(), it.height.toFloat()) }.then(if (pins.isEmpty() && onMapClick == null) Modifier else
                    Modifier.pointerInput(pins, projection, top, bottom, onPinClick, onMapClick) {
                    detectTapGestures { tap ->
                        val area = Size(size.width.toFloat(), size.height.toFloat())
                        val pin = pins.minByOrNull { (project(it.position, area) - tap).getDistance() }
                            ?.takeIf { (project(it.position, area) - tap).getDistance() <= markerRadius * 2 }
                        if (pin != null) {
                            onPinClick(pin.id)
                        } else if (onMapClick != null) {
                            projection.unproject(tap - Offset(0f, top),
                                Size(area.width, (area.height - top - bottom).coerceAtLeast(1f)), padding)
                                ?.let(onMapClick)
                        }
                    }
                    }),
            ) {
                mapArtwork?.let { artwork ->
                    val scale = size.width / WalkMapDimensions.previewFrameWidth
                    drawImage(
                        artwork,
                        dstOffset = IntOffset((WalkMapDimensions.previewArtworkLeft * scale).toInt(), (previewMapOffset * scale).toInt()),
                        dstSize = IntSize((artwork.width * scale).toInt().coerceAtLeast(1),
                            (artwork.height * scale).toInt().coerceAtLeast(1)),
                    )
                }
                val lineWidth = if (mini) WalkMapDimensions.miniatureRouteWidth.toPx() else WalkMapDimensions.routeWidth.toPx()
                for ((segment, remaining) in lines.flatten()) {
                    val offsets = segment.map { project(it, size) }
                    val path = Path().apply {
                        moveTo(offsets.first().x, offsets.first().y)
                        offsets.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    val dash = if (remaining) PathEffect.dashPathEffect(floatArrayOf(1f, lineWidth * 2f)) else null
                    drawPath(path, routeColor, style = Stroke(lineWidth, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dash))
                }
                val routeStart = segments.firstOrNull { it.isNotEmpty() }?.first()
                val routeEnd = segments.lastOrNull { it.isNotEmpty() }?.last()
                if (!mini && coveredMeters == null && followImages == null && routeStart != null && routeEnd != null) {
                    val start = project(routeStart, size)
                    drawCircle(background, WalkMapDimensions.startPointRadius.toPx(), start)
                    drawCircle(routeColor, WalkMapDimensions.startPointRadius.toPx(), start, style = Stroke(spacing.s2.toPx()))
                    drawCircle(routeColor, WalkMapDimensions.endPointRadius.toPx(), project(routeEnd, size))
                }
                if (followImages != null) {
                    segments.firstOrNull { it.isNotEmpty() }?.first()?.let { drawCentered(followImages.start, project(it, size)) }
                    segments.lastOrNull { it.isNotEmpty() }?.last()?.let { end ->
                        val at = project(end, size)
                        scale(endScale(), at) { drawCentered(followImages.end, at) }
                    }
                }
                if (pinImages != null) pins.forEachIndexed { index, pin -> drawCentered(pinImages[index], project(pin.position, size)) }
                if (followImages != null) position?.let { drawCentered(followImages.here, project(it, size)) }
                if (pinImages == null) for (pin in pins) {
                    val at = project(pin.position, size)
                    val radius = if (pin.selected) WalkMapDimensions.selectedPinRadius.toPx() else markerRadius
                    drawCircle(if (pin.selected) colors.ink else colors.surface, radius, at, alpha = pin.alpha)
                    drawCircle(markerColor, radius - spacing.s2.toPx(), at, alpha = pin.alpha)
                    pin.photo?.let { photo ->
                        val sourceSize = minOf(photo.width, photo.height)
                        val frame = radius - spacing.s2.toPx()
                        val path = Path().apply { addOval(androidx.compose.ui.geometry.Rect(at, frame)) }
                        clipPath(path) {
                            drawImage(photo.asImageBitmap(), srcOffset = IntOffset((photo.width-sourceSize)/2, (photo.height-sourceSize)/2),
                                srcSize = IntSize(sourceSize, sourceSize), dstOffset = IntOffset((at.x-frame).toInt(), (at.y-frame).toInt()),
                                dstSize = IntSize((frame*2).toInt(), (frame*2).toInt()), alpha = pin.alpha)
                        }
                    }
                    if (pin.count > 1 || pin.photo == null) {
                        val badge = if (pin.photo == null) at else at + Offset(radius * .7f, -radius * .7f)
                        drawCircle(colors.ink, WalkMapDimensions.pinCountRadius.toPx(), badge, alpha = pin.alpha)
                        val count = measurer.measure(pin.count.toString(), style = numberStyle)
                        drawText(count, topLeft = badge - Offset(count.size.width / 2f, count.size.height / 2f), alpha = pin.alpha)
                    }
                }
                if (followImages == null) position?.let {
                    val at = project(it, size)
                    drawCircle(colors.onDark, spacing.s8.toPx(), at)
                    drawCircle(colors.ink, spacing.s6.toPx(), at)
                }
            }
            if (showEmpty && points.isEmpty()) {
                Text(
                    text = stringResource(R.string.walk_route_empty),
                    modifier = Modifier.align(Alignment.Center).padding(spacing.s12),
                    color = if (dark) colors.mapInkSecondary else colors.inkSecondary,
                    style = typography.label,
                )
            }
            if (mapArtwork != null) {
                Text(stringResource(R.string.walk_map_simulated), Modifier.align(Alignment.BottomEnd).padding(spacing.s8),
                    color = colors.inkSecondary, style = typography.caption)
            }
        }
    }
}

private class FollowImages(val start: ImageBitmap, val end: ImageBitmap, val here: ImageBitmap)

private fun DrawScope.drawCentered(image: ImageBitmap, at: Offset) {
    drawImage(image, at - Offset(image.width / 2f, image.height / 2f))
}

private class RoutePreviewProjection(points: List<GeoPoint>) {
    private val origin = points.firstOrNull() ?: GeoPoint(0.0, 0.0)
    private val longitudeScale = cos(Math.toRadians(origin.latitude))
    private val west = points.minOfOrNull { x(it) } ?: 0.0
    private val east = points.maxOfOrNull { x(it) } ?: 0.0
    private val south = points.minOfOrNull(GeoPoint::latitude) ?: 0.0
    private val north = points.maxOfOrNull(GeoPoint::latitude) ?: 0.0

    private fun x(point: GeoPoint): Double =
        ((point.longitude - origin.longitude + 540.0) % 360.0 - 180.0) * longitudeScale

    fun project(point: GeoPoint, area: Size, padding: Float): Offset {
        val width = (area.width - padding * 2).coerceAtLeast(1f)
        val height = (area.height - padding * 2).coerceAtLeast(1f)
        val scale = minOf(width / (east - west).coerceAtLeast(1e-7), height / (north - south).coerceAtLeast(1e-7))
        return Offset(
            area.width / 2 + ((x(point) - (east + west) / 2) * scale).toFloat(),
            area.height / 2 - ((point.latitude - (north + south) / 2) * scale).toFloat(),
        )
    }

    fun unproject(point: Offset, area: Size, padding: Float): GeoPoint? {
        val width = (area.width - padding * 2).coerceAtLeast(1f)
        val height = (area.height - padding * 2).coerceAtLeast(1f)
        val scale = minOf(width / (east - west).coerceAtLeast(1e-7), height / (north - south).coerceAtLeast(1e-7))
        val latitude = (north + south) / 2 - (point.y - area.height / 2) / scale
        val x = (east + west) / 2 + (point.x - area.width / 2) / scale
        val longitude = ((origin.longitude + x / longitudeScale + 540.0) % 360.0 + 360.0) % 360.0 - 180.0
        return if (latitude in -90.0..90.0 && longitude.isFinite()) GeoPoint(latitude, longitude) else null
    }
}
