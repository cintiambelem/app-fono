package com.fonoprontuario.app.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.fonoprontuario.app.AppContainer
import com.fonoprontuario.app.R
import kotlinx.coroutines.flow.MutableStateFlow

private const val ARG_ID = "id"
private const val ARG_PATIENT_ID = "patientId"

private object Routes {
    const val AGENDA = "agenda"
    const val PATIENTS = "patients"
    const val FINANCE = "finance"
    const val SETTINGS = "settings"
    const val PATIENT = "patient/{$ARG_ID}"
    const val PATIENT_FORM = "patient-form/{$ARG_ID}"
    const val SESSION = "session/{$ARG_ID}"
    const val SESSION_FORM = "session-form/{$ARG_PATIENT_ID}/{$ARG_ID}"

    /** An id of zero opens an empty form. */
    fun patient(id: Long) = "patient/$id"
    fun patientForm(id: Long = 0) = "patient-form/$id"
    fun session(id: Long) = "session/$id"
    fun sessionForm(patientId: Long = 0, id: Long = 0) = "session-form/$patientId/$id"
}

@Composable
fun FonoApp(container: AppContainer, requestedSessionId: MutableStateFlow<Long?>) {
    val navController = rememberNavController()
    val sessionId by requestedSessionId.collectAsStateWithLifecycle()

    val back: () -> Unit = { navController.popBackStack() }
    val openSession: (Long) -> Unit = { navController.navigate(Routes.session(it)) }
    val openPatient: (Long) -> Unit = { navController.navigate(Routes.patient(it)) }
    val bottomBar: @Composable () -> Unit = { BottomBar(navController) }
    val idArgument = listOf(navArgument(ARG_ID) { type = NavType.LongType })

    NavHost(navController, startDestination = Routes.AGENDA) {
        composable(Routes.AGENDA) {
            AgendaScreen(
                container = container,
                bottomBar = bottomBar,
                onOpenSession = openSession,
                onNewSession = { navController.navigate(Routes.sessionForm()) },
            )
        }
        composable(Routes.PATIENTS) {
            PatientsScreen(
                container = container,
                bottomBar = bottomBar,
                onOpenPatient = openPatient,
                onNewPatient = { navController.navigate(Routes.patientForm()) },
            )
        }
        composable(Routes.FINANCE) {
            FinanceScreen(container = container, bottomBar = bottomBar, onOpenPatient = openPatient)
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(container = container, bottomBar = bottomBar)
        }
        composable(Routes.PATIENT, idArgument) { entry ->
            val patientId = entry.arguments?.getLong(ARG_ID) ?: 0L
            PatientScreen(
                container = container,
                patientId = patientId,
                onBack = back,
                onEdit = { navController.navigate(Routes.patientForm(patientId)) },
                onNewSession = { navController.navigate(Routes.sessionForm(patientId = patientId)) },
                onOpenSession = openSession,
            )
        }
        composable(Routes.PATIENT_FORM, idArgument) { entry ->
            PatientFormScreen(container = container, patientId = entry.arguments?.getLong(ARG_ID) ?: 0L, onDone = back)
        }
        composable(Routes.SESSION, idArgument) { entry ->
            val id = entry.arguments?.getLong(ARG_ID) ?: 0L
            SessionScreen(
                container = container,
                sessionId = id,
                onBack = back,
                onEdit = { navController.navigate(Routes.sessionForm(id = id)) },
                onOpenPatient = openPatient,
            )
        }
        composable(
            Routes.SESSION_FORM,
            idArgument + navArgument(ARG_PATIENT_ID) { type = NavType.LongType },
        ) { entry ->
            SessionFormScreen(
                container = container,
                patientId = entry.arguments?.getLong(ARG_PATIENT_ID) ?: 0L,
                sessionId = entry.arguments?.getLong(ARG_ID) ?: 0L,
                onDone = back,
            )
        }
    }

    // Declared after NavHost, which sets the graph that navigate() needs.
    LaunchedEffect(sessionId) {
        sessionId?.let {
            openSession(it)
            requestedSessionId.value = null
        }
    }
}

private enum class Tab(val route: String, @param:StringRes val label: Int) {
    AGENDA(Routes.AGENDA, R.string.tab_agenda),
    PATIENTS(Routes.PATIENTS, R.string.tab_patients),
    FINANCE(Routes.FINANCE, R.string.tab_finance),
    SETTINGS(Routes.SETTINGS, R.string.tab_settings),
}

@Composable
private fun Tab.icon(): ImageVector = when (this) {
    Tab.AGENDA -> Icons.Outlined.DateRange
    Tab.PATIENTS -> Icons.Outlined.Person
    Tab.FINANCE -> ImageVector.vectorResource(R.drawable.ic_finance)
    Tab.SETTINGS -> Icons.Outlined.Settings
}

@Composable
private fun BottomBar(navController: NavHostController) {
    val currentEntry by navController.currentBackStackEntryAsState()
    NavigationBar {
        Tab.entries.forEach { tab ->
            NavigationBarItem(
                selected = currentEntry?.destination?.route == tab.route,
                onClick = {
                    navController.navigate(tab.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(tab.icon(), contentDescription = null) },
                // Shrinks instead of breaking the word when the system font is large.
                label = {
                    Text(
                        stringResource(tab.label),
                        autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 12.sp, stepSize = 0.5.sp),
                        maxLines = 1,
                    )
                },
            )
        }
    }
}
