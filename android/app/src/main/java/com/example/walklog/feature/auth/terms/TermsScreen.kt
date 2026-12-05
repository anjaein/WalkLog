package com.example.walklog.feature.auth.terms

import android.content.ActivityNotFoundException
import androidx.annotation.RawRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.tooling.preview.Preview
import com.example.walklog.R
import com.example.walklog.feature.mypage.ListHeader
import com.example.walklog.ui.theme.WalkLogTheme

enum class TermsDocument(@param:StringRes val titleRes: Int, @param:RawRes val textRes: Int) {
    TERMS_OF_SERVICE(R.string.screen_terms, R.raw.terms_of_service),
    PRIVACY_POLICY(R.string.screen_privacy, R.raw.privacy_policy),
}

@Composable
fun TermsScreen(
    document: TermsDocument,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val blocks = remember(document) {
        resources.openRawResource(document.textRes).bufferedReader().use { parseTermsText(it.readText()) }
    }
    TermsContent(stringResource(document.titleRes), blocks, onBack, modifier)
}

@Composable
private fun TermsContent(
    title: String,
    blocks: List<TermsBlock>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = WalkLogTheme.spacing
    val colors = WalkLogTheme.colors
    val linkStyles = TextLinkStyles(SpanStyle(color = colors.ink, textDecoration = TextDecoration.Underline))
    val uriHandler = LocalUriHandler.current
    val openUrl: (String) -> Unit = { url ->
        // 브라우저가 없는 기기에서는 열 앱이 없어 예외가 나므로 누름을 무시한다
        try {
            uriHandler.openUri(url)
        } catch (_: IllegalArgumentException) {
        } catch (_: ActivityNotFoundException) {
        }
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState()),
    ) {
        ListHeader(title, null, onBack)
        Column(
            Modifier
                .navigationBarsPadding()
                .padding(start = spacing.gutter, end = spacing.gutter, bottom = spacing.s32),
        ) {
            blocks.forEachIndexed { index, block ->
                when (block) {
                    is TermsBlock.Heading -> Text(
                        text = block.text,
                        style = WalkLogTheme.typography.subhead,
                        color = colors.ink,
                        modifier = Modifier
                            .padding(top = if (index == 0) spacing.s4 else spacing.s20, bottom = spacing.s8)
                            .semantics { heading() },
                    )
                    is TermsBlock.Subheading -> Text(
                        text = block.text,
                        style = WalkLogTheme.typography.labelBold,
                        color = colors.ink,
                        modifier = Modifier
                            .padding(top = spacing.s4, bottom = spacing.s4)
                            .semantics { heading() },
                    )
                    is TermsBlock.Paragraph -> Text(
                        text = withUrlLinks(block.text, linkStyles, openUrl),
                        style = WalkLogTheme.typography.body,
                        color = colors.inkSecondary,
                        modifier = Modifier.padding(bottom = spacing.s12),
                    )
                }
            }
        }
    }
}

private val UrlPattern = Regex("""https?://[^\s)]+""")

private fun withUrlLinks(text: String, styles: TextLinkStyles, onOpen: (String) -> Unit): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    UrlPattern.findAll(text).forEach { match ->
        append(text.substring(cursor, match.range.first))
        val url = match.value
        withLink(LinkAnnotation.Url(url, styles) { onOpen(url) }) { append(url) }
        cursor = match.range.last + 1
    }
    append(text.substring(cursor))
}

@Preview(showBackground = true, heightDp = 874, widthDp = 402)
@Composable
private fun TermsScreenPreview() {
    WalkLogTheme {
        TermsScreen(TermsDocument.PRIVACY_POLICY, onBack = {})
    }
}
