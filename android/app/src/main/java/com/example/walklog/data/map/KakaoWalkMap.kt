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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withClip
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.walklog.domain.GeoPoint
import com.example.walklog.domain.framePoints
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
import kotlin.math.ceil

internal data class WalkMapPin(
    val id: Int, val position: GeoPoint, val count: Int,
    val photo: Bitmap? = null, val selected: Boolean = false,
)

internal data class WalkMapMarkers(
    val photoPinSize: Int,
    val photoPinBorder: Float,
    val emptyPhoto: Int,
    val surface: Int,
    val shadowRadius: Float,
    val shadowY: Float,
    val shadowColor: Int,
    val endpointSize: Int,
    val startRing: Float,
    val hereSize: Int,
    val hereBorder: Float,
    val hereHaloSize: Int,
    val hereColor: Int,
    val hereHaloColor: Int,
    // false 면 사진 핀만 이 모양으로 그리고, 시작 · 끝 · 지금 위치는 기본 모양으로 둔다
    val endpoints: Boolean = true,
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
    coveredMeters: Double? = null,
    onPinClick: (Int) -> Unit,
    onError: () -> Unit,
    modifier: Modifier = Modifier,
    onMapClick: ((GeoPoint) -> Unit)? = null,
    markers: WalkMapMarkers? = null,
    endScale: () -> Float = { 1f },
    insetTop: Int = 0,
    insetBottom: Int = 0,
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
    AndroidView(
        factory = { renderer.view.also { renderer.start() } },
        modifier = modifier,
        onRelease = { renderer.release() },
        update = {
            renderer.render(
                WalkMapContent(segments, pins, position, focusPosition, coveredMeters, endScale(), insetTop, insetBottom),
                WalkMapStyle(routeColor, markerColor, markerTextColor, lineWidth, pinSize, padding, markers),
            )
        },
    )
}

private data class WalkMapContent(
    val segments: List<List<GeoPoint>>,
    val pins: List<WalkMapPin>,
    val position: GeoPoint?,
    val focusPosition: GeoPoint?,
    val coveredMeters: Double?,
    val endScale: Float,
    val insetTop: Int,
    val insetBottom: Int,
)

private data class WalkMapStyle(
    val route: Int,
    val marker: Int,
    val markerText: Int,
    val lineWidth: Float,
    val pinSize: Int,
    val padding: Int,
    val markers: WalkMapMarkers?,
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
    private var endMarker: Label? = null
    private var released = false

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
        val markers = style.markers
        if (pinsChanged || styleChanged || (markers != null && routeChanged)) {
            labelLayer?.removeAll()
            currentMarker = null
            endMarker = null
            if (markers != null && markers.endpoints) {
                content.segments.firstOrNull { it.isNotEmpty() }?.first()?.let { start ->
                    labelLayer?.addLabel(
                        LabelOptions.from(START_LABEL, start.toLatLng()).setRank(ENDPOINT_RANK)
                            .setStyles(LabelStyle.from(drawEndpoint(markers, style.route, filled = false)).setAnchorPoint(0.5f, 0.5f)),
                    )
                }
                endMarker = content.segments.lastOrNull { it.isNotEmpty() }?.last()?.let { end ->
                    labelLayer?.addLabel(
                        LabelOptions.from(END_LABEL, end.toLatLng()).setRank(ENDPOINT_RANK)
                            .setStyles(LabelStyle.from(drawEndpoint(markers, style.route, filled = true)).setAnchorPoint(0.5f, 0.5f)),
                    )
                }
                endMarker?.scaleTo(content.endScale, content.endScale)
            }
            content.pins.forEach { pin ->
                val bitmap = if (markers != null) drawPhotoPin(markers, pin.photo) else drawMarker(style, pin)
                labelLayer?.addLabel(
                    LabelOptions.from(pin.id.toString(), pin.position.toLatLng())
                        .setStyles(LabelStyle.from(bitmap).setAnchorPoint(0.5f, 0.5f))
                        .setClickable(true)
                        .also { if (markers != null) it.setRank(PIN_RANK) },
                )
            }
        } else if (previous?.endScale != content.endScale) {
            endMarker?.scaleTo(content.endScale, content.endScale)
        }
        val position = content.position
        if (position == null) {
            currentMarker?.remove()
            currentMarker = null
        } else {
            val marker = currentMarker
            if (marker == null) {
                val bitmap = if (markers != null && markers.endpoints) drawHere(markers) else drawMarker(style, null)
                currentMarker = labelLayer?.addLabel(
                    LabelOptions.from("position", position.toLatLng())
                        .setStyles(LabelStyle.from(bitmap).setAnchorPoint(0.5f, 0.5f))
                        .also { if (markers != null) it.setRank(HERE_RANK) },
                )
            } else if (previous?.position != position) {
                marker.moveTo(position.toLatLng())
            }
        }
        val insetsChanged = previous?.insetTop != content.insetTop || previous?.insetBottom != content.insetBottom
        if (routeChanged || previous?.focusPosition != content.focusPosition || insetsChanged) {
            val focus = content.focusPosition
            val points = content.segments.flatten()
            when {
                focus != null -> map.moveCamera(CameraUpdateFactory.newCenterPosition(focus.toLatLng(), 16))
                points.size > 1 -> map.moveCamera(CameraUpdateFactory.fitMapPoints(
                    framePoints(points, view.width, view.height, style.padding, content.insetTop, content.insetBottom)
                        .map(GeoPoint::toLatLng).toTypedArray(),
                    style.padding, 17,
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
        canvas.save()
        canvas.clipPath(Path().apply { addCircle(center, center, inside, Path.Direction.CW) })
        canvas.drawBitmap(photo, Rect(left, top, left + side, top + side),
            RectF(center - inside, center - inside, center + inside, center + inside), paint)
        canvas.restore()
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

private const val START_LABEL = "start"
private const val END_LABEL = "end"
private const val ENDPOINT_RANK = 1L
private const val PIN_RANK = 2L
private const val HERE_RANK = 3L

internal fun drawPhotoPin(markers: WalkMapMarkers, photo: Bitmap?): Bitmap {
    val inner = markers.photoPinSize / 2f
    val outer = inner + markers.photoPinBorder
    // 그림자가 잘리지 않게 사방에 그림자만큼 여백을 둔다
    val size = ceil((outer + markers.shadowRadius + markers.shadowY) * 2).toInt()
    val center = size / 2f
    val bitmap = createBitmap(size, size)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        color = markers.surface
        setShadowLayer(markers.shadowRadius, 0f, markers.shadowY, markers.shadowColor)
    }
    canvas.drawCircle(center, center, outer, paint)
    paint.clearShadowLayer()
    if (photo == null) {
        paint.color = markers.emptyPhoto
        canvas.drawCircle(center, center, inner, paint)
    } else {
        val side = minOf(photo.width, photo.height)
        val left = (photo.width - side) / 2
        val top = (photo.height - side) / 2
        canvas.withClip(Path().apply { addCircle(center, center, inner, Path.Direction.CW) }) {
            drawBitmap(photo, Rect(left, top, left + side, top + side),
                RectF(center - inner, center - inner, center + inner, center + inner), paint)
        }
    }
    return bitmap
}

internal fun drawEndpoint(markers: WalkMapMarkers, route: Int, filled: Boolean): Bitmap {
    val size = markers.endpointSize
    val center = size / 2f
    val bitmap = createBitmap(size, size)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (filled) route else markers.surface }
    canvas.drawCircle(center, center, center, paint)
    if (!filled) {
        paint.color = route
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = markers.startRing
        canvas.drawCircle(center, center, center - markers.startRing / 2f, paint)
    }
    return bitmap
}

internal fun drawHere(markers: WalkMapMarkers): Bitmap {
    val size = markers.hereHaloSize
    val center = size / 2f
    val bitmap = createBitmap(size, size)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = markers.hereHaloColor }
    canvas.drawCircle(center, center, center, paint)
    paint.color = markers.surface
    canvas.drawCircle(center, center, markers.hereSize / 2f + markers.hereBorder, paint)
    paint.color = markers.hereColor
    canvas.drawCircle(center, center, markers.hereSize / 2f, paint)
    return bitmap
}
