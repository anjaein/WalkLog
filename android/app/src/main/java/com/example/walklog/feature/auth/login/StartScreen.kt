package com.example.walklog.feature.auth.login

import androidx.annotation.StringRes
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walklog.R
import com.example.walklog.domain.GeoPoint
import com.example.walklog.feature.mypage.MyPageSnackbarHost
import com.example.walklog.ui.components.PillButton
import com.example.walklog.ui.components.PillStyle
import com.example.walklog.ui.components.RouteLine
import com.example.walklog.ui.theme.OnboardingLoginDimensions
import com.example.walklog.ui.theme.WalkLogColors
import com.example.walklog.ui.theme.WalkLogTheme
import kotlinx.coroutines.delay

@Composable
fun StartRoute(
    onEmail: () -> Unit,
    onSignedIn: (AfterSignIn) -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
    viewModel: StartViewModel = viewModel(factory = StartViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val context = LocalContext.current
    // 계정을 고른 뒤 Firebase 로그인 · 프로필 확인 중에 나가면 로그인만 된 채 남을 수 있어 그동안 뒤로 가기를 막는다
    BackHandler(enabled = uiState.busy) {}
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is LoginEvent.SignedIn -> onSignedIn(event.next)
                is LoginEvent.Message -> snackbar.showSnackbar(resources.getString(event.messageRes))
            }
        }
    }
    StartScreen(
        uiState = uiState,
        snackbar = snackbar,
        onGoogle = { viewModel.signInWithGoogle(context) },
        onEmail = onEmail,
        onTerms = onOpenTerms,
        onPrivacy = onOpenPrivacy,
    )
}

@Composable
fun StartScreen(
    uiState: StartUiState,
    snackbar: SnackbarHostState,
    onGoogle: () -> Unit,
    onEmail: () -> Unit,
    onTerms: () -> Unit,
    onPrivacy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = WalkLogTheme.spacing
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(WalkLogTheme.colors.background),
    ) {
        Column(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(horizontal = spacing.gutter)
                    .padding(top = OnboardingLoginDimensions.startTop),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                OnboardingHeading(
                    eyebrow = stringResource(R.string.onboarding_start_eyebrow),
                    title = stringResource(R.string.onboarding_start_title),
                    body = stringResource(R.string.onboarding_start_body),
                )
                Spacer(Modifier.height(spacing.s24 + spacing.s4))
                PillButton(
                    text = stringResource(R.string.link_google_login),
                    onClick = onGoogle,
                    enabled = !uiState.busy,
                    leadingPainter = painterResource(R.drawable.ic_google_logo),
                    tintLeadingPainter = false,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(spacing.s8 + spacing.s2))
                PillButton(
                    text = stringResource(R.string.link_email_login),
                    onClick = onEmail,
                    enabled = !uiState.busy,
                    style = PillStyle.OUTLINE,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(spacing.s12))
                // 로그인 중에 약관 화면이 위에 올라오면 로그인이 끝나도 다음 단계 이동이 버려진다(fromTop)
                TermsLine(
                    onTerms = { if (!uiState.busy) onTerms() },
                    onPrivacy = { if (!uiState.busy) onPrivacy() },
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds(),
            ) {
                LoginDeck(Modifier.padding(top = spacing.s32))
            }
        }
        MyPageSnackbarHost(
            snackbar,
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = spacing.s24),
        )
    }
}

@Composable
private fun TermsLine(onTerms: () -> Unit, onPrivacy: () -> Unit) {
    val colors = WalkLogTheme.colors
    val terms = stringResource(R.string.onboarding_terms_link)
    val privacy = stringResource(R.string.onboarding_privacy_link)
    val sentence = stringResource(R.string.onboarding_terms_line, terms, privacy)
    val linkStyles = TextLinkStyles(SpanStyle(color = colors.inkSecondary, textDecoration = TextDecoration.Underline))
    val text = buildAnnotatedString {
        var cursor = 0
        listOf(terms to onTerms, privacy to onPrivacy).forEach { (link, onClick) ->
            val start = sentence.indexOf(link, cursor)
            if (start < 0) return@forEach
            append(sentence.substring(cursor, start))
            withLink(LinkAnnotation.Clickable(link, linkStyles) { onClick() }) { append(link) }
            cursor = start + link.length
        }
        append(sentence.substring(cursor))
    }
    Text(text, style = WalkLogTheme.typography.caption, color = colors.inkTertiary, textAlign = TextAlign.Center)
}

/** ① 아래에 흩어진 로그 카드 장식(피그마 791:5051). 사진 자리는 색 판으로 단순화했다. */
@Immutable
private data class DeckCard(
    @param:StringRes val titleRes: Int,
    @param:StringRes val areaRes: Int,
    val date: String,
    val route: List<GeoPoint>,
    val plate: (WalkLogColors) -> Color,
    val onPlate: (WalkLogColors) -> Color,
    val print: (WalkLogColors) -> Color,
    val outlined: Boolean = false,
)

// 0..1 칸 좌표로 적은 길 모양을 지도 좌표로 바꾼다. 카드에 맞춰 늘려 그리므로 실제 위치는 상관없다
private fun shape(vararg xy: Float): List<GeoPoint> =
    xy.toList().chunked(2).map { (x, y) -> GeoPoint(DECK_ORIGIN_LAT - y * DECK_SPAN, DECK_ORIGIN_LNG + x * DECK_SPAN * 2) }

private const val DECK_ORIGIN_LAT = 37.55
private const val DECK_ORIGIN_LNG = 126.90
private const val DECK_SPAN = 0.01

// 아래에 깔리는 카드부터. 위치는 OnboardingLoginDimensions.deckCardPositions 와 같은 순서다
private val DeckCards = listOf(
    DeckCard(
        R.string.onboarding_deck_sangsu, R.string.onboarding_area_sangsu, "10 21",
        shape(0f, .7f, .2f, .3f, .35f, .6f, .55f, .2f, .75f, .5f, 1f, .1f),
        plate = { it.surface }, onPlate = { it.ink }, print = { it.mapPark }, outlined = true,
    ),
    DeckCard(
        R.string.onboarding_deck_gyeongui, R.string.onboarding_area_yeonnam, "10 14",
        shape(0f, .9f, .3f, .6f, .5f, .65f, .7f, .3f, 1f, 0f),
        plate = { it.cobalt }, onPlate = { it.onDark }, print = { it.pocketLime },
    ),
    DeckCard(
        R.string.onboarding_deck_yeonnam, R.string.onboarding_area_yeonnam, "11 12",
        shape(0f, .5f, .15f, .2f, .3f, .6f, .5f, .3f, .65f, .7f, .85f, .2f, 1f, .5f),
        plate = { it.lemon }, onPlate = { it.ink }, print = { it.mapWater },
    ),
    DeckCard(
        R.string.onboarding_deck_seongmi, R.string.onboarding_area_seongsan, "11 02",
        shape(0f, .3f, .25f, .8f, .5f, .5f, .75f, .9f, 1f, .4f),
        plate = { it.mint }, onPlate = { it.ink }, print = { it.pocketApricot },
    ),
    DeckCard(
        R.string.onboarding_deck_mangwon, R.string.onboarding_area_mangwon, "11 18",
        shape(0f, .8f, .2f, .5f, .45f, .6f, .7f, .3f, 1f, .35f),
        plate = { it.tomato }, onPlate = { it.ink }, print = { it.pocketSky },
    ),
)

@Composable
private fun LoginDeck(modifier: Modifier = Modifier) {
    // 뒤로 가기로 돌아왔을 때 카드를 다시 돌리지 않는다
    var dealt by rememberSaveable { mutableStateOf(false) }
    val startDealt = remember { dealt }
    LaunchedEffect(Unit) { dealt = true }
    Box(
        modifier = modifier
            .wrapContentSize(Alignment.TopCenter, unbounded = true)
            .requiredSize(OnboardingLoginDimensions.deckWidth, OnboardingLoginDimensions.deckHeight)
            .clearAndSetSemantics { },
    ) {
        DeckCards.forEachIndexed { index, card ->
            DeckCardView(card, index, startDealt)
        }
    }
}

@Composable
private fun DeckCardView(card: DeckCard, index: Int, startDealt: Boolean) {
    val colors = WalkLogTheme.colors
    val spacing = WalkLogTheme.spacing
    val sizes = WalkLogTheme.sizes
    val motion = WalkLogTheme.motion
    val dims = OnboardingLoginDimensions
    val position = dims.deckCardPositions[index]
    val progress = remember { Animatable(if (startDealt) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (progress.value < 1f) {
            delay((dims.DECK_DEAL_DELAY_MILLIS + index * dims.DECK_DEAL_STEP_MILLIS).toLong())
            progress.animateTo(1f, tween(dims.DECK_DEAL_MILLIS, easing = motion.easeOut))
        }
    }
    val onPlate = card.onPlate(colors)
    Box(
        modifier = Modifier
            .offset(position.x, position.y)
            .size(dims.deckCardWidth, dims.deckCardHeight)
            .graphicsLayer {
                val left = 1f - progress.value
                alpha = progress.value
                translationY = left * dims.deckDealOffset.toPx()
                rotationZ = position.rotation * (1f + left)
            }
            .clip(WalkLogTheme.shapes.widget)
            .background(card.plate(colors))
            .then(if (card.outlined) Modifier.border(sizes.hairline, colors.hairline, WalkLogTheme.shapes.widget) else Modifier),
    ) {
        Column(Modifier.padding(start = spacing.s16, top = spacing.s16 + spacing.s2)) {
            Text(
                stringResource(card.titleRes),
                style = WalkLogTheme.typography.labelBold,
                color = colors.background,
                maxLines = 1,
                modifier = Modifier
                    .clip(dims.deckLabelShape)
                    .background(colors.ink)
                    .padding(horizontal = spacing.s8 + spacing.s2, vertical = spacing.s6),
            )
            Spacer(Modifier.height(spacing.s12))
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.s6)) {
                Text(stringResource(R.string.onboarding_deck_year), style = WalkLogTheme.typography.numberMeta, color = onPlate, modifier = Modifier.alignByBaseline())
                Text(card.date, style = WalkLogTheme.typography.dotStamp, color = onPlate, modifier = Modifier.alignByBaseline())
                Text(
                    stringResource(R.string.onboarding_deck_area, stringResource(card.areaRes)),
                    style = WalkLogTheme.typography.caption,
                    color = onPlate,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
        RouteLine(
            points = card.route,
            color = onPlate,
            strokeWidth = sizes.routeStrokeBold,
            showEnds = false,
            modifier = Modifier
                .offset(spacing.s16, dims.deckCourseTop)
                .size(dims.deckCourseWidth, dims.deckCourseHeight),
        )
        Box(
            modifier = Modifier
                .offset(dims.deckPrintLeft, dims.deckPrintTop)
                .size(dims.deckPrintWidth, dims.deckPrintHeight)
                .graphicsLayer { rotationZ = dims.DECK_PRINT_ROTATION }
                .background(colors.surface, dims.deckPrintShape)
                .border(sizes.hairline, colors.hairline, dims.deckPrintShape)
                .padding(
                    start = dims.deckPrintInset,
                    top = dims.deckPrintInset,
                    end = dims.deckPrintInset,
                    bottom = dims.deckPrintBottomInset,
                ),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(card.print(colors)),
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 874, widthDp = 402)
@Composable
private fun StartScreenPreview() {
    WalkLogTheme {
        StartScreen(StartUiState(), remember { SnackbarHostState() }, {}, {}, {}, {})
    }
}
