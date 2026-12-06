package com.example.walklog.feature.auth.terms

/** res/raw 약관 본문의 한 덩어리. */
internal sealed interface TermsBlock {
    data class Heading(val text: String) : TermsBlock
    data class Subheading(val text: String) : TermsBlock
    data class Paragraph(val text: String) : TermsBlock
}

private const val HEADING_MARK = "# "
private const val SUBHEADING_MARK = "## "

/**
 * 약관 본문 글자를 덩어리로 나눈다. '# '로 시작하는 줄은 조항 제목, '## '로 시작하는 줄은 조항 안의 소제목이고,
 * 빈 줄 사이의 나머지 줄은 줄바꿈을 살린 문단 하나가 된다.
 */
internal fun parseTermsText(raw: String): List<TermsBlock> {
    val blocks = mutableListOf<TermsBlock>()
    val paragraph = mutableListOf<String>()
    fun flush() {
        if (paragraph.isEmpty()) return
        blocks += TermsBlock.Paragraph(paragraph.joinToString("\n"))
        paragraph.clear()
    }
    raw.lineSequence().map(String::trimEnd).forEach { line ->
        when {
            line.isBlank() -> flush()
            line.startsWith(SUBHEADING_MARK) -> {
                flush()
                blocks += TermsBlock.Subheading(line.removePrefix(SUBHEADING_MARK).trim())
            }
            line.startsWith(HEADING_MARK) -> {
                flush()
                blocks += TermsBlock.Heading(line.removePrefix(HEADING_MARK).trim())
            }
            else -> paragraph += line
        }
    }
    flush()
    return blocks
}
