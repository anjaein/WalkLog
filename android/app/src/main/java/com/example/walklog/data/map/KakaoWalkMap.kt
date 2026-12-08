package com.example.walklog.data.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import android.view.SurfaceHolder
import androidx.compose.animation.core.Easing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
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
import com.kakao.vectormap.camera.CameraAnimation
import com.kakao.vectormap.camera.CameraPosition
import com.kakao.vectormap.camera.CameraUpdate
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
import kotlin.math.hypot
import kotlin.math.pow

internal data class WalkMapPin(
    val id: Int, val position: GeoPoint, val count: Int,
    val photo: Bitmap? = null, val selected: Boolean = false,
    val alpha: Float = 1f,
)

/** 지도 화면 좌표(지도 칸 왼쪽 위 기준 px, 칸 밖으로 넓혀 그릴 때도 칸 기준)와 위경도 사이 변환. 카메라가 움직이면 새 값으로 다시 알린다. */
internal interface WalkMapProjection {
    fun toScreen(point: GeoPoint): Offset?
    fun fromScreen(offset: Offset): GeoPoint?
}

/**
 * 지도 위를 덮은 화면(위치 정하기 판)이 손가락을 먼저 받아 카메라를 옮길 때 쓴다. 좌표는 [WalkMapProjection]처럼 지도 칸 기준 px.
 * 처음 옮기기 전 카메라를 남겨 두었다가 [restore]로 돌린다.
 */
internal interface WalkMapCamera {
    /** 두 손가락 움직임을 시작하고, 이번 움직임에서 쓸 수 있는 배율 범위를 준다. 지도가 준비되지 않았으면 null. */
    fun beginGesture(): ClosedFloatingPointRange<Float>?

    /** [beginGesture] 때 칸의 x 에 있던 땅이 [scale] · x + [shift] 에 보이게 옮긴다. 돌리지 않는다. */
    fun moveGesture(scale: Float, shift: Offset)

    /** [place]를 칸의 [frame] 가운데로 옮긴다. 그러면 [pin]이 [frame] 밖이면 둘 다 들어올 만큼만 줄인다([revealMove]). */
    fun reveal(place: GeoPoint, pin: GeoPoint, frame: ComposeRect, durationMillis: Int, easing: Easing)

    /** 처음 옮기기 전 카메라(돌리거나 기울인 것까지)로 돌린다. 옮긴 적이 없으면 그대로 둔다. 돌아가는 동안은 [beginGesture] · [reveal]을 받지 않는다. */
    fun restore(durationMillis: Int)
}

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
    /** 값이 바뀌면 지금 칸 크기에 맞춰 길을 다시 맞춘다. 칸 크기를 바꾼 뒤에 함께 바꾼다. */
    fitKey: Any? = null,
    /** 칸 양옆으로 width, 위아래로 height(px)만큼 지도를 더 그린다. 칸 가운데와 축척을 지켜서 칸 안의 길은 제자리에 있다. */
    bleed: IntSize = IntSize.Zero,
    /** true 인 동안은 길이 바뀌어도 카메라를 옮기지 않는다. false 로 돌아올 때 그사이 길이 바뀌었으면 그때 맞춘다. */
    holdCamera: Boolean = false,
    onPinClick: (Int) -> Unit,
    onError: () -> Unit,
    modifier: Modifier = Modifier,
    onMapClick: ((GeoPoint) -> Unit)? = null,
    onProjection: ((WalkMapProjection) -> Unit)? = null,
    onCamera: ((WalkMapCamera?) -> Unit)? = null,
    markers: WalkMapMarkers? = null,
    endScale: () -> Float = { 1f },
    insetTop: Int = 0,
    insetBottom: Int = 0,
) {
    val context = LocalContext.current
    val latestPinClick = rememberUpdatedState(onPinClick)
    val latestError = rememberUpdatedState(onError)
    val latestMapClick = rememberUpdatedState(onMapClick)
    val latestProjection = rememberUpdatedState(onProjection)
    val renderer = remember(context) {
        WalkMapRenderer(
            context, { latestPinClick.value(it) }, { latestError.value() }, { latestMapClick.value?.invoke(it) },
            { latestProjection.value?.invoke(it) },
        )
    }
    if (onCamera != null) {
        val latestCamera = rememberUpdatedState(onCamera)
        DisposableEffect(renderer) {
            latestCamera.value(renderer.camera)
            onDispose { latestCamera.value(null) }
        }
    }
    LifecycleResumeEffect(renderer) {
        renderer.view.resume()
        onPauseOrDispose { renderer.view.pause() }
    }
    AndroidView(
        factory = { renderer.view.also { renderer.start() } },
        modifier = modifier.then(
            Modifier.layout { measurable, constraints ->
                if (bleed == IntSize.Zero) {
                    val placeable = measurable.measure(constraints)
                    renderer.box = IntSize(placeable.width, placeable.height)
                    return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                }
                renderer.box = IntSize(constraints.maxWidth, constraints.maxHeight)
                val placeable = measurable.measure(Constraints.fixed(
                    constraints.maxWidth + bleed.width * 2, constraints.maxHeight + bleed.height * 2,
                ))
                layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(-bleed.width, -bleed.height) }
            },
        ),
        onRelease = { renderer.release() },
        update = {
            renderer.bleed(bleed)
            renderer.render(
                WalkMapContent(
                    segments, pins, position, focusPosition, coveredMeters, fitKey, holdCamera,
                    endScale(), insetTop, insetBottom,
                ),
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
    val fitKey: Any?,
    val holdCamera: Boolean,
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
    val onProjection: (WalkMapProjection) -> Unit,
) {
    val view = MapView(context)
    private var map: KakaoMap? = null
    private var renderLatest: (() -> Unit)? = null
    private var drawn: WalkMapContent? = null
    private var drawnStyle: WalkMapStyle? = null
    private var currentMarker: Label? = null
    private var endMarker: Label? = null
    private var released = false
    private var bleed = IntSize.Zero
    var box = IntSize.Zero
    // 지도 SDK 의 화면 크기(viewport)는 뷰 크기보다 몇 프레임 늦게 바뀐다. 화면 좌표 · 길 맞추기는 SDK 가 지금 쓰는 크기를 따라야 해서 따로 든다
    private var shownBleed = IntSize.Zero
    private var scaledBleed = IntSize.Zero
    private var surfaceHeight = 0
    private val scaleKeeper = object : SurfaceHolder.Callback {
        override fun surfaceCreated(holder: SurfaceHolder) = Unit
        override fun surfaceDestroyed(holder: SurfaceHolder) = Unit
        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            val old = surfaceHeight
            surfaceHeight = height
            keepScale(old, height)
        }
    }
    private var refitOnViewport = false
    // holdCamera 동안 바뀐 길을 아직 맞추지 않았다
    private var heldRouteFit = false
    private val stopRefitOnViewport = Runnable { refitOnViewport = false }
    private var heldCamera: CameraPosition? = null
    private var panelCamera: PanelCamera? = null
    private var restoringUntil = 0L
    private var revealFrame: Runnable? = null
    // 이때까지는 판이 옮긴 카메라를 SDK 화면 좌표 대신 같은 셈(FlatCamera)으로 알린다. SDK 좌표는 몇 프레임 늦어 핀이 지도에 처진다
    private var flatUntil = 0L
    private val publishSdkProjection = Runnable { publishProjection() }
    private var followUntil = 0L
    // 카메라 애니메이션 중에는 SDK 가 움직임 끝에만 알려서, 그동안 매 프레임 화면 좌표를 다시 알려 겹쳐 그린 핀이 지도를 따라가게 한다
    private val followFrame = object : Runnable {
        override fun run() {
            publishProjection()
            if (!released && SystemClock.uptimeMillis() < followUntil) view.postOnAnimation(this)
        }
    }

    val camera = object : WalkMapCamera {
        override fun beginGesture(): ClosedFloatingPointRange<Float>? {
            val map = liveMap() ?: return null
            if (SystemClock.uptimeMillis() < restoringUntil) return null
            val panel = panelCamera(map) ?: return null
            stopReveal()
            panel.gestureFrom = panel.current
            // SDK 의 확대 단계는 정수라 한 단계 안쪽은 어림이다. 한 단계마다 카메라 높이가 반이 된다
            val scale = panel.current.scale
            return 2f.pow(map.cameraMinLevel - panel.base.zoomLevel) / scale..2f.pow(map.cameraMaxLevel - panel.base.zoomLevel) / scale
        }

        override fun moveGesture(scale: Float, shift: Offset) {
            val map = liveMap() ?: return
            val panel = panelCamera ?: return
            val from = panel.gestureFrom ?: return
            movePanel(map, panel, from.then(CameraMove(scale, shift)))
        }

        override fun reveal(place: GeoPoint, pin: GeoPoint, frame: ComposeRect, durationMillis: Int, easing: Easing) {
            val map = liveMap() ?: return
            if (SystemClock.uptimeMillis() < restoringUntil) return
            val panel = panelCamera(map) ?: return
            stopReveal()
            panel.gestureFrom = null
            val from = panel.current
            val move = revealMove(
                from.movedFrom(panel.boxOf(place)), from.movedFrom(panel.boxOf(pin)), frame,
                2f.pow(map.cameraMinLevel - panel.base.zoomLevel) / from.scale,
            )
            val to = from.then(move)
            if (durationMillis <= 0) {
                movePanel(map, panel, to)
                return
            }
            // SDK 애니메이션은 중간 카메라를 알 수 없어서, 매 프레임 직접 옮겨 핀을 같은 셈으로 놓는다
            val startedAt = SystemClock.uptimeMillis()
            revealFrame = object : Runnable {
                override fun run() {
                    if (revealFrame !== this) return
                    val live = liveMap() ?: return
                    val fraction = ((SystemClock.uptimeMillis() - startedAt).toFloat() / durationMillis).coerceAtMost(1f)
                    movePanel(live, panel, lerpMove(from, to, easing.transform(fraction)))
                    if (fraction < 1f) view.postOnAnimation(this) else revealFrame = null
                }
            }.also(view::postOnAnimation)
        }

        override fun restore(durationMillis: Int) {
            val saved = heldCamera ?: return
            heldCamera = null
            panelCamera = null
            stopReveal()
            flatUntil = 0L
            restoringUntil = SystemClock.uptimeMillis() + durationMillis
            animateCamera(liveMap() ?: return, CameraUpdateFactory.newCameraPosition(saved), durationMillis)
        }
    }

    /**
     * 판이 카메라를 옮기는 동안의 기준. [base]는 처음 옮길 때 카메라를 북쪽이 위 · 기울지 않게 편 것이고, [flat]은 그 화면 셈이다.
     * 지금 카메라는 [base]를 칸 기준 [current]만큼 옮긴 것이라, 다음 움직임도 SDK 에 다시 묻지 않고 이어서 셈한다.
     */
    private class PanelCamera(val base: CameraPosition, val flat: FlatCamera, val toBox: Offset) {
        var current = CameraMove(1f, Offset.Zero)
        var gestureFrom: CameraMove? = null

        fun boxOf(point: GeoPoint): Offset = flat.screenOf(point) + toBox
    }

    private fun panelCamera(map: KakaoMap): PanelCamera? {
        panelCamera?.let { return it }
        val now = map.cameraPosition ?: return null
        val flat = northUpCamera(map, now) ?: return null
        val base = CameraPosition.from(CameraPosition.Builder(now).setRotationAngle(0.0).setTiltAngle(0.0))
        if (heldCamera == null) heldCamera = now
        if (now.rotationAngle != 0.0 || now.tiltAngle != 0.0) map.moveCamera(CameraUpdateFactory.newCameraPosition(base))
        return PanelCamera(base, flat, frameShift()).also { panelCamera = it }
    }

    private fun movePanel(map: KakaoMap, panel: PanelCamera, move: CameraMove) {
        panel.current = move
        val source = gestureSource(panel.flat.centerAt, move.scale, move.shift, -panel.toBox)
        map.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.from(
            CameraPosition.Builder(panel.base).setPosition(panel.flat.pointAt(source).toLatLng()).setHeight(panel.base.height / move.scale),
        )))
        flatUntil = SystemClock.uptimeMillis() + FOLLOW_TAIL_MS
        publishProjection()
        view.removeCallbacks(publishSdkProjection)
        view.postDelayed(publishSdkProjection, FOLLOW_TAIL_MS + 1)
    }

    private fun stopReveal() {
        revealFrame?.let(view::removeCallbacks)
        revealFrame = null
    }

    /** 판 밖에서 카메라를 옮기면(길 맞추기 · 축척 지키기) 판의 기준은 다시 잰다. 돌아갈 카메라는 그대로 둔다. */
    private fun dropPanelCamera() {
        stopReveal()
        panelCamera = null
        flatUntil = 0L
    }

    /**
     * [camera]를 북쪽이 위 · 기울지 않게 폈을 때의 화면 셈. 이미 펴져 있으면 두 점을 재서 그대로 쓴다.
     * 돌리거나 기울였으면 가운데를 지나는 가로줄로 축척을 잰다: 가로줄은 돌려도 길이가 같고, 기울이는 축과 나란해서 줄어들지 않는다.
     */
    private fun northUpCamera(map: KakaoMap, camera: CameraPosition): FlatCamera? {
        val center = map.toScreenPoint(camera.position) ?: return null
        val centerGeo = GeoPoint(camera.position.latitude, camera.position.longitude)
        val centerAt = Offset(center.x.toFloat(), center.y.toFloat())
        if (camera.rotationAngle == 0.0 && camera.tiltAngle == 0.0) {
            val corner = map.fromScreenPoint(center.x + FLAT_PROBE_PX, center.y + FLAT_PROBE_PX) ?: return null
            return FlatCamera(
                centerGeo, centerAt,
                GeoPoint(corner.latitude, corner.longitude), centerAt + Offset(FLAT_PROBE_PX.toFloat(), FLAT_PROBE_PX.toFloat()),
            )
        }
        val side = map.fromScreenPoint(center.x + FLAT_PROBE_PX, center.y) ?: return null
        val perPixel = hypot(
            mercatorX(side.longitude) - mercatorX(centerGeo.longitude), mercatorY(side.latitude) - mercatorY(centerGeo.latitude),
        ) / FLAT_PROBE_PX
        if (perPixel == 0.0 || !perPixel.isFinite()) return null
        return FlatCamera.northUp(centerGeo, centerAt, perPixel)
    }

    private fun animateCamera(map: KakaoMap, update: CameraUpdate, durationMillis: Int) {
        if (durationMillis > 0) map.moveCamera(update, CameraAnimation.from(durationMillis, false, false)) else map.moveCamera(update)
        followUntil = SystemClock.uptimeMillis() + durationMillis + FOLLOW_TAIL_MS
        view.removeCallbacks(followFrame)
        view.postOnAnimation(followFrame)
    }

    fun start() {
        view.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) view.post { refitIfPending() }
        }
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
                        watchSurface()
                        kakaoMap.setOnMapClickListener { _, position, _, _ ->
                            onMapClick(GeoPoint(position.latitude, position.longitude))
                        }
                        kakaoMap.setOnLabelClickListener { _, _, label ->
                            val photoId = label.labelId.toIntOrNull()
                            if (photoId != null) onPinClick(photoId)
                            photoId != null
                        }
                        kakaoMap.setOnCameraMoveEndListener { _, _, _ -> view.post { publishProjection() } }
                        kakaoMap.setOnViewportChangeListener { _, _ ->
                            view.post {
                                val before = shownBleed
                                liveMap()?.let(::syncShownBleed)
                                if (shownBleed != before) dropPanelCamera()
                                refitIfPending()
                                publishProjection()
                            }
                        }
                        syncShownBleed(kakaoMap)
                        renderLatest?.invoke()
                        publishProjection()
                    }
                }
            },
        )
    }

    // 카메라가 움직일 때마다 새 객체로 알려야 화면이 지도 위에 겹쳐 그린 것(핀 끌기 꼬리표 등)을 다시 놓는다
    private fun publishProjection() {
        if (map == null || released) return
        val panel = panelCamera
        if (panel != null && SystemClock.uptimeMillis() < flatUntil) {
            val move = panel.current
            onProjection(object : WalkMapProjection {
                override fun toScreen(point: GeoPoint): Offset = move.movedFrom(panel.boxOf(point))

                override fun fromScreen(offset: Offset): GeoPoint? =
                    runCatching { panel.flat.pointAt(move.startOf(offset) - panel.toBox) }.getOrNull()
            })
            return
        }
        // 화면이 예전 값을 잠깐 들고 있을 수 있어서, 지도를 닫은 뒤에는 끝난 지도를 부르지 않고 null 을 준다
        onProjection(object : WalkMapProjection {
            override fun toScreen(point: GeoPoint): Offset? {
                val map = liveMap() ?: return null
                return map.toScreenPoint(point.toLatLng())?.let { Offset(it.x.toFloat(), it.y.toFloat()) + frameShift() }
            }

            override fun fromScreen(offset: Offset): GeoPoint? {
                val map = liveMap() ?: return null
                val at = offset - frameShift()
                return map.fromScreenPoint(at.x.toInt(), at.y.toInt())
                    ?.takeIf { it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0 }
                    ?.let { GeoPoint(it.latitude, it.longitude) }
            }
        })
    }

    // SDK 화면 좌표는 SDK 가 아는 크기 기준이라, 뷰를 넓혔어도 SDK 가 새 크기를 받기 전에는 예전 자리로 옮긴다
    private fun frameShift(): Offset = Offset(-shownBleed.width.toFloat(), -shownBleed.height.toFloat())

    /** SDK 화면 크기가 칸을 몇만큼 넓힌 것인지 맞춰 둔다. 칸이 바뀌는 중이라 어느 쪽과도 맞지 않으면 그대로 둔다. */
    private fun syncShownBleed(map: KakaoMap) {
        val viewport = map.viewport?.takeUnless { it.isEmpty } ?: return
        val size = IntSize(viewport.width(), viewport.height())
        shownBleed = listOf(bleed, shownBleed, IntSize.Zero)
            .firstOrNull { size == IntSize(box.width + it.width * 2, box.height + it.height * 2) } ?: shownBleed
    }

    // SDK 의 GL 스레드는 새 크기를 받자마자 한 장을 그린다. 그 한 장부터 축척이 맞도록 SDK 콜백보다 먼저 불리게 순서를 바꾼다
    private fun watchSurface() {
        val surface = view.surfaceView ?: return
        val holder = surface.holder
        surfaceHeight = surface.height
        scaledBleed = bleed
        holder.removeCallback(scaleKeeper)
        val sdk = surface as? SurfaceHolder.Callback
        if (sdk != null) holder.removeCallback(sdk)
        holder.addCallback(scaleKeeper)
        if (sdk != null) holder.addCallback(sdk)
    }

    /**
     * 지도 SDK 는 화면 높이가 바뀌면 같은 땅 높이가 보이도록 축척을 바꾼다. 넓히고 줄이는 동안은 칸 안이 그대로 보여야 해서,
     * 높이에 비례해 카메라 높이를 바꿔 축척을 지킨다.
     */
    private fun keepScale(oldHeight: Int, newHeight: Int) {
        val before = scaledBleed
        scaledBleed = bleed
        if (before == bleed || oldHeight <= 0 || oldHeight - before.height * 2 != newHeight - bleed.height * 2) return
        val map = liveMap() ?: return
        val camera = map.cameraPosition ?: return
        dropPanelCamera()
        map.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.from(
            CameraPosition.Builder(camera).setHeight(camera.height * newHeight / oldHeight),
        )))
    }

    fun bleed(value: IntSize) {
        if (value == bleed) return
        bleed = value
        // 넓히고 줄이는 것은 칸 크기가 바뀐 것이 아니라서, 남은 다시 맞추기가 넓힌 크기에 길을 맞추지 않게 멈춘다
        refitOnViewport = false
        view.removeCallbacks(stopRefitOnViewport)
    }

    private fun liveMap(): KakaoMap? = map.takeUnless { released }

    private fun refitIfPending() {
        if (!refitOnViewport) return
        val map = liveMap() ?: return
        fitCamera(map, drawn ?: return, drawnStyle ?: return)
        publishProjection()
    }

    fun release() {
        released = true
        renderLatest = null
        view.removeCallbacks(stopRefitOnViewport)
        view.removeCallbacks(followFrame)
        view.removeCallbacks(publishSdkProjection)
        stopReveal()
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
            // 한 RouteLine 안의 조각들은 SDK 가 끝과 끝을 이어 그린다. GPS 가 끊긴 사이에 직선이 생기지 않게 끊긴 선마다 따로 올린다
            splitWalkLine(content.segments, content.coveredMeters).forEach { line ->
                lineLayer?.addRouteLine(RouteLineOptions.from(line.map { (points, ahead) ->
                    RouteLineSegment.from(points.map(GeoPoint::toLatLng), if (ahead) dotStyle else lineStyle)
                }))
            }
        }
        val markers = style.markers
        val previousPins = previous?.pins
        val redrawLabels = pinsChanged || styleChanged || (markers != null && routeChanged)
        if (!styleChanged && !(markers != null && routeChanged) && previousPins != null && pinsChanged && onlyMoved(previousPins, content.pins)) {
            // 핀을 끄는 동안에는 자리만 바뀐다. 매번 그림을 새로 그리지 않고 옮기기만 한다
            content.pins.zip(previousPins).filter { (pin, old) -> pin.position != old.position }.forEach { (pin, _) ->
                labelLayer?.getLabel(pin.id.toString())?.moveTo(pin.position.toLatLng())
            }
            if (previous.endScale != content.endScale) endMarker?.scaleTo(content.endScale, content.endScale)
        } else if (redrawLabels) {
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
        val insetsChanged = previous != null && (previous.insetTop != content.insetTop || previous.insetBottom != content.insetBottom)
        val refit = previous != null && previous.fitKey != content.fitKey
        // 처음 그릴 때는 잡아 둔 카메라가 없으니 늘 맞춘다
        val holding = content.holdCamera && previous != null
        if (routeChanged && holding) heldRouteFit = true
        val fitRoute = !holding && (routeChanged || heldRouteFit)
        if (!holding) heldRouteFit = false
        val moveCamera = fitRoute || previous?.focusPosition != content.focusPosition || refit || (insetsChanged && !holding)
        if (moveCamera) fitCamera(map, content, style)
        if (refit) {
            // 칸 크기를 바꾼 뒤 뷰 크기 · 지도 SDK 의 화면 크기(viewport)는 조금 늦게 바뀐다. 지금 맞춘 것이 옛 크기 기준일 수 있어서,
            // 잠깐 동안은 크기가 바뀔 때마다 새 크기로 다시 맞춘다
            refitOnViewport = true
            view.removeCallbacks(stopRefitOnViewport)
            view.postDelayed(stopRefitOnViewport, REFIT_WAIT_MS)
        }
        drawn = content
        drawnStyle = style
        if (moveCamera) view.post { publishProjection() }
    }

    private fun fitCamera(map: KakaoMap, content: WalkMapContent, style: WalkMapStyle) {
        dropPanelCamera()
        val focus = content.focusPosition
        val points = content.segments.flatten()
        when {
            focus != null -> map.moveCamera(CameraUpdateFactory.newCenterPosition(focus.toLatLng(), 16))
            points.size > 1 -> map.moveCamera(CameraUpdateFactory.fitMapPoints(
                boxFitPoints(map, framedPoints(points, content, style), style.padding).map(GeoPoint::toLatLng).toTypedArray(),
                style.padding, 17,
            ))
            points.size == 1 -> map.moveCamera(CameraUpdateFactory.newCenterPosition(points.first().toLatLng(), 16))
        }
    }

    // 지도 위 · 아래가 다른 판에 가려지면 그만큼 비켜서 맞춘다. 넓혀 그리는 동안에도 칸 크기를 기준으로 한다
    private fun framedPoints(points: List<GeoPoint>, content: WalkMapContent, style: WalkMapStyle): List<GeoPoint> {
        val cell = box.takeUnless { it == IntSize.Zero } ?: IntSize(view.width, view.height)
        return framePoints(points, cell.width, cell.height, style.padding, content.insetTop, content.insetBottom)
    }

    // SDK 는 넓힌 화면 전체에 맞추므로, 넓혀 그리는 동안에는 칸에 맞춘 축척이 되는 더 넓은 범위를 대신 맞춘다
    private fun boxFitPoints(map: KakaoMap, points: List<GeoPoint>, padding: Int): List<GeoPoint> {
        syncShownBleed(map)
        val viewport = map.viewport?.takeUnless { it.isEmpty }
        if (shownBleed == IntSize.Zero || viewport == null) return points
        return boxFitCorners(points, IntSize(viewport.width(), viewport.height()), shownBleed, padding)
    }

    private companion object {
        const val REFIT_WAIT_MS = 1_000L
        const val FLAT_PROBE_PX = 256
        // 애니메이션이 끝난 뒤 SDK 가 마지막 한 장을 그릴 때까지 조금 더 따라간다
        const val FOLLOW_TAIL_MS = 100L
    }
}

private fun onlyMoved(before: List<WalkMapPin>, after: List<WalkMapPin>): Boolean =
    before.size == after.size && before.zip(after).all { (old, new) -> old.copy(position = new.position) == new }

private fun GeoPoint.toLatLng(): LatLng = LatLng.from(latitude, longitude)

private fun drawMarker(style: WalkMapStyle, pin: WalkMapPin? = null): Bitmap {
    val size = if (pin?.selected == true) (style.pinSize * 1.4f).toInt() else style.pinSize
    val center = size / 2f
    val bitmap = createBitmap(size, size)
    val canvas = Canvas(bitmap)
    val layer = pin?.alpha?.takeIf { it < 1f }?.let { canvas.saveLayerAlpha(0f, 0f, size.toFloat(), size.toFloat(), (it * 255).toInt()) }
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
    layer?.let(canvas::restoreToCount)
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
