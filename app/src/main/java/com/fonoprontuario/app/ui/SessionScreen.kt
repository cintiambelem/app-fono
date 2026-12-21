package com.fonoprontuario.app.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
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
import java.time.LocalDateTime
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
                    Icon(Icons.Outlined.Edit, stringResource(R.string.reschedule_or_edit))
                }
                IconButton(onClick = { confirmingDelete = true }) {
                    Icon(Icons.Outlined.Delete, stringResource(R.string.delete_session))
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
                .padding(horizontal = Spacing.medium)
                .padding(bottom = Spacing.large),
            verticalArrangement = Arrangement.spacedBy(Spacing.small),
        ) {
            PatientLink(
                name = current.patientName,
                rescheduledFrom = current.session.rescheduledFrom,
                onClick = { onOpenPatient(current.session.patientId) },
            )
            StatusSection(current.session, viewModel::changeStatus)
            PaymentSection(current.session, viewModel::markPaid, viewModel::clearPayment)
            SectionTitle(R.string.evolution)
            FormField(
                value = viewModel.evolution.orEmpty(),
                onValueChange = viewModel::changeEvolution,
                label = R.string.evolution_notes,
                capitalization = KeyboardCapitalization.Sentences,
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
            destructive = true,
            onDismiss = { confirmingDelete = false },
        )
    }
}

@Composable
private fun PatientLink(name: String, rescheduledFrom: LocalDateTime?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.headlineSmall)
            if (rescheduledFrom != null) {
                Text(
                    stringResource(R.string.rescheduled_from, rescheduledFrom.formattedDateTime()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusSection(session: Session, onChange: (SessionStatus) -> Unit) {
    SectionTitle(R.string.status)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
        SessionStatus.entries.forEach { status ->
            val selected = session.status == status
            FilterChip(
                selected = selected,
                onClick = { onChange(status) },
                label = { Text(stringResource(status.labelRes)) },
                leadingIcon = if (selected) {
                    { Icon(Icons.Filled.Check, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
                } else {
                    null
                },
                enabled = !session.isPaid || status.billable,
            )
        }
    }
    if (session.isPaid) {
        Text(
            stringResource(R.string.status_locked),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PaymentSection(session: Session, onPaid: (LocalDate) -> Unit, onClear: () -> Unit) {
    var pickingDate by remember { mutableStateOf(false) }
    val paidOn = session.paidOn
    SectionTitle(R.string.payment)
    HighlightCard {
        Text(formatCents(session.priceCents), style = MaterialTheme.typography.headlineSmall)
        when {
            paidOn != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    stringResource(R.string.paid_on, paidOn.formatted()),
                    Modifier.weight(1f).padding(start = Spacing.small),
                )
                TextButton(onClick = onClear) { Text(stringResource(R.string.remove_payment)) }
            }
            session.status.billable -> ActionButton(
                R.string.register_payment,
                rememberVectorPainter(Icons.Filled.Check),
                onClick = { pickingDate = true },
                modifier = Modifier.fillMaxWidth().padding(top = Spacing.medium),
            )
            else -> Text(
                stringResource(R.string.payment_unavailable),
                Modifier.padding(top = Spacing.extraSmall),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
        ActionButton(
            R.string.take_photo,
            painterResource(R.drawable.ic_camera),
            onClick = {
                val file = File(context.cacheDir, "camera").apply { mkdirs() }.resolve("${UUID.randomUUID()}.jpg")
                cameraFilePath = file.path
                try {
                    takePicture.launch(sharedUri(context, file))
                } catch (_: ActivityNotFoundException) {
                    cameraFilePath = null
                }
            },
            modifier = Modifier.weight(1f),
            emphasis = ButtonEmphasis.TONAL,
        )
        ActionButton(
            R.string.choose_photo,
            painterResource(R.drawable.ic_photo),
            onClick = {
                pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            modifier = Modifier.weight(1f),
            emphasis = ButtonEmphasis.OUTLINED,
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.small)) {
        if (viewModel.isRecording) {
            ActionButton(
                R.string.stop_recording,
                painterResource(R.drawable.ic_stop),
                onClick = viewModel::stopRecording,
                modifier = Modifier.weight(1f),
            )
        } else {
            ActionButton(
                R.string.record_audio,
                painterResource(R.drawable.ic_mic),
                onClick = { requestMicrophone.launch(Manifest.permission.RECORD_AUDIO) },
                modifier = Modifier.weight(1f),
                emphasis = ButtonEmphasis.TONAL,
            )
        }
        ActionButton(
            R.string.choose_audio,
            painterResource(R.drawable.ic_audio_file),
            onClick = { pickAudio.launch("audio/*") },
            modifier = Modifier.weight(1f),
            emphasis = ButtonEmphasis.OUTLINED,
        )
    }

    attachments.forEach { attachment ->
        AttachmentRow(
            attachment = attachment,
            file = viewModel.fileOf(attachment),
            isPlaying = viewModel.playingId == attachment.id,
            onOpen = {
                when (attachment.type) {
                    AttachmentType.PHOTO -> openPhoto(context, viewModel.fileOf(attachment))
                    AttachmentType.AUDIO -> viewModel.togglePlaying(attachment)
                }
            },
            onDelete = { attachmentToDelete = attachment },
        )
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
            destructive = true,
            onDismiss = { attachmentToDelete = null },
        )
    }
}

@Composable
private fun AttachmentRow(
    attachment: Attachment,
    file: File,
    isPlaying: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val createdAt = attachment.createdAt.formattedDateTime()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = 72.dp)
                .clickable(role = Role.Button, onClick = onOpen),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            when (attachment.type) {
                AttachmentType.PHOTO -> {
                    AsyncImage(
                        model = file,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    )
                    Text(stringResource(R.string.photo_taken_at, createdAt), Modifier.weight(1f))
                }
                AttachmentType.AUDIO -> {
                    Box(
                        Modifier
                            .size(64.dp)
                            .background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.small),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (isPlaying) {
                                painterResource(R.drawable.ic_stop)
                            } else {
                                rememberVectorPainter(Icons.Filled.PlayArrow)
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                    Text(
                        stringResource(if (isPlaying) R.string.stop_audio else R.string.play_audio, createdAt),
                        Modifier.weight(1f),
                    )
                }
            }
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Outlined.Delete, stringResource(R.string.delete_attachment))
        }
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
