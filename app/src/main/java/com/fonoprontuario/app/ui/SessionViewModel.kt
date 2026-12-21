package com.fonoprontuario.app.ui

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fonoprontuario.app.R
import com.fonoprontuario.app.data.AttachmentStore
import com.fonoprontuario.app.data.SessionRepository
import com.fonoprontuario.app.domain.Attachment
import com.fonoprontuario.app.domain.AttachmentType
import com.fonoprontuario.app.domain.SessionStatus
import com.fonoprontuario.app.domain.SessionWithPatient
import com.fonoprontuario.app.media.AudioPlayer
import com.fonoprontuario.app.media.AudioRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.time.LocalDate

private const val AUTOSAVE_DELAY_MILLIS = 500L

class SessionViewModel(
    private val sessionId: Long,
    private val sessionRepository: SessionRepository,
    private val attachmentStore: AttachmentStore,
    private val recorder: AudioRecorder,
    private val player: AudioPlayer,
    private val applicationScope: CoroutineScope,
) : ViewModel() {
    val item: StateFlow<SessionWithPatient?> = sessionRepository.observe(sessionId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val attachments: StateFlow<List<Attachment>> = sessionRepository.observeAttachments(sessionId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Null until loaded, so the screen cannot overwrite the stored text with an empty draft. */
    var evolution by mutableStateOf<String?>(null)
        private set
    var isRecording by mutableStateOf(false)
        private set
    var playingId by mutableStateOf<Long?>(null)
        private set

    @get:StringRes
    var error by mutableStateOf<Int?>(null)
        private set

    private var autosave: Job? = null

    init {
        viewModelScope.launch { evolution = sessionRepository.observe(sessionId).first()?.session?.evolution }
    }

    fun changeEvolution(text: String) {
        evolution = text
        autosave?.cancel()
        autosave = viewModelScope.launch {
            delay(AUTOSAVE_DELAY_MILLIS)
            sessionRepository.updateEvolution(sessionId, text)
        }
    }

    fun changeStatus(status: SessionStatus) = launchInApp { sessionRepository.changeStatus(sessionId, status) }

    fun markPaid(paidOn: LocalDate) = launchInApp { sessionRepository.markPaid(listOf(sessionId), paidOn) }

    fun clearPayment() = launchInApp { sessionRepository.clearPayment(sessionId) }

    fun delete(onDeleted: () -> Unit) {
        stopPlaying()
        if (isRecording) {
            isRecording = false
            recorder.stop()?.delete()
        }
        viewModelScope.launch {
            sessionRepository.delete(sessionId)
            onDeleted()
        }
    }

    fun importAttachment(type: AttachmentType, source: Uri, onFinished: () -> Unit = {}) = launchInApp {
        try {
            sessionRepository.importAttachment(sessionId, type, source)
        } catch (_: IOException) {
            error = R.string.attachment_failed
        } catch (_: SecurityException) {
            error = R.string.attachment_failed
        } finally {
            onFinished()
        }
    }

    fun deleteAttachment(attachment: Attachment) {
        if (playingId == attachment.id) stopPlaying()
        launchInApp { sessionRepository.deleteAttachment(attachment) }
    }

    fun startRecording() {
        stopPlaying()
        try {
            recorder.start(attachmentStore.newFile("m4a"))
            isRecording = true
        } catch (_: IOException) {
            error = R.string.recording_failed
        }
    }

    fun stopRecording() {
        if (!isRecording) return
        isRecording = false
        val recording = recorder.stop()
        if (recording == null) {
            error = R.string.recording_failed
        } else {
            launchInApp { sessionRepository.addRecording(sessionId, recording) }
        }
    }

    fun togglePlaying(attachment: Attachment) {
        if (playingId == attachment.id) return stopPlaying()
        try {
            player.play(fileOf(attachment), onFinished = { playingId = null })
            playingId = attachment.id
        } catch (_: IOException) {
            playingId = null
            error = R.string.playback_failed
        }
    }

    fun fileOf(attachment: Attachment): File = attachmentStore.fileFor(attachment.fileName)

    fun dismissError() {
        error = null
    }

    override fun onCleared() {
        stopRecording()
        player.stop()
        val pendingText = evolution
        if (autosave?.isCompleted == false || autosave?.isCancelled == true) {
            if (pendingText != null) launchInApp { sessionRepository.updateEvolution(sessionId, pendingText) }
        }
    }

    private fun stopPlaying() {
        player.stop()
        playingId = null
    }

    /** Record changes must complete even if the user leaves the screen right away. */
    private fun launchInApp(block: suspend () -> Unit) {
        applicationScope.launch { block() }
    }
}
