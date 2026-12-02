package com.example.walklog.feature.discover

import com.example.walklog.data.model.User
import com.example.walklog.data.user.UserRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

// 작성자 한 명의 프로필을 못 불러와도 피드는 보여 주고, 그 카드의 아이디만 비운다
internal fun UserRepository.observeAuthors(ids: Set<String>): Flow<Map<String, User?>> {
    if (ids.isEmpty()) return flowOf(emptyMap())
    val perAuthor = ids.map { id ->
        observeUser(id)
            .map { id to it }
            .catch { e ->
                if (e !is Exception) throw e
                emit(id to null)
            }
    }
    return combine(perAuthor) { it.toMap() }
}
