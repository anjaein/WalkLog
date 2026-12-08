package com.example.walklog.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.walklog.R

val Pretendard = FontFamily(
    Font(R.font.pretendard_medium, FontWeight.Medium),
    Font(R.font.pretendard_bold, FontWeight.Bold),
    Font(R.font.pretendard_extrabold, FontWeight.ExtraBold),
)

// 숫자 · 영문용 글꼴(Bricolage · Doto · Red Hat)에는 한글이 없다. 한글을 쓰면 Pretendard로 보이지 않으니 숫자 · 영문에만 쓴다.
// Doto는 영문 · 숫자 · 기본 문장부호만 남겨 용량을 줄였다.
val BricolageGrotesque = FontFamily(
    Font(R.font.bricolage_grotesque_bold, FontWeight.Bold),
    Font(R.font.bricolage_grotesque_extrabold, FontWeight.ExtraBold),
)

val Doto = FontFamily(
    Font(R.font.doto_bold, FontWeight.Bold),
    Font(R.font.doto_black, FontWeight.Black),
)

val RedHatDisplay = FontFamily(
    Font(R.font.red_hat_display_bold, FontWeight.Bold),
)

@Immutable
data class WalkLogTypography(
    val display: TextStyle,
    val title: TextStyle,
    val subhead: TextStyle,
    val body: TextStyle,
    val bodyBold: TextStyle,
    val label: TextStyle,
    val labelBold: TextStyle,
    val caption: TextStyle,
    val button: TextStyle,
    val buttonSmall: TextStyle,
    val numberBig: TextStyle,
    val numberStat: TextStyle,
    val numberMeta: TextStyle,
    val dotBig: TextStyle,
    val dotStat: TextStyle,
    val dotStamp: TextStyle,
    // 카드의 @아이디. dotStamp보다 굵고 자간을 좁혀 작은 크기에서도 읽히게 했다
    val dotHandle: TextStyle,
    // 화면에 쓸 때 대문자로 바꿔서 넣는다 (예: "AUTO TRACKING")
    val eyebrow: TextStyle,
    // 좋아요 버튼 옆 숫자처럼 버튼 안에 들어가는 숫자
    val numberAction: TextStyle,
    // 오늘의 로그(토마토) 거리 · 시간 숫자: 오늘(크게) · 어제(작게)와 오늘 숫자 옆 단위
    val numberHero: TextStyle,
    val numberMedium: TextStyle,
    val unitLarge: TextStyle,
    // 로그 남기기 ① 시간 고르기 휠의 시 숫자와 '시'
    val dotWheel: TextStyle,
    val wheelUnit: TextStyle,
    // 사진 칸 위 찍은 시각
    val dotTag: TextStyle,
    // 따라 걷는 중 남은 km
    val numberRemaining: TextStyle,
    // 따라 걷는 중 사진 카드 위 찍은 시각
    val dotStampLarge: TextStyle,
)

val DefaultWalkLogTypography = WalkLogTypography(
    display = TextStyle(
        fontFamily = Pretendard,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        letterSpacing = (-0.02).em,
    ),
    title = TextStyle(
        fontFamily = Pretendard,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.01).em,
    ),
    subhead = TextStyle(
        fontFamily = Pretendard,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.01).em,
    ),
    body = TextStyle(
        fontFamily = Pretendard,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyBold = TextStyle(
        fontFamily = Pretendard,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    label = TextStyle(
        fontFamily = Pretendard,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelBold = TextStyle(
        fontFamily = Pretendard,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    caption = TextStyle(
        fontFamily = Pretendard,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    button = TextStyle(
        fontFamily = Pretendard,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.01).em,
    ),
    buttonSmall = TextStyle(
        fontFamily = Pretendard,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.01).em,
    ),
    numberBig = TextStyle(
        fontFamily = BricolageGrotesque,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 34.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.03).em,
    ),
    numberStat = TextStyle(
        fontFamily = BricolageGrotesque,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.02).em,
    ),
    numberMeta = TextStyle(
        fontFamily = BricolageGrotesque,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 14.sp,
    ),
    dotBig = TextStyle(
        fontFamily = Doto,
        fontWeight = FontWeight.Black,
        fontSize = 32.sp,
        lineHeight = 36.sp,
    ),
    dotStat = TextStyle(
        fontFamily = Doto,
        fontWeight = FontWeight.Black,
        fontSize = 18.sp,
        lineHeight = 22.sp,
    ),
    dotStamp = TextStyle(
        fontFamily = Doto,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.12.em,
    ),
    dotHandle = TextStyle(
        fontFamily = Doto,
        fontWeight = FontWeight.Black,
        fontSize = 12.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.04.em,
    ),
    eyebrow = TextStyle(
        fontFamily = RedHatDisplay,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.18.em,
    ),
    numberAction = TextStyle(
        fontFamily = BricolageGrotesque,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.02).em,
    ),
    numberHero = TextStyle(
        fontFamily = BricolageGrotesque,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 38.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.03).em,
    ),
    numberMedium = TextStyle(
        fontFamily = BricolageGrotesque,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 22.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.03).em,
    ),
    unitLarge = TextStyle(
        fontFamily = Pretendard,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    dotWheel = TextStyle(
        fontFamily = Doto,
        fontWeight = FontWeight.Black,
        fontSize = 30.sp,
        lineHeight = 30.sp,
    ),
    wheelUnit = TextStyle(
        fontFamily = Pretendard,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
    ),
    dotTag = TextStyle(
        fontFamily = Doto,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.04.em,
    ),
    numberRemaining = TextStyle(
        fontFamily = BricolageGrotesque,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 32.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.03).em,
    ),
    dotStampLarge = TextStyle(
        fontFamily = Doto,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.06.em,
    ),
)

// Material 컴포넌트(TextField, Snackbar 등)가 쓰는 글자 스타일도 같은 값으로 맞춘다.
internal fun WalkLogTypography.toMaterialTypography() = Typography(
    displaySmall = display,
    headlineLarge = display,
    titleLarge = title,
    titleMedium = subhead,
    bodyLarge = body,
    bodyMedium = body,
    bodySmall = caption,
    labelLarge = labelBold,
    labelMedium = label,
    labelSmall = caption,
)
