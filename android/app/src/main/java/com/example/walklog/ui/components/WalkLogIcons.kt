package com.example.walklog.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * 프로토타입(js/ui.js)의 24px 선 아이콘을 그대로 옮긴 것. 선 굵기 2, 끝 둥글게.
 * 색은 Icon(tint = ...)으로 정하므로 여기 선 색은 의미 없다.
 * 아이콘 라이브러리(material-icons-extended)를 따로 넣지 않으려고 직접 만들었다.
 */
object WalkLogIcons {
    val Home: ImageVector by lazy {
        lineIcon("Home", "M4 10.5 12 4l8 6.5V20a1 1 0 0 1-1 1h-4.5v-6h-5v6H5a1 1 0 0 1-1-1z")
    }
    val Map: ImageVector by lazy {
        lineIcon("Map", "M9 4 3.5 6v14L9 18l6 2 5.5-2V4L15 6z", "M9 4v14M15 6v14")
    }
    val Compass: ImageVector by lazy {
        lineIcon("Compass", circle(12f, 12f, 9f), "m15.5 8.5-2 5-5 2 2-5z")
    }
    val Back: ImageVector by lazy {
        lineIcon("Back", "M19 12H5M11 18l-6-6 6-6")
    }
    val Close: ImageVector by lazy {
        lineIcon("Close", "M6 6l12 12M18 6 6 18")
    }

    // 사진 칸 빼기 버튼처럼 12dp로 작게 그릴 때 쓰는 굵은 X (프로토타입 icon('close', 12, stroke-width 3))
    val CloseBold: ImageVector by lazy {
        lineIcon("CloseBold", "M6 6l12 12M18 6 6 18", strokeWidth = BOLD_STROKE_WIDTH)
    }
    val Search: ImageVector by lazy {
        lineIcon("Search", circle(11f, 11f, 6.5f), "m20 20-4.2-4.2")
    }
    val History: ImageVector by lazy {
        lineIcon("History", "M3.5 12a8.5 8.5 0 1 0 2.6-6.1L3.5 8.5", "M3.5 4v4.5H8", "M12 7.5V12l3 2")
    }

    // 채운 원에 X 를 뚫은 것 (검색창 지우기). 프로토타입은 원 위에 흰 선을 그렸는데, tint 한 색으로 그리려고 X 모양을 구멍으로 뺐다
    val ClearFilled: ImageVector by lazy {
        filledIcon(
            "ClearFilled",
            circle(12f, 12f, 10f) +
                "M16.74 8.82 13.56 12l3.18 3.18-1.56 1.56L12 13.56l-3.18 3.18-1.56-1.56L10.44 12 7.26 8.82l1.56-1.56L12 10.44l3.18-3.18z",
        )
    }
    val Plus: ImageVector by lazy {
        lineIcon("Plus", "M12 5v14M5 12h14")
    }
    val ChevronRight: ImageVector by lazy {
        lineIcon("ChevronRight", "m9 6 6 6-6 6")
    }
    val Share: ImageVector by lazy {
        lineIcon("Share", "M12 15V4M8 8l4-4 4 4M5 13v6h14v-6")
    }
    val Menu: ImageVector by lazy {
        lineIcon("Menu", "M4 7h16M4 12h16M4 17h16")
    }
    val More: ImageVector by lazy {
        lineIcon("More", circle(5f, 12f, 1.2f), circle(12f, 12f, 1.2f), circle(19f, 12f, 1.2f))
    }
    val Gear: ImageVector by lazy {
        lineIcon(
            "Gear",
            circle(12f, 12f, 3f),
            "M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z",
        )
    }
    val ChevronLeft: ImageVector by lazy {
        lineIcon("ChevronLeft", "m15 6-6 6 6 6")
    }
    val Lock: ImageVector by lazy {
        lineIcon(
            "Lock",
            "M7 11h10a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-6a2 2 0 0 1 2-2z",
            "M8 11V8a4 4 0 0 1 8 0v3",
        )
    }
    val Globe: ImageVector by lazy {
        lineIcon(
            "Globe",
            circle(12f, 12f, 9f),
            "M3 12h18M12 3c2.5 2.6 3.8 5.6 3.8 9s-1.3 6.4-3.8 9c-2.5-2.6-3.8-5.6-3.8-9S9.5 5.6 12 3z",
        )
    }
    val Bookmark: ImageVector by lazy {
        lineIcon("Bookmark", "M6 4h12v17l-6-4-6 4z")
    }
    val BookmarkFill: ImageVector by lazy {
        lineIcon("BookmarkFill", "M6 4h12v17l-6-4-6 4z", filled = true)
    }
    val Camera: ImageVector by lazy {
        lineIcon("Camera", "M4 8h3l2-3h6l2 3h3v11H4z", circle(12f, 13f, 3.5f))
    }
    val Pin: ImageVector by lazy {
        lineIcon("Pin", "M12 21s-6.5-6-6.5-11a6.5 6.5 0 0 1 13 0c0 5-6.5 11-6.5 11z", circle(12f, 10f, 2.3f))
    }
    val Moon: ImageVector by lazy {
        lineIcon("Moon", "M19.5 14.5A7.5 7.5 0 1 1 9.5 4.5a6 6 0 0 0 10 10z")
    }
    val Calendar: ImageVector by lazy {
        lineIcon(
            "Calendar",
            "M6 5h12a2.5 2.5 0 0 1 2.5 2.5v10.5a2.5 2.5 0 0 1-2.5 2.5H6a2.5 2.5 0 0 1-2.5-2.5V7.5A2.5 2.5 0 0 1 6 5z",
            "M8 3v4M16 3v4M3.5 10h17",
        )
    }
    val Logout: ImageVector by lazy {
        lineIcon("Logout", "M10 4H6a1 1 0 0 0-1 1v14a1 1 0 0 0 1 1h4M15 8l4 4-4 4M19 12H9")
    }
    val User: ImageVector by lazy {
        lineIcon("User", circle(12f, 8f, 4f), "M4.5 20c1.2-3.5 4-5 7.5-5s6.3 1.5 7.5 5")
    }
    val Heart: ImageVector by lazy {
        lineIcon("Heart", HEART_PATH)
    }
    val HeartFill: ImageVector by lazy {
        lineIcon("HeartFill", HEART_PATH, filled = true)
    }
    val Nav: ImageVector by lazy {
        lineIcon("Nav", "M20 4 4 11l7 2 2 7z")
    }
    val Edit: ImageVector by lazy {
        lineIcon("Edit", "M4 20h4L19 9l-4-4L4 16z", "m13.5 6.5 4 4")
    }
    val Grid: ImageVector by lazy {
        lineIcon("Grid", "M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h6v6h-6z")
    }
    val Trash: ImageVector by lazy {
        lineIcon("Trash", "M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3")
    }

    // 채운 삼각형에 느낌표를 구멍으로 뺀 것 (삭제 확인창). tint 한 색으로 그리려고 느낌표를 비웠다
    val Warning: ImageVector by lazy {
        filledIcon("Warning", "M12 2.5 1.5 21h21z" + "M11 9h2v6h-2z" + "M11 16.5h2v2h-2z")
    }

    // 둥근 네모 (기록 멈추기 확인창, 프로토타입 rec.js stopIcon)
    val Stop: ImageVector by lazy {
        filledIcon("Stop", "M8 5h8a3 3 0 0 1 3 3v8a3 3 0 0 1-3 3H8a3 3 0 0 1-3-3V8a3 3 0 0 1 3-3z")
    }

    // 비밀번호 보기 · 숨기기 (피그마 icon/eye, 프로토타입 eyeOff)
    val Eye: ImageVector by lazy {
        lineIcon(
            "Eye",
            "M2.06 12.35a1 1 0 0 1 0-.7 10.75 10.75 0 0 1 19.88 0 1 1 0 0 1 0 .7 10.75 10.75 0 0 1-19.88 0",
            circle(12f, 12f, 3f),
        )
    }
    val EyeOff: ImageVector by lazy {
        lineIcon(
            "EyeOff",
            "M3 3l18 18M10.6 6.1A9.7 9.7 0 0 1 12 6c5 0 8.5 4.5 9.5 6-.5.8-1.6 2.3-3.2 3.6M6.3 7.6C4.5 8.9 3.2 10.7 2.5 12c1 1.5 4.5 6 9.5 6 1.5 0 2.8-.4 4-1",
            "M9.9 9.9a3 3 0 0 0 4.2 4.2",
        )
    }

    // 온보딩 권한 단계 (lucide check · footprints · bell)
    val Check: ImageVector by lazy {
        lineIcon("Check", "M20 6 9 17l-5-5")
    }
    val Footprints: ImageVector by lazy {
        lineIcon(
            "Footprints",
            "M4 16v-2.38C4 11.5 2.97 10.5 3 8c.03-2.72 1.49-6 4.5-6C9.37 2 10 3.8 10 5.5c0 3.11-2 5.66-2 8.68V16a2 2 0 1 1-4 0",
            "M20 20v-2.38c0-2.12 1.03-3.12 1-5.62-.03-2.72-1.49-6-4.5-6C14.63 6 14 7.8 14 9.5c0 3.11 2 5.66 2 8.68V20a2 2 0 1 0 4 0",
            "M16 17h4M4 13h4",
        )
    }
    val Bell: ImageVector by lazy {
        lineIcon(
            "Bell",
            "M10.27 21a2 2 0 0 0 3.46 0",
            "M3.26 15.33A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.67C19.41 13.96 18 12.5 18 8A6 6 0 0 0 6 8c0 4.5-1.41 5.96-2.74 7.33",
        )
    }
}

private const val HEART_PATH = "M12 20s-7.5-4.6-7.5-10A4.3 4.3 0 0 1 12 7.4 4.3 4.3 0 0 1 19.5 10c0 5.4-7.5 10-7.5 10z"

private const val VIEWPORT = 24f
private const val STROKE_WIDTH = 2f
private const val BOLD_STROKE_WIDTH = 3f

// SVG <circle>을 path로 바꾼 것: 왼쪽 끝에서 시작해 반원 두 개로 한 바퀴
private fun circle(cx: Float, cy: Float, r: Float): String =
    "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0"

private fun lineIcon(name: String, vararg paths: String, filled: Boolean = false, strokeWidth: Float = STROKE_WIDTH): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = VIEWPORT.dp,
        defaultHeight = VIEWPORT.dp,
        viewportWidth = VIEWPORT,
        viewportHeight = VIEWPORT,
    ).apply {
        paths.forEach { d ->
            addPath(
                pathData = addPathNodes(d),
                fill = if (filled) SolidColor(Color.Black) else null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = strokeWidth,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()

// 겹친 모양은 구멍이 된다 (짝홀 규칙)
private fun filledIcon(name: String, pathData: String): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = VIEWPORT.dp,
        defaultHeight = VIEWPORT.dp,
        viewportWidth = VIEWPORT,
        viewportHeight = VIEWPORT,
    ).apply {
        addPath(
            pathData = addPathNodes(pathData),
            pathFillType = PathFillType.EvenOdd,
            fill = SolidColor(Color.Black),
        )
    }.build()
