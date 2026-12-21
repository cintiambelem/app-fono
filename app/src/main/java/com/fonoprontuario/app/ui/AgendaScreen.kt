package com.fonoprontuario.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fonoprontuario.app.AppContainer
import com.fonoprontuario.app.R
import com.fonoprontuario.app.data.SessionRepository
import com.fonoprontuario.app.domain.SessionWithPatient
import com.fonoprontuario.app.domain.formatted
import com.fonoprontuario.app.domain.formattedDayHeader
import com.fonoprontuario.app.domain.formattedTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class AgendaState(
    val weekStart: LocalDate,
    val days: Map<LocalDate, List<SessionWithPatient>>? = null,
) {
    val weekEnd: LocalDate get() = weekStart.plusDays(6)
}

class AgendaViewModel(sessionRepository: SessionRepository) : ViewModel() {
    private val weekStart = MutableStateFlow(currentWeek())

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<AgendaState> = weekStart
        .flatMapLatest { start ->
            sessionRepository
                .observeBetween(start.atStartOfDay(), start.plusWeeks(1).atStartOfDay())
                .map { items -> AgendaState(start, items.groupBy { it.session.startsAt.toLocalDate() }) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AgendaState(currentWeek()))

    fun moveWeeks(count: Long) = weekStart.update { it.plusWeeks(count) }

    fun goToToday() {
        weekStart.value = currentWeek()
    }

    private fun currentWeek(): LocalDate =
        LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
}

/** Position of the first item of today, or of the next day with sessions, counting one header per day. */
private fun Map<LocalDate, List<SessionWithPatient>>.indexOfDay(today: LocalDate): Int =
    if (keys.none { it >= today }) 0 else filterKeys { it < today }.values.sumOf { it.size + 1 }

@Composable
fun AgendaScreen(
    container: AppContainer,
    bottomBar: @Composable () -> Unit,
    onOpenSession: (Long) -> Unit,
    onNewSession: () -> Unit,
) {
    val viewModel = viewModel { AgendaViewModel(container.sessionRepository) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val today = LocalDate.now()
    val days = state.days

    // The saved week avoids losing the position when the user comes back from a session.
    var positionedWeek by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(state.weekStart, days != null) {
        if (days != null && positionedWeek != state.weekStart.toString()) {
            positionedWeek = state.weekStart.toString()
            listState.scrollToItem(if (today in state.weekStart..state.weekEnd) days.indexOfDay(today) else 0)
        }
    }

    Scaffold(
        topBar = {
            FonoTopBar(stringResource(R.string.tab_agenda)) {
                TextButton(
                    onClick = {
                        viewModel.goToToday()
                        if (days != null && today in state.weekStart..state.weekEnd) {
                            scope.launch { listState.animateScrollToItem(days.indexOfDay(today)) }
                        }
                    },
                ) { Text(stringResource(R.string.today)) }
            }
        },
        bottomBar = bottomBar,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewSession,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.new_session)) },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            WeekSelector(state, onMove = viewModel::moveWeeks)
            if (days == null) return@Column
            if (days.isEmpty()) EmptyMessage(R.string.agenda_empty, rememberVectorPainter(Icons.Outlined.DateRange))
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    start = Spacing.medium,
                    end = Spacing.medium,
                    bottom = Spacing.belowList,
                ),
                verticalArrangement = Arrangement.spacedBy(Spacing.small),
            ) {
                days.forEach { (day, sessions) ->
                    item(key = day.toString()) { DayHeader(day, isToday = day == today) }
                    items(sessions, key = { it.session.id }) { item ->
                        SessionCard(item, onClick = { onOpenSession(item.session.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekSelector(state: AgendaState, onMove: (Long) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.extraSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { onMove(-1) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous_week))
        }
        Text(
            stringResource(R.string.week_range, state.weekStart.formatted(), state.weekEnd.formatted()),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        IconButton(onClick = { onMove(1) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_week))
        }
    }
}

@Composable
private fun DayHeader(day: LocalDate, isToday: Boolean) {
    val header = day.formattedDayHeader()
    Text(
        if (isToday) stringResource(R.string.today_header, header) else header,
        Modifier.padding(top = Spacing.medium).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SessionCard(item: SessionWithPatient, onClick: () -> Unit) {
    ElevatedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(Spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
        ) {
            Column {
                Text(item.session.startsAt.formattedTime(), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.duration_summary, item.session.durationMinutes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                Text(item.patientName, style = MaterialTheme.typography.bodyLarge)
                StatusLabel(item.session.status)
            }
        }
    }
}
