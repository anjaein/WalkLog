package com.example.walklog.recording

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.walklog.BuildConfig
import com.example.walklog.data.model.LogPhoto
import com.example.walklog.data.model.Visibility
import com.example.walklog.data.recording.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WalkRestorationTest {
    @Test fun draftCanBeReadByANewStoreAfterItsWriterIsGone() {
        assumeTrue(BuildConfig.USE_EMULATOR && InstrumentationRegistry.getArguments().getString("figmaFlow") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val key = "qa-draft-${System.currentTimeMillis()}"
        val expected = WalkDraft("session", "owner", 1000, 9000, .25f, .75f, "제목", "설명", "장소", Visibility.PRIVATE,
            listOf(DraftPhoto("photo", "content://qa/photo", LogPhoto("content://qa/photo", placedLat = 37.55, placedLng = 126.9, placedAt = 5000), false)))
        val store = WalkLocalStore(context)
        store.draft(key, expected)
        assertEquals("A new screen must read the latest queued draft", expected, store.draft(key))
        try {
            val deadline = System.currentTimeMillis() + 5000
            var restored: WalkDraft? = null
            while (restored == null && System.currentTimeMillis() < deadline) {
                Thread.sleep(50); restored = WalkLocalStore(context).draft(key)
            }
            assertEquals(expected, restored)
        } finally { store.draft(key, null) }
    }
}
