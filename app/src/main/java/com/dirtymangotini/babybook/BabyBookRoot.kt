package com.dirtymangotini.babybook

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.dirtymangotini.babybook.core.data.BackupImportMode
import com.dirtymangotini.babybook.core.model.RecordKind

private const val ROUTE_TODAY = "today"
private const val ROUTE_RED_BOOK = "redbook"
private const val ROUTE_GROWTH = "growth"
private const val ROUTE_SETTINGS = "settings"

private data class TopTab(val route: String, val labelRes: Int, val icon: ImageVector)

private val topTabs = listOf(
    TopTab(ROUTE_TODAY, R.string.tab_today, Icons.Filled.Home),
    TopTab(ROUTE_RED_BOOK, R.string.tab_red_book, Icons.Filled.DateRange),
    TopTab(ROUTE_GROWTH, R.string.tab_growth, Icons.AutoMirrored.Filled.ShowChart),
    TopTab(ROUTE_SETTINGS, R.string.tab_settings, Icons.Filled.Settings),
)

@Composable
fun BabyBookRoot(viewModel: MainViewModel) {
    val ready by viewModel.ready.collectAsStateWithLifecycle()
    val children by viewModel.children.collectAsStateWithLifecycle()
    val backupPreview by viewModel.backupPreview.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val openInstallPermission by viewModel.openInstallPermission.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(openInstallPermission) {
        if (openInstallPermission) {
            UpdateInstaller.openInstallPermission(context)
            viewModel.consumeOpenInstallPermission()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            !ready -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.loading))
                }
            }
            children.isEmpty() -> {
                var joining by rememberSaveable { mutableStateOf(false) }
                if (joining) {
                    SyncScreen(
                        viewModel = viewModel,
                        initialMode = SyncMode.JOIN,
                        allowHost = false,
                        onDone = { joining = false },
                        onOpenBackup = { joining = false },
                    )
                } else {
                    OnboardingScreen(viewModel = viewModel, onJoinWithCode = { joining = true })
                }
            }
            else -> AppScaffold(viewModel)
        }
        BackupPreviewDialog(
            preview = backupPreview,
            onMerge = { viewModel.confirmBackupImport(BackupImportMode.MERGE) },
            onKeepBoth = { viewModel.confirmBackupImport(BackupImportMode.KEEP_BOTH) },
            onDismiss = viewModel::dismissBackupPreview,
        )
        UpdateDialog(
            state = updateState,
            onDismiss = viewModel::dismissUpdateDialog,
            onDownload = viewModel::downloadUpdate,
            onInstall = viewModel::installUpdate,
        )
    }
}

@Composable
private fun AppScaffold(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val openWhatsNew by viewModel.openWhatsNew.collectAsStateWithLifecycle()
    val isTopLevel = topTabs.any { it.route == currentRoute }
    val addLabel = stringResource(R.string.action_add)

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            val text = if (message.args.isEmpty()) {
                context.getString(message.textRes)
            } else {
                context.getString(message.textRes, *message.args.toTypedArray())
            }
            val result = snackbarHostState.showSnackbar(
                message = text,
                actionLabel = message.undo?.let { context.getString(R.string.action_undo) },
                duration = if (message.undo != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) {
                message.undo?.let { viewModel.undo(it) }
            }
        }
    }

    LaunchedEffect(openWhatsNew) {
        if (openWhatsNew) {
            navController.navigate("whatsnew") { launchSingleTop = true }
            viewModel.consumeOpenWhatsNew()
        }
    }

    fun goTop(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun editActiveChild() {
        val id = viewModel.activeChild.value?.id
        if (id == null) navController.navigate("child") else navController.navigate("child?childId=${Uri.encode(id)}")
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (isTopLevel) {
                BottomNavBar(currentRoute = currentRoute, onSelect = ::goTop)
            }
        },
        floatingActionButton = {
            if (currentRoute == ROUTE_TODAY) {
                ExtendedFloatingActionButton(
                    onClick = { navController.navigate("log/${LogPreset.GENERAL.name}") },
                    modifier = Modifier.semantics { contentDescription = addLabel },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.action_add)) },
                    shape = MaterialTheme.shapes.large,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            }
        },
    ) { innerPadding ->

        NavHost(
            navController = navController,
            startDestination = ROUTE_TODAY,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            composable(ROUTE_TODAY) {
                TodayScreen(
                    viewModel = viewModel,
                    onAddLog = { preset -> navController.navigate("log/${preset.name}") },
                    onAddChild = { navController.navigate("child") },
                    onEditChild = { editActiveChild() },
                    onOpenRedBook = { goTop(ROUTE_RED_BOOK) },
                    onOpenGrowth = { goTop(ROUTE_GROWTH) },
                )
            }
            composable(ROUTE_RED_BOOK) {
                RedBookScreen(
                    viewModel = viewModel,
                    onOpenBirth = { navController.navigate("birth") },
                    onOpenAllergy = { navController.navigate("allergy") },
                    onOpenGrowth = { goTop(ROUTE_GROWTH) },
                    onAddNote = { navController.navigate("log/${LogPreset.NOTE.name}") },
                    onEditChild = { editActiveChild() },
                    onOpenRecords = { kind -> navController.navigate("records/${kind.name}") },
                )
            }
            composable(ROUTE_GROWTH) {
                GrowthScreen(
                    viewModel = viewModel,
                    onAddMeasurement = { navController.navigate("log/${LogPreset.GROWTH.name}") },
                )
            }
            composable(ROUTE_SETTINGS) {
                SettingsScreen(
                    viewModel = viewModel,
                    onOpenGroup = { group -> navController.navigate("settings/$group") },
                )
            }
            composable(
                route = "settings/{group}",
                arguments = listOf(navArgument("group") { type = NavType.StringType }),
            ) { entry ->
                val group = entry.arguments?.getString("group").orEmpty()
                SettingsGroupScreen(
                    group = group,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onEditChild = { editActiveChild() },
                    onAddChild = { navController.navigate("child") },
                    onOpenShare = { navController.navigate("share") },
                    onOpenCsv = { navController.navigate("csv") },
                    onOpenWhatsNew = { navController.navigate("whatsnew") },
                )
            }
            composable(
                route = "log/{preset}",
                arguments = listOf(navArgument("preset") { type = NavType.StringType }),
            ) { entry ->
                val presetName = entry.arguments?.getString("preset").orEmpty()
                val preset = LogPreset.entries.firstOrNull { it.name == presetName } ?: LogPreset.GENERAL
                LogScreen(
                    viewModel = viewModel,
                    preset = preset,
                    onDone = { navController.popBackStack() },
                )
            }
            composable(
                route = "child?childId={childId}",
                arguments = listOf(
                    navArgument("childId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                ),
            ) { entry ->
                val childId = entry.arguments?.getString("childId")
                ChildFormScreen(
                    viewModel = viewModel,
                    childId = childId,
                    onDone = { navController.popBackStack() },
                )
            }
            composable(
                route = "records/{kind}",
                arguments = listOf(navArgument("kind") { type = NavType.StringType }),
            ) { entry ->
                val kindName = entry.arguments?.getString("kind").orEmpty()
                val kind = RecordKind.entries.firstOrNull { it.name == kindName } ?: RecordKind.IMMUNISATION
                RecordListScreen(
                    viewModel = viewModel,
                    kind = kind,
                    onDone = { navController.popBackStack() },
                )
            }
            composable("birth") {
                BirthScreen(viewModel = viewModel, onDone = { navController.popBackStack() })
            }
            composable("allergy") {
                AllergyScreen(viewModel = viewModel, onDone = { navController.popBackStack() })
            }
            composable("share") {
                ShareScreen(
                    viewModel = viewModel,
                    onDone = { navController.popBackStack() },
                    onOpenCsv = { navController.navigate("csv") },
                    onOpenSync = { navController.navigate("sync") },
                )
            }
            composable("sync") {
                SyncScreen(
                    viewModel = viewModel,
                    onDone = { navController.popBackStack() },
                    onOpenBackup = { navController.popBackStack() },
                )
            }
            composable("csv") {
                CsvScreen(viewModel = viewModel, onDone = { navController.popBackStack() })
            }
            composable("whatsnew") {
                WhatsNewScreen(viewModel = viewModel, onDone = { navController.popBackStack() })
            }
        }
    }
}

@Composable
private fun BottomNavBar(currentRoute: String?, onSelect: (String) -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 10.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.extraLarge,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            topTabs.forEach { tab ->
                val selected = currentRoute == tab.route
                val label = stringResource(tab.labelRes)
                // At large text sizes show the icon only, so the label cannot clip or overlap.
                // The icon keeps the label as its content description for screen readers.
                val largeText = LocalDensity.current.fontScale > 1.3f
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(tab.route) })
                        .padding(horizontal = 2.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = if (largeText) label else null,
                                modifier = Modifier.size(22.dp),
                            )
                            if (!largeText) {
                                Spacer(Modifier.width(2.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
