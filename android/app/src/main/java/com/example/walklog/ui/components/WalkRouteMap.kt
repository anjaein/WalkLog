package com.example.walklog.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
import com.example.walklog.ui.theme.WalkMapDimensions
import com.example.walklog.R
import com.example.walklog.BuildConfig
import com.example.walklog.data.map.KakaoWalkMap
import com.example.walklog.data.map.WalkMapPin
import com.example.walklog.data.map.isWalkMapAvailable
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.splitWalkLine
import com.example.walklog.ui.theme.WalkLogTheme
import kotlin.math.cos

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
    onPinClick: (Int) -> Unit = {},
    onMapClick: ((GeoPoint) -> Unit)? = null,
    onPinDrag: ((Int, GeoPoint) -> Unit)? = null,
    revealFraction: Float = 1f,
    completionPhase: Float = 0f,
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

    Box(modifier.then(if (rounded) Modifier.clip(shapes.card) else Modifier.clipToBounds()).background(background)) {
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
                pinSize = with(density) { WalkMapDimensions.photoPinSize.roundToPx() },
                padding = with(density) { spacing.s32.roundToPx() },
                coveredMeters = coveredMeters,
                onPinClick = onPinClick,
                onMapClick = onMapClick,
                onPinDrag = onPinDrag,
                onError = { mapFailed = true },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val mapArtwork = if (BuildConfig.USE_EMULATOR && !dark && previewBackground == null) {
                ImageBitmap.imageResource(R.drawable.walk_map_preview)
            } else null
            val points = remember(segments, position) { segments.flatten().ifEmpty { listOfNotNull(position) } }
            val projection = remember(points) { RoutePreviewProjection(points) }
            val padding = with(density) { if (mini) spacing.s8.toPx() else spacing.s16.toPx() }
            val markerRadius = with(density) { WalkMapDimensions.photoPinSize.toPx() / 2 }
            val top = with(density) { topInset.toPx() }
            val bottom = with(density) { bottomInset.toPx() }
            var zoom by remember(segments.firstOrNull()?.firstOrNull()) { mutableStateOf(1f) }
            var pan by remember(segments.firstOrNull()?.firstOrNull()) { mutableStateOf(Offset.Zero) }
            var viewportSize by remember { mutableStateOf(Size.Zero) }
            val zoomDescription = stringResource(R.string.walk_map_zoom_level, (zoom * 100).toInt())
            val zoomIn = stringResource(R.string.walk_map_zoom_in)
            val zoomOut = stringResource(R.string.walk_map_zoom_out)
            val pinActions = pins.map { pin ->
                CustomAccessibilityAction(stringResource(R.string.walk_map_open_pin, pin.id + 1, pin.count)) {
                    onPinClick(pin.id); true
                }
            }
            fun project(point: GeoPoint, area: Size): Offset = projection.project(
                point, Size(area.width, (area.height - top - bottom).coerceAtLeast(1f)), padding,
            ).let { (it + Offset(0f, top)) * zoom + pan }
            fun unproject(point: Offset, area: Size): GeoPoint? = projection.unproject(
                (point - pan) / zoom - Offset(0f, top),
                Size(area.width, (area.height - top - bottom).coerceAtLeast(1f)), padding,
            )
            fun changeZoom(target: Float, anchor: Offset = Offset(viewportSize.width / 2, viewportSize.height / 2), movement: Offset = Offset.Zero) {
                val next = target.coerceIn(1f, WalkMapDimensions.maximumMapZoom)
                val moved = anchor - (anchor - pan) * (next / zoom) + movement
                pan = Offset(moved.x.coerceIn(viewportSize.width * (1 - next), 0f),
                    moved.y.coerceIn(viewportSize.height * (1 - next), 0f))
                zoom = next
            }
            val lines = remember(segments, coveredMeters) { splitWalkLine(segments, coveredMeters) }
            val geometry = remember(segments) { com.example.walklog.domain.RouteGeometry(segments) }
            val shownLines = if (revealFraction >= 1f) lines else splitWalkLine(segments, geometry.distanceMeters * revealFraction)
                .filterNot { it.second }
            var draggedPin by remember { mutableStateOf<Int?>(null) }
            var dragPoint by remember { mutableStateOf<Offset?>(null) }
            val latestDrag by rememberUpdatedState(onPinDrag)
            Canvas(
                Modifier.fillMaxSize().onSizeChanged { viewportSize = Size(it.width.toFloat(), it.height.toFloat()) }
                .then(if (preview) Modifier else Modifier.semantics {
                    stateDescription = zoomDescription
                    customActions = listOf(
                        CustomAccessibilityAction(zoomIn) { changeZoom(zoom * 1.5f); true },
                        CustomAccessibilityAction(zoomOut) { changeZoom(zoom / 1.5f); true },
                    ) + pinActions
                }.pointerInput(segments.firstOrNull()?.firstOrNull()) {
                    detectTransformGestures { centroid, movement, scale, _ ->
                        changeZoom(zoom * scale, centroid, movement)
                    }
                }).then(if (onPinDrag == null) Modifier else Modifier.pointerInput(projection, top, bottom) {
                    detectDragGesturesAfterLongPress(onDragStart = { at ->
                        val area = Size(size.width.toFloat(), size.height.toFloat())
                        draggedPin = pins.minByOrNull { (project(it.position, area) - at).getDistance() }
                            ?.takeIf { (project(it.position, area) - at).getDistance() <= markerRadius * 2 }?.id
                        dragPoint = at
                    }, onDragCancel = { draggedPin = null; dragPoint = null }, onDragEnd = {
                        val id = draggedPin
                        val at = dragPoint
                        if (id != null && at != null) unproject(at,
                            Size(size.width.toFloat(), size.height.toFloat()))?.let { latestDrag?.invoke(id, it) }
                        draggedPin = null; dragPoint = null
                    }) { change, amount -> if (draggedPin != null) { change.consume(); dragPoint = (dragPoint ?: change.position) + amount } }
                }).then(if (pins.isEmpty() && onMapClick == null) Modifier else
                    Modifier.pointerInput(pins, projection, top, bottom, onPinClick, onMapClick) {
                    detectTapGestures { tap ->
                        val area = Size(size.width.toFloat(), size.height.toFloat())
                        val pin = pins.minByOrNull { (project(it.position, area) - tap).getDistance() }
                            ?.takeIf { (project(it.position, area) - tap).getDistance() <= markerRadius * 2 }
                        if (pin != null) {
                            onPinClick(pin.id)
                        } else if (onMapClick != null) {
                            unproject(tap, area)?.let(onMapClick)
                        }
                    }
                    }),
            ) {
                mapArtwork?.let { artwork ->
                    withTransform({ translate(pan.x, pan.y); scale(zoom, zoom, pivot = Offset.Zero) }) {
                        val scale = size.width / WalkMapDimensions.previewFrameWidth
                        drawImage(
                            artwork,
                            dstOffset = IntOffset((WalkMapDimensions.previewArtworkLeft * scale).toInt(), (previewMapOffset * scale).toInt()),
                            dstSize = IntSize((artwork.width * scale).toInt().coerceAtLeast(1),
                                (artwork.height * scale).toInt().coerceAtLeast(1)),
                        )
                    }
                }
                val lineWidth = if (mini) WalkMapDimensions.miniatureRouteWidth.toPx() else WalkMapDimensions.routeWidth.toPx()
                for ((segment, remaining) in shownLines) {
                    val offsets = segment.map { project(it, size) }
                    val start = offsets.firstOrNull() ?: continue
                    if (offsets.size > 1) {
                        val path = Path().apply {
                            moveTo(start.x, start.y)
                            offsets.drop(1).forEach { lineTo(it.x, it.y) }
                        }
                        val dash = if (remaining) PathEffect.dashPathEffect(floatArrayOf(1f, lineWidth * 2f)) else null
                        drawPath(path, routeColor, style = Stroke(lineWidth, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dash))
                    }
                    if (!mini && coveredMeters == null) {
                        drawCircle(background, WalkMapDimensions.startPointRadius.toPx(), start)
                        drawCircle(routeColor, WalkMapDimensions.startPointRadius.toPx(), start, style = Stroke(spacing.s2.toPx()))
                        drawCircle(routeColor, WalkMapDimensions.endPointRadius.toPx(), offsets.last())
                    }
                }
                for (pin in pins) {
                    val fraction = geometry.project(pin.position)?.distanceAlongRouteMeters?.div(geometry.distanceMeters.coerceAtLeast(1.0)) ?: 0.0
                    if (fraction > revealFraction) continue
                    val at = if (pin.id == draggedPin) dragPoint ?: project(pin.position, size) else project(pin.position, size)
                    val passed = completionPhase - (.12f + 1.1f * fraction.toFloat())
                    val pulse = if (completionPhase > 0 && passed in 0f.. .2f) 1f + .15f * kotlin.math.sin(passed / .2f * Math.PI).toFloat() else 1f
                    val radius = (if (pin.selected) WalkMapDimensions.selectedPinRadius.toPx() else markerRadius) * pulse
                    if (completionPhase > 0 && passed in 0f.. .5f) drawCircle(colors.tomato.copy(alpha = 1f - passed / .5f), radius * (1f + 1.3f * passed / .5f), at, style = Stroke(spacing.s2.toPx()))
                    drawCircle(if (pin.selected) colors.ink else colors.surface, radius, at)
                    drawCircle(markerColor, radius - spacing.s2.toPx(), at)
                    pin.photo?.let { photo ->
                        val sourceSize = minOf(photo.width, photo.height)
                        val frame = radius - spacing.s2.toPx()
                        val path = Path().apply { addOval(androidx.compose.ui.geometry.Rect(at, frame)) }
                        clipPath(path) {
                            drawImage(photo.asImageBitmap(), srcOffset = IntOffset((photo.width-sourceSize)/2, (photo.height-sourceSize)/2),
                                srcSize = IntSize(sourceSize, sourceSize), dstOffset = IntOffset((at.x-frame).toInt(), (at.y-frame).toInt()),
                                dstSize = IntSize((frame*2).toInt(), (frame*2).toInt()))
                        }
                    }
                    if (pin.count > 1 || pin.photo == null) {
                        val badge = if (pin.photo == null) at else at + Offset(radius * .7f, -radius * .7f)
                        drawCircle(colors.ink, WalkMapDimensions.pinCountRadius.toPx(), badge)
                        val count = measurer.measure(pin.count.toString(), style = numberStyle)
                        drawText(count, topLeft = badge - Offset(count.size.width / 2f, count.size.height / 2f))
                    }
                }
                position?.let {
                    val at = project(it, size)
                    drawCircle(colors.onDark, spacing.s8.toPx(), at)
                    drawCircle(colors.ink, spacing.s6.toPx(), at)
                }
                if (completionPhase >= 1.22f && completionPhase <= 1.82f) {
                    segments.lastOrNull()?.lastOrNull()?.let { end ->
                        val at = project(end, size)
                        val t = ((completionPhase - 1.22f) / .6f).coerceIn(0f, 1f)
                        drawCircle(colors.tomato.copy(alpha = 1 - t), markerRadius * (1 + 3 * t), at, style = Stroke(spacing.s2.toPx()))
                        repeat(20) { i ->
                            val angle = i * Math.PI * 2 / 20
                            val distance = markerRadius * t * if (i < 12) 4f else 2.5f
                            val point = at + Offset((kotlin.math.cos(angle) * distance).toFloat(), (kotlin.math.sin(angle) * distance).toFloat())
                            drawCircle((if (i % 3 == 0) colors.ink else if (i % 3 == 1) colors.tomato else colors.lemon).copy(alpha = 1 - t), spacing.s2.toPx(), point)
                        }
                    }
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
