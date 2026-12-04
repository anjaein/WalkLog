package com.example.walklog.feature.discover.detail

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.example.walklog.data.model.LogPhoto
import com.example.walklog.data.model.Visibility

/**
 * 로그 상세 한 화면에 그릴 값. 좋아요 · 저장 수와 공개 범위는 아직 서버에 반영 중인 내 누름까지 얹은 값이다.
 * authorHandle · authorPhotoUrl 은 작성자 프로필을 아직 못 받았거나 아이디가 비면 null 이다. handle 은 '@'까지 붙인 글자다.
 */
@Immutable
data class LogDetailUi(
    val logId: String,
    val authorId: String,
    val isMine: Boolean,
    val title: String,
    val text: String,
    val place: String,
    val date: LogDateParts,
    val minutes: Int,
    val distanceText: String,
    val photos: List<LogPhoto>,
    val course: CourseDrawing,
    val visibility: Visibility,
    val likeCount: Int,
    val saveCount: Int,
    val authorHandle: String?,
    val authorPhotoUrl: String?,
) {
    val heroUrl: String? get() = photos.firstOrNull()?.url
}

sealed interface LogDetailContent {
    data object Loading : LogDetailContent

    /** 지워졌거나, 남의 나만 보기 로그라 볼 수 없다. 읽기 권한이 막혔거나 없다는 오류로 끝난 것도 여기로 온다. */
    data object NotFound : LogDetailContent

    /** 권한 말고 다른 이유로 못 불러왔다. 다시 시도할 수 있다. isNetwork 면 인터넷 연결 안내를 띄운다. */
    data class Failed(val isNetwork: Boolean) : LogDetailContent

    data class Loaded(val detail: LogDetailUi) : LogDetailContent
}

/**
 * viewerStartIndex 가 null 이 아니면 그 번호의 사진부터 사진 보기를 연다(LogPhotoViewer).
 * menuOpen 이면 내 로그 메뉴(LogMenu)를 연다.
 */
@Immutable
data class LogDetailUiState(
    val content: LogDetailContent = LogDetailContent.Loading,
    val isLiked: Boolean = false,
    val isSaved: Boolean = false,
    val viewerStartIndex: Int? = null,
    val menuOpen: Boolean = false,
    val visibilityUpdating: Boolean = false,
    val deleting: Boolean = false,
) {
    val detail: LogDetailUi? get() = (content as? LogDetailContent.Loaded)?.detail
}

/** 한 번만 처리할 일. 화면이 받아서 토스트를 띄우거나 화면을 닫는다. */
sealed interface LogDetailEvent {
    /** afterMenuClose 면 메뉴가 닫힌 뒤에만 오고, 화면은 메뉴가 닫히며 사라질 때까지 기다렸다가 띄운다(그사이 다시 열면 또 기다린다). */
    data class ShowMessage(@param:StringRes val messageRes: Int, val afterMenuClose: Boolean = false) : LogDetailEvent

    /** 로그인하지 않은 채 좋아요 · 저장을 눌렀다. 화면은 로그인 안내 창을 띄운다. */
    data object LoginRequired : LogDetailEvent

    /** 삭제가 끝났다. 화면은 onDeleted 로 상세를 닫는다. */
    data object Deleted : LogDetailEvent
}
