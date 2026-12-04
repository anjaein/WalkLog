package com.example.walklog.data.onboarding

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 끝낸 계정마다 SharedPreferences 에 true 하나를 둔다. */
class SharedPrefsOnboardingRepository(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : OnboardingRepository {
    private val appContext = context.applicationContext
    private val prefs by lazy { appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

    override suspend fun isFinished(uid: String): Boolean =
        withContext(ioDispatcher) { prefs.getBoolean(finishedKey(uid), false) }

    override fun markFinished(uid: String) {
        prefs.edit { putBoolean(finishedKey(uid), true) }
    }

    private fun finishedKey(uid: String) = "$KEY_FINISHED_PREFIX$uid"

    private companion object {
        const val PREFS_NAME = "onboarding"
        const val KEY_FINISHED_PREFIX = "finished_"
    }
}
