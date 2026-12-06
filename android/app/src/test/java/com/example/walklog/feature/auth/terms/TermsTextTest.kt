package com.example.walklog.feature.auth.terms

import com.example.walklog.feature.auth.terms.TermsBlock.Heading
import com.example.walklog.feature.auth.terms.TermsBlock.Paragraph
import com.example.walklog.feature.auth.terms.TermsBlock.Subheading
import org.junit.Assert.assertEquals
import org.junit.Test

class TermsTextTest {
    @Test
    fun headingLinesStartWithHashAndParagraphsSplitOnBlankLines() {
        val raw = "머리말\n\n# 제1조 (목적)\n첫째 줄\n둘째 줄\n\n셋째 문단\n"
        assertEquals(
            listOf(Paragraph("머리말"), Heading("제1조 (목적)"), Paragraph("첫째 줄\n둘째 줄"), Paragraph("셋째 문단")),
            parseTermsText(raw),
        )
    }

    @Test
    fun windowsLineEndingsAndExtraBlankLinesLeaveNoEmptyBlocks() {
        val raw = "\r\n\r\n# 부칙\r\n시행합니다.\r\n\r\n\r\n"
        assertEquals(listOf(Heading("부칙"), Paragraph("시행합니다.")), parseTermsText(raw))
    }

    @Test
    fun hashWithoutSpaceIsBodyText() {
        assertEquals(listOf(Paragraph("#태그")), parseTermsText("#태그"))
    }

    @Test
    fun doubleHashLinesAreSubheadingsNotHeadings() {
        val raw = "# 1. 처리하는 개인정보\n## 계정\n- 이메일\n\n## 프로필\n- 닉네임"
        assertEquals(
            listOf(Heading("1. 처리하는 개인정보"), Subheading("계정"), Paragraph("- 이메일"), Subheading("프로필"), Paragraph("- 닉네임")),
            parseTermsText(raw),
        )
    }
}
