package com.fonoprontuario.app.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.fonoprontuario.app.AppContainer
import com.fonoprontuario.app.R
import com.fonoprontuario.app.domain.Attachment
import com.fonoprontuario.app.domain.AttachmentType
import com.fonoprontuario.app.domain.Session
import com.fonoprontuario.app.domain.SessionStatus
import com.fonoprontuario.app.domain.formatCents
import com.fonoprontuario.app.domain.formatted
import com.fonoprontuario.app.domain.formattedDateTime
import com.fonoprontuario.app.media.AudioPlayer
import com.fonoprontuario.app.media.AudioRecorder
import java.io.File
import java.time.LocalDate
import java.util.UUID

@Composable
fun SessionScreen(
    container: AppContainer,
    sessionId: Long,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onOpenPatient: (Long) -> Unit,
) {
    val appContext = LocalContext.current.applicationContext
    val viewModel = viewModel {
        SessionViewModel(
            sessionId = sessionId,
            sessionRepository = container.sessionRepository,
            attachmentStore = container.attachmentStore,
            recorder = AudioRecorder(appContext),
            player = AudioPlayer(),
            applicationScope = container.applicationScope,
        )
    }
    val item by viewModel.item.collectAsStateWithLifecycle()
    val attachments by viewModel.attachments.collectAsStateWithLifecycle()
    var confirmingDelete by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }

    viewModel.error?.let { error ->
        val message = stringResource(error)
        LaunchedEffect(error) {
            snackbar.showSnackbar(message)
            viewModel.dismissError()
        }
    }

    Scaffold(
        topBar = {
            FonoTopBar(item?.session?.startsAt?.formattedDateTime().orEmpty(), onBack) {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, stringResource(R.string.reschedule_or_edit))
                }
                IconButton(onClick = { confirmingDelete = true }) {
                    Icon(Icons.Filled.Delete, stringResource(R.string.delete_session))
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val current = item ?: return@Scaffold
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextButton(onClick = { onOpenPatient(current.session.patientId) }) {
                Text(current.patientName, style = MaterialTheme.typography.titleLarge)
            }
            current.session.rescheduledFrom?.let {
                Text(stringResource(R.string.rescheduled_from, it.formattedDateTime()))
            }
            StatusSection(current.session, viewModel::changeStatus)
            PaymentSection(current.session, viewModel::markPaid, viewModel::clearPayment)
            FormField(
                value = viewModel.evolution.orEmpty(),
                onValueChange = viewModel::changeEvolution,
                label = R.string.evolution,
                singleLine = false,
                enabled = viewModel.evolution != null,
            )
            AttachmentSection(viewModel, attachments)
        }
    }

    if (confirmingDelete) {
        ConfirmDialog(
            title = stringResource(R.string.delete_session),
            text = stringResource(R.string.delete_session_warning),
            confirmLabel = R.string.delete,
            onConfirm = {
                confirmingDelete = false
                viewModel.delete(onBack)
            },
            onDismiss = { confirmingDelete = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusSection(session: Session, onChange: (SessionStatus) -> Unit) {
    SectionTitle(R.string.status)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SessionStatus.entries.forEach { status ->
            FilterChip(
                selected = session.status == status,
                onClick = { onChange(status) },
                label = { Text(stringResource(status.labelRes)) },
                enabled = !session.isPaid || status.billable,
            )
        }
    }
}

@Composable
private fun PaymentSection(session: Session, onPaid: (LocalDate) -> Unit, onClear: () -> Unit) {
    var pickingDate by remember { mutableStateOf(false) }
    val paidOn = session.paidOn
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            LabelledValue(R.string.session_price, formatCents(session.priceCents))
            when {
                paidOn != null -> {
                    LabelledValue(R.string.payment_date, paidOn.formatted())
                    TextButton(onClick = onClear) { Text(stringResource(R.string.remove_payment)) }
                }
                session.status.billable -> Button(onClick = { pickingDate = true }) {
                    Text(stringResource(R.string.register_payment))
                }
                else -> Text(
                    stringResource(R.string.payment_unavailable),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
    if (pickingDate) {
        DateDialog(
            initial = LocalDate.now(),
            onSelect = {
                pickingDate = false
                onPaid(it)
            },
            onDismiss = { pickingDate = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AttachmentSection(viewModel: SessionViewModel, attachments: List<Attachment>) {
    val context = LocalContext.current
    var attachmentToDelete by remember { mutableStateOf<Attachment?>(null) }
    // Saved because the system may kill the app while the camera is open.
    var cameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }

    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { viewModel.importAttachment(AttachmentType.PHOTO, it) }
    }
    val pickAudio = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { viewModel.importAttachment(AttachmentType.AUDIO, it) }
    }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val file = cameraFilePath?.let(::File)
        cameraFilePath = null
        if (file != null) {
            if (taken) {
                viewModel.importAttachment(AttachmentType.PHOTO, Uri.fromFile(file), onFinished = { file.delete() })
            } else {
                file.delete()
            }
        }
    }
    val requestMicrophone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.startRecording()
    }

    // Android silences the microphone of apps in the background, so the recording ends there.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.stopRecording() }
    KeepScreenOn(viewModel.isRecording)

    SectionTitle(R.string.attachments_optional)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = {
                val file = File(context.cacheDir, "camera").apply { mkdirs() }.resolve("${UUID.randomUUID()}.jpg")
                cameraFilePath = file.path
                try {
                    takePicture.launch(sharedUri(context, file))
                } catch (_: ActivityNotFoundException) {
                    cameraFilePath = null
                }
            },
        ) { Text(stringResource(R.string.take_photo)) }
        OutlinedButton(
            onClick = {
                pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
        ) { Text(stringResource(R.string.choose_photo)) }
        if (viewModel.isRecording) {
            Button(onClick = viewModel::stopRecording) { Text(stringResource(R.string.stop_recording)) }
        } else {
            OutlinedButton(onClick = { requestMicrophone.launch(Manifest.permission.RECORD_AUDIO) }) {
                Text(stringResource(R.string.record_audio))
            }
        }
        OutlinedButton(onClick = { pickAudio.launch("audio/*") }) { Text(stringResource(R.string.choose_audio)) }
    }

    attachments.forEach { attachment ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                when (attachment.type) {
                    AttachmentType.PHOTO -> AsyncImage(
                        model = viewModel.fileOf(attachment),
                        contentDescription = stringResource(R.string.photo),
                        modifier = Modifier
                            .size(120.dp)
                            .clickable { openPhoto(context, viewModel.fileOf(attachment)) },
                    )
                    AttachmentType.AUDIO -> TextButton(onClick = { viewModel.togglePlaying(attachment) }) {
                        val label = if (viewModel.playingId == attachment.id) R.string.stop_audio else R.string.play_audio
                        Text(stringResource(label, attachment.createdAt.formattedDateTime()))
                    }
                }
            }
            IconButton(onClick = { attachmentToDelete = attachment }) {
                Icon(Icons.Filled.Delete, stringResource(R.string.delete_attachment))
            }
        }
    }

    attachmentToDelete?.let { attachment ->
        ConfirmDialog(
            title = stringResource(R.string.delete_attachment),
            text = stringResource(R.string.cannot_undo),
            confirmLabel = R.string.delete,
            onConfirm = {
                attachmentToDelete = null
                viewModel.deleteAttachment(attachment)
            },
            onDismiss = { attachmentToDelete = null },
        )
    }
}

@Composable
private fun KeepScreenOn(enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(enabled) {
        view.keepScreenOn = enabled
        onDispose { view.keepScreenOn = false }
    }
}

private fun sharedUri(context: Context, file: File): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.files", file)

private fun openPhoto(context: Context, file: File) {
    val view = Intent(Intent.ACTION_VIEW)
        .setDataAndType(sharedUri(context, file), "image/*")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(view)
    } catch (_: ActivityNotFoundException) {
        // The thumbnail stays visible when the device has no image viewer.
    }
}
