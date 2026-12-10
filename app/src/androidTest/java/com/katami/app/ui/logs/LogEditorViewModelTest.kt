package com.katami.app.ui.logs

import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.katami.app.data.audio.VoicePlayer
import com.katami.app.data.audio.VoiceRecorder
import com.katami.app.data.audio.VoiceStorage
import com.katami.app.data.local.AppDatabase
import com.katami.app.data.repository.LogRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LogEditorViewModelTest {
    @Test
    fun microphoneDenialLeavesTextDraftEditable() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            instrumentation.runOnMainSync {
                val model = LogEditorViewModel(
                    LogRepository(database.logs()),
                    VoiceStorage(context),
                    VoiceRecorder(context),
                    VoicePlayer(context),
                    SavedStateHandle(),
                    nodeId = 1
                )
                model.save()
                assertEquals(LogEditorError.EMPTY, model.state.value.error)

                model.setText("Семейная история")
                model.microphoneResult(false)

                assertEquals("Семейная история", model.state.value.text)
                assertEquals(LogEditorError.MICROPHONE, model.state.value.error)
                assertFalse(model.state.value.recording)
                assertTrue(model.state.value.canEdit)
            }
        } finally {
            database.close()
        }
    }
}
