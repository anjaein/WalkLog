package com.example.walklog.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle

/** 문장 속 숫자만 [numberStyle]로 바꾼다 (프로토타입 map.js numb(): 숫자만 Bricolage · 먹색). */
internal fun String.withStyledNumbers(numberStyle: SpanStyle): AnnotatedString = buildAnnotatedString {
    val text = this@withStyledNumbers
    var last = 0
    NUMBER.findAll(text).forEach { match ->
        append(text.substring(last, match.range.first))
        withStyle(numberStyle) { append(match.value) }
        last = match.range.last + 1
    }
    append(text.substring(last))
}

private val NUMBER = Regex("""\d+(?:\.\d+)?""")
