package com.fonoprontuario.app.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fonoprontuario.app.R
import com.fonoprontuario.app.domain.Balance
import com.fonoprontuario.app.domain.BillingMode
import com.fonoprontuario.app.domain.SessionStatus
import com.fonoprontuario.app.domain.formatCents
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
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                }
            }
        },
        actions = { actions() },
    )
}

@Composable
fun FormField(
    value: String,
    onValueChange: (String) -> Unit,
    @StringRes label: Int,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    @StringRes error: Int? = null,
    @StringRes hint: Int? = null,
    singleLine: Boolean = true,
    enabled: Boolean = true,
) {
    val supporting = error ?: hint
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(stringResource(label)) },
        modifier = modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            capitalization = capitalization,
            imeAction = if (singleLine) ImeAction.Next else ImeAction.Default,
        ),
        isError = error != null,
        supportingText = supporting?.let { { Text(stringResource(it)) } },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 5,
        enabled = enabled,
    )
}

/** Looks like a form field, but opens a picker instead of the keyboard. */
@Composable
fun PickerField(
    @StringRes label: Int,
    value: String,
    icon: Painter,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.semantics { role = Role.Button },
        shape = OutlinedTextFieldDefaults.shape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            Modifier.heightIn(min = 56.dp).padding(horizontal = Spacing.medium, vertical = Spacing.small),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Column {
                Text(
                    stringResource(label),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(value, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> SelectField(
    @StringRes label: Int,
    selected: String,
    options: List<T>,
    optionLabel: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    @StringRes error: Int? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(label)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            isError = error != null,
            supportingText = error?.let { { Text(stringResource(it)) } },
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionLabel(option)) },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                )
            }
        }
    }
}

@Composable
fun LabelledValue(@StringRes label: Int, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.extraSmall)
            .semantics(mergeDescendants = true) {},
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

@Composable
fun SectionTitle(@StringRes text: Int, modifier: Modifier = Modifier) {
    Text(
        stringResource(text),
        modifier.padding(top = Spacing.medium, bottom = Spacing.extraSmall).semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
    )
}

/** The single raised surface of a screen, kept for what matters most in it. */
@Composable
fun HighlightCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    ElevatedCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), content = content)
    }
}

@Composable
fun BalanceCard(balance: Balance, modifier: Modifier = Modifier) {
    HighlightCard(modifier) {
        Text(
            stringResource(R.string.balance_total),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(formatCents(balance.totalCents), style = MaterialTheme.typography.headlineMedium)
        if (balance.totalCents > 0) {
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            LabelledValue(R.string.balance_due, formatCents(balance.dueCents))
            LabelledValue(R.string.balance_upcoming, formatCents(balance.upcomingCents))
        }
    }
}

/** The text always names the status, so the color is never the only cue. */
@Composable
fun StatusLabel(status: SessionStatus, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (status) {
        SessionStatus.SCHEDULED -> colors.secondaryContainer to colors.onSecondaryContainer
        SessionStatus.ATTENDED -> colors.primaryContainer to colors.onPrimaryContainer
        SessionStatus.MISSED_CHARGED -> colors.tertiaryContainer to colors.onTertiaryContainer
        SessionStatus.MISSED_WAIVED, SessionStatus.CANCELLED ->
            colors.surfaceContainerHighest to colors.onSurfaceVariant
    }
    Surface(modifier, shape = MaterialTheme.shapes.small, color = container, contentColor = content) {
        Text(
            stringResource(status.labelRes),
            Modifier.padding(horizontal = Spacing.small, vertical = Spacing.extraSmall),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
fun EmptyMessage(@StringRes text: Int, icon: Painter, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = Spacing.large, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.outline)
        Text(
            stringResource(text),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

enum class ButtonEmphasis { FILLED, TONAL, OUTLINED }

/** Button with an icon and a full 48dp height, which may grow when the system font is larger. */
@Composable
fun ActionButton(
    @StringRes label: Int,
    icon: Painter,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasis: ButtonEmphasis = ButtonEmphasis.FILLED,
    enabled: Boolean = true,
) {
    val sized = modifier.heightIn(min = MinTouchTarget)
    val padding = PaddingValues(horizontal = 12.dp, vertical = Spacing.small)
    val content: @Composable RowScope.() -> Unit = {
        Icon(icon, contentDescription = null, Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(stringResource(label), textAlign = TextAlign.Center)
    }
    when (emphasis) {
        ButtonEmphasis.FILLED -> Button(onClick, sized, enabled, contentPadding = padding, content = content)
        ButtonEmphasis.TONAL -> FilledTonalButton(onClick, sized, enabled, contentPadding = padding, content = content)
        ButtonEmphasis.OUTLINED -> OutlinedButton(onClick, sized, enabled, contentPadding = padding, content = content)
    }
}

/** Keeps the save action within reach of the thumb, above the keyboard and the navigation bar. */
@Composable
fun SaveBar(onSave: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Button(
            onClick = onSave,
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = Spacing.medium, vertical = Spacing.small)
                .fillMaxWidth()
                .heightIn(min = 52.dp),
        ) { Text(stringResource(R.string.save)) }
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
