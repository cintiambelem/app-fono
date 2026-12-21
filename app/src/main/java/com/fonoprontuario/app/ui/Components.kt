package com.fonoprontuario.app.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fonoprontuario.app.R
import com.fonoprontuario.app.domain.Balance
import com.fonoprontuario.app.domain.BillingMode
import com.fonoprontuario.app.domain.SessionStatus
import com.fonoprontuario.app.domain.formatCents
import com.fonoprontuario.app.domain.initialsOf
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@get:StringRes
val SessionStatus.labelRes: Int
    get() = when (this) {
        SessionStatus.SCHEDULED -> R.string.status_scheduled
        SessionStatus.ATTENDED -> R.string.status_attended
        SessionStatus.MISSED_CHARGED -> R.string.status_missed_charged
        SessionStatus.MISSED_WAIVED -> R.string.status_missed_waived
        SessionStatus.CANCELLED -> R.string.status_cancelled
    }

@get:StringRes
val BillingMode.labelRes: Int
    get() = when (this) {
        BillingMode.PER_SESSION -> R.string.billing_per_session
        BillingMode.MONTHLY -> R.string.billing_monthly
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FonoTopBar(title: String, onBack: (() -> Unit)? = null, actions: @Composable () -> Unit = {}) {
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
                }
            }
        },
        actions = { actions() },
    )
}

/** White surface with a soft, diffuse shadow instead of a border. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(Spacing.screen),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.medium
    val shadow = semanticColors.shadow
    val surface = modifier
        .fillMaxWidth()
        .shadow(
            elevation = if (shadow == Color.Transparent) 0.dp else 6.dp,
            shape = shape,
            ambientColor = shadow.copy(alpha = 0.35f),
            spotColor = shadow.copy(alpha = 0.35f),
        )
    val color = MaterialTheme.colorScheme.surfaceContainerLow
    val body: @Composable () -> Unit = {
        Column(Modifier.padding(contentPadding), verticalArrangement = verticalArrangement, content = content)
    }
    if (onClick == null) {
        Surface(surface, shape = shape, color = color, content = body)
    } else {
        Surface(onClick, surface, shape = shape, color = color, content = body)
    }
}

/** Card with a titled header. Groups what belongs together in forms and detail screens. */
@Composable
fun SectionCard(
    @StringRes title: Int,
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    AppCard(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.compact)) {
        SectionTitle(title, icon)
        content()
    }
}

@Composable
fun SectionTitle(@StringRes text: Int, @DrawableRes icon: Int, modifier: Modifier = Modifier) {
    Row(
        modifier.padding(bottom = Spacing.extraSmall),
        horizontalArrangement = Arrangement.spacedBy(Spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            stringResource(text),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleSmall,
        )
    }
}

@Composable
fun LabelledValue(@StringRes label: Int, value: String) {
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
    ) {
        Text(
            stringResource(label),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.End)
    }
}

/** Decorative, so screen readers skip it and read only the full name beside it. */
@Composable
fun Avatar(patientId: Long, name: String, size: Dp = 44.dp) {
    val tones = semanticColors.avatars
    val tone = tones[(patientId % tones.size).toInt()]
    Box(
        Modifier.size(size).background(tone.container, CircleShape).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        // Sized from the circle, not from the system font, so the initials always fit.
        val fontSize = with(LocalDensity.current) { (size * 0.36f).toSp() }
        Text(
            initialsOf(name),
            style = MaterialTheme.typography.titleMedium.copy(fontSize = fontSize, letterSpacing = 0.sp),
            color = tone.content,
        )
    }
}

/** Shows what is owed, split between now and the next month. The [action] settles it. */
@Composable
fun BalanceCard(balance: Balance, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    AppCard(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.extraSmall)) {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.balance_open),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (balance.totalCents == 0L) Badge(stringResource(R.string.balance_settled), semanticColors.success)
            }
            Text(formatCents(balance.totalCents), style = MaterialTheme.typography.displaySmall)
        }
        if (balance.totalCents > 0) {
            Row(
                Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(Spacing.compact),
            ) {
                BalancePart(
                    R.string.balance_due,
                    balance.dueCents,
                    if (balance.dueCents > 0) semanticColors.warning else semanticColors.neutral,
                    Modifier.weight(1f).fillMaxHeight(),
                )
                BalancePart(
                    R.string.balance_upcoming,
                    balance.upcomingCents,
                    if (balance.upcomingCents > 0) semanticColors.info else semanticColors.neutral,
                    Modifier.weight(1f).fillMaxHeight(),
                )
            }
            action?.invoke()
        }
    }
}

@Composable
private fun BalancePart(@StringRes label: Int, cents: Long, tone: Tone, modifier: Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.small, color = tone.container, contentColor = tone.content) {
        Column(Modifier.padding(Spacing.compact).semantics(mergeDescendants = true) {}) {
            Text(stringResource(label), style = MaterialTheme.typography.bodySmall)
            Text(formatCents(cents), style = MaterialTheme.typography.titleMedium.tabular())
        }
    }
}

@Composable
fun Badge(text: String, tone: Tone, modifier: Modifier = Modifier) {
    Surface(modifier, shape = CircleShape, color = tone.container, contentColor = tone.content) {
        Text(
            text,
            Modifier.padding(horizontal = 10.dp, vertical = Spacing.extraSmall),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

val SessionStatus.tone: Tone
    @Composable
    @ReadOnlyComposable
    get() = when (this) {
        SessionStatus.SCHEDULED -> semanticColors.info
        SessionStatus.ATTENDED -> semanticColors.success
        SessionStatus.MISSED_CHARGED -> semanticColors.warning
        SessionStatus.MISSED_WAIVED -> semanticColors.neutral
        SessionStatus.CANCELLED -> semanticColors.danger
    }

/** The text always names the status, so the color is never the only cue. */
@Composable
fun StatusBadge(status: SessionStatus, modifier: Modifier = Modifier) {
    Badge(stringResource(status.labelRes), status.tone, modifier)
}

@Composable
fun ToneNotice(@StringRes text: Int, @DrawableRes icon: Int, tone: Tone, modifier: Modifier = Modifier) {
    Surface(
        modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = tone.container,
        contentColor = tone.content,
    ) {
        Row(
            Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.compact),
            horizontalArrangement = Arrangement.spacedBy(Spacing.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(icon), contentDescription = null, Modifier.size(20.dp))
            Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** The app only uses snackbars for failures, so they take the soft error color. */
@Composable
fun ErrorSnackbarHost(state: SnackbarHostState) {
    SnackbarHost(state) { data ->
        Snackbar(
            data,
            shape = MaterialTheme.shapes.small,
            containerColor = semanticColors.danger.container,
            contentColor = semanticColors.danger.content,
        )
    }
}

/** Pill that fills with [tone] and gains a check mark when selected. */
@Composable
fun ChoiceChip(
    @StringRes label: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: Tone = Tone(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer),
    enabled: Boolean = true,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(stringResource(label)) },
        modifier = modifier.heightIn(min = 40.dp),
        enabled = enabled,
        leadingIcon = if (selected) {
            { Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(18.dp)) }
        } else {
            null
        },
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            selectedContainerColor = tone.container,
            selectedLabelColor = tone.content,
            selectedLeadingIconColor = tone.content,
        ),
        border = null,
    )
}

@Composable
fun EmptyMessage(@StringRes text: Int, @DrawableRes icon: Int, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = Spacing.screen, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.medium),
    ) {
        Box(
            Modifier.size(72.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(icon),
                contentDescription = null,
                Modifier.size(28.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Text(
            stringResource(text),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

enum class ButtonEmphasis { FILLED, TONAL, GHOST }

/** Button with an icon and a full 48dp height, which may grow when the system font is larger. */
@Composable
fun ActionButton(
    label: String,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasis: ButtonEmphasis = ButtonEmphasis.FILLED,
    enabled: Boolean = true,
) {
    val sized = modifier.heightIn(min = MinTouchTarget)
    val shape = MaterialTheme.shapes.small
    val padding = PaddingValues(horizontal = Spacing.compact, vertical = Spacing.small)
    val content: @Composable RowScope.() -> Unit = {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(label, textAlign = TextAlign.Center)
    }
    when (emphasis) {
        ButtonEmphasis.FILLED ->
            Button(onClick, sized, enabled, shape, contentPadding = padding, content = content)
        ButtonEmphasis.TONAL ->
            FilledTonalButton(onClick, sized, enabled, shape, contentPadding = padding, content = content)
        ButtonEmphasis.GHOST ->
            TextButton(onClick, sized, enabled, shape, contentPadding = padding, content = content)
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    @StringRes confirmLabel: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = if (destructive) {
                    ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                } else {
                    ButtonDefaults.textButtonColors()
                },
            ) { Text(stringResource(confirmLabel)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateDialog(initial: LocalDate, onSelect: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    // The Material date picker works with UTC midnights.
    val state = rememberDatePickerState(initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = state.selectedDateMillis != null,
                onClick = {
                    state.selectedDateMillis?.let {
                        onSelect(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                },
            ) { Text(stringResource(R.string.confirm)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    ) { DatePicker(state) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(initial: LocalTime, onSelect: (LocalTime) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) { TimePicker(state) }
        },
        confirmButton = {
            TextButton(onClick = { onSelect(LocalTime.of(state.hour, state.minute)) }) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
