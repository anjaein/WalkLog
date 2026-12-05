package com.example.walklog.data.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withClip
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.splitWalkLine
import com.kakao.vectormap.KakaoMap
import com.kakao.vectormap.KakaoMapReadyCallback
import com.kakao.vectormap.KakaoMapSdk
import com.kakao.vectormap.LatLng
import com.kakao.vectormap.MapLifeCycleCallback
import com.kakao.vectormap.MapView
import com.kakao.vectormap.camera.CameraUpdateFactory
import com.kakao.vectormap.label.Label
import com.kakao.vectormap.label.LabelOptions
import com.kakao.vectormap.label.LabelStyle
import com.kakao.vectormap.route.RouteLineOptions
import com.kakao.vectormap.route.RouteLinePattern
import com.kakao.vectormap.route.RouteLineSegment
import com.kakao.vectormap.route.RouteLineStyle
import com.kakao.vectormap.route.RouteLineStyles

internal data class WalkMapPin(
    val id: Int, val position: GeoPoint, val count: Int,
    val photo: Bitmap? = null, val selected: Boolean = false,
)

internal fun isWalkMapAvailable(): Boolean = KakaoMapSdk.isInitialized()

@Composable
internal fun KakaoWalkMap(
    segments: List<List<GeoPoint>>,
    pins: List<WalkMapPin>,
    position: GeoPoint?,
    focusPosition: GeoPoint?,
    routeColor: Int,
    markerColor: Int,
    markerTextColor: Int,
    lineWidth: Float,
    pinSize: Int,
    padding: Int,
    modifier: Modifier = Modifier,
    coveredMeters: Double? = null,
    onPinClick: (Int) -> Unit,
    onError: () -> Unit,
    onMapClick: ((GeoPoint) -> Unit)? = null,
    onPinDrag: ((Int, GeoPoint) -> Unit)? = null,
) {
    val context = LocalContext.current
    val latestPinClick = rememberUpdatedState(onPinClick)
    val latestError = rememberUpdatedState(onError)
    val latestMapClick = rememberUpdatedState(onMapClick)
    val renderer = remember(context) {
        WalkMapRenderer(context, { latestPinClick.value(it) }, { latestError.value() }, { latestMapClick.value?.invoke(it) })
    }
    LifecycleResumeEffect(renderer) {
        renderer.view.resume()
        onPauseOrDispose { renderer.view.pause() }
    }
    val latestDrag = rememberUpdatedState(onPinDrag)
    Box(modifier.then(if (onPinDrag == null) Modifier else Modifier.pointerInput(renderer) {
        var id: Int? = null
        var at = Offset.Zero
        detectDragGesturesAfterLongPress(onDragStart = { point ->
            at = point; id = renderer.pinAt(point, pinSize * 1.5f)
        }, onDragCancel = { id = null }, onDragEnd = {
            val pin = id
            if (pin != null) renderer.positionAt(at)?.let { latestDrag.value?.invoke(pin, it) }
            id = null
        }) { change, amount -> if (id != null) { change.consume(); at += amount } }
    })) {
    AndroidView(
        factory = { renderer.view.also { renderer.start() } },
        modifier = Modifier.fillMaxSize(),
        onRelease = { renderer.release() },
        update = {
            renderer.render(
                WalkMapContent(segments, pins, position, focusPosition, coveredMeters),
                WalkMapStyle(routeColor, markerColor, markerTextColor, lineWidth, pinSize, padding),
            )
        },
    )
    }
}

private data class WalkMapContent(
    val segments: List<List<GeoPoint>>,
    val pins: List<WalkMapPin>,
    val position: GeoPoint?,
    val focusPosition: GeoPoint?,
    val coveredMeters: Double?,
)

private data class WalkMapStyle(
    val route: Int,
    val marker: Int,
    val markerText: Int,
    val lineWidth: Float,
    val pinSize: Int,
    val padding: Int,
)

private class WalkMapRenderer(
    context: Context,
    val onPinClick: (Int) -> Unit,
    val onError: () -> Unit,
    val onMapClick: (GeoPoint) -> Unit,
) {
    val view = MapView(context)
    private var map: KakaoMap? = null
    private var renderLatest: (() -> Unit)? = null
    private var drawn: WalkMapContent? = null
    private var drawnStyle: WalkMapStyle? = null
    private var currentMarker: Label? = null
    private var released = false

    fun pinAt(at: Offset, radius: Float): Int? {
        val map = map ?: return null
        return drawn?.pins?.mapNotNull { pin -> map.toScreenPoint(pin.position.toLatLng())?.let { p ->
            pin.id to (Offset(p.x.toFloat(), p.y.toFloat()) - at).getDistance()
        } }?.filter { it.second <= radius }?.minByOrNull { it.second }?.first
    }

    fun positionAt(at: Offset): GeoPoint? = map?.fromScreenPoint(at.x.toInt(), at.y.toInt())?.let { GeoPoint(it.latitude, it.longitude) }

    fun start() {
        view.start(
            object : MapLifeCycleCallback() {
                override fun onMapDestroy() {
                    map = null
                }

                override fun onMapError(error: Exception) {
                    view.post { if (!released) onError() }
                }
            },
            object : KakaoMapReadyCallback() {
                override fun onMapReady(kakaoMap: KakaoMap) {
                    view.post {
                        if (released) return@post
                        map = kakaoMap
                        kakaoMap.setGestureEnable(com.kakao.vectormap.GestureType.Zoom, true)
                        kakaoMap.setGestureEnable(com.kakao.vectormap.GestureType.Pan, true)
                        kakaoMap.setOnMapClickListener { _, position, _, _ ->
                            onMapClick(GeoPoint(position.latitude, position.longitude))
                        }
                        kakaoMap.setOnLabelClickListener { _, _, label ->
                            val photoId = label.labelId.toIntOrNull()
                            if (photoId != null) onPinClick(photoId)
                            photoId != null
                        }
                        renderLatest?.invoke()
                    }
                }
            },
        )
    }

    fun release() {
        released = true
        renderLatest = null
        view.finish()
    }

    fun render(content: WalkMapContent, style: WalkMapStyle) {
        renderLatest = { render(content, style) }
        val map = map ?: return
        val previous = drawn
        if (previous == content && drawnStyle == style) return
        val styleChanged = drawnStyle != style
        val routeChanged = previous?.segments != content.segments
        val pinsChanged = previous?.pins != content.pins
        val lineLayer = map.routeLineManager?.layer
        val labelLayer = map.labelManager?.layer
        if (routeChanged || styleChanged || previous.coveredMeters != content.coveredMeters) {
            lineLayer?.removeAll()
            val lineStyle = RouteLineStyles.from(RouteLineStyle.from(style.lineWidth, style.route))
            val dotStyle = if (content.coveredMeters != null) {
                val size = style.lineWidth.toInt().coerceAtLeast(2)
                val dot = createBitmap(size, size)
                Canvas(dot).drawCircle(size / 2f, size / 2f, size / 2f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style.route })
                val pattern = RouteLinePattern.from(dot, style.lineWidth * 1.8f)
                RouteLineStyles.from(RouteLineStyle.from(pattern))
            } else lineStyle
            val lines = splitWalkLine(content.segments, content.coveredMeters).filter { it.first.size > 1 }.map { (segment, ahead) ->
                RouteLineSegment.from(segment.map(GeoPoint::toLatLng), if (ahead) dotStyle else lineStyle)
            }
            if (lines.isNotEmpty()) lineLayer?.addRouteLine(RouteLineOptions.from(lines))
        }
        if (pinsChanged || styleChanged) {
            labelLayer?.removeAll()
            currentMarker = null
            content.pins.forEach { pin ->
                labelLayer?.addLabel(
                    LabelOptions.from(pin.id.toString(), pin.position.toLatLng())
                        .setStyles(LabelStyle.from(drawMarker(style, pin)).setAnchorPoint(0.5f, 0.5f))
                        .setClickable(true),
                )
            }
        }
        val position = content.position
        if (position == null) {
            currentMarker?.remove()
            currentMarker = null
        } else {
            val marker = currentMarker
            if (marker == null) {
                currentMarker = labelLayer?.addLabel(
                    LabelOptions.from("position", position.toLatLng())
                        .setStyles(LabelStyle.from(drawMarker(style, null)).setAnchorPoint(0.5f, 0.5f)),
                )
            } else if (previous?.position != position) {
                marker.moveTo(position.toLatLng())
            }
        }
        if (routeChanged || previous.focusPosition != content.focusPosition) {
            val focus = content.focusPosition
            val points = content.segments.flatten()
            when {
                focus != null -> map.moveCamera(CameraUpdateFactory.newCenterPosition(focus.toLatLng(), 16))
                points.size > 1 -> map.moveCamera(CameraUpdateFactory.fitMapPoints(
                    points.map(GeoPoint::toLatLng).toTypedArray(), style.padding, 17,
                ))
                points.size == 1 -> map.moveCamera(CameraUpdateFactory.newCenterPosition(points.first().toLatLng(), 16))
            }
        }
        drawn = content
        drawnStyle = style
    }
}

private fun GeoPoint.toLatLng(): LatLng = LatLng.from(latitude, longitude)

private fun drawMarker(style: WalkMapStyle, pin: WalkMapPin? = null): Bitmap {
    val size = if (pin?.selected == true) (style.pinSize * 1.4f).toInt() else style.pinSize
    val center = size / 2f
    val bitmap = createBitmap(size, size)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        color = if (pin?.selected == true) style.marker else style.markerText
    }
    val radius = if (pin == null) center * 0.57f else center * .94f
    canvas.drawCircle(center, center, radius, paint)
    val inside = radius * .90f
    paint.color = style.marker
    canvas.drawCircle(center, center, inside, paint)
    pin?.photo?.let { photo ->
        val side = minOf(photo.width, photo.height)
        val left = (photo.width - side) / 2
        val top = (photo.height - side) / 2
        canvas.withClip(Path().apply { addCircle(center, center, inside, Path.Direction.CW) }) {
            drawBitmap(photo, Rect(left, top, left + side, top + side),
                RectF(center - inside, center - inside, center + inside, center + inside), paint)
        }
    }
    if (pin != null && (pin.photo == null || pin.count > 1)) {
        val x = if (pin.photo == null) center else center + inside * .7f
        val y = if (pin.photo == null) center else center - inside * .7f
        paint.color = style.marker
        canvas.drawCircle(x, y, size * .17f, paint)
        paint.color = style.markerText
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = size * .22f
        canvas.drawText(pin.count.toString(), x, y - (paint.ascent() + paint.descent()) / 2f, paint)
    }
    return bitmap
}
