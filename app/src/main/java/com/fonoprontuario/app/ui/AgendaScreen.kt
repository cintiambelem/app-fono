package com.fonoprontuario.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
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

@Composable
fun AgendaScreen(
    container: AppContainer,
    bottomBar: @Composable () -> Unit,
    onOpenSession: (Long) -> Unit,
    onNewSession: () -> Unit,
) {
    val viewModel = viewModel { AgendaViewModel(container.sessionRepository) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            FonoTopBar(stringResource(R.string.tab_agenda)) {
                TextButton(onClick = viewModel::goToToday) { Text(stringResource(R.string.today)) }
            }
        },
        bottomBar = bottomBar,
        floatingActionButton = {
            FloatingActionButton(onClick = onNewSession) {
                Icon(Icons.Filled.Add, stringResource(R.string.new_session))
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { viewModel.moveWeeks(-1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous_week))
                }
                Text(
                    stringResource(R.string.week_range, state.weekStart.formatted(), state.weekEnd.formatted()),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                )
                IconButton(onClick = { viewModel.moveWeeks(1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_week))
                }
            }
            val days = state.days ?: return@Column
            if (days.isEmpty()) EmptyMessage(R.string.agenda_empty)
            LazyColumn {
                days.forEach { (day, sessions) ->
                    item(key = day.toString()) {
                        Text(
                            day.formattedDayHeader(),
                            Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    items(sessions, key = { it.session.id }) { item ->
                        ListItem(
                            headlineContent = { Text(item.patientName) },
                            supportingContent = { Text(stringResource(item.session.status.labelRes)) },
                            leadingContent = {
                                Text(item.session.startsAt.formattedTime(), style = MaterialTheme.typography.titleMedium)
                            },
                            modifier = Modifier.clickable { onOpenSession(item.session.id) },
                        )
                    }
                }
            }
        }
    }
}
