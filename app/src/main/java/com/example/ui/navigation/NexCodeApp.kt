package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FolderSpecial
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.AppContainer
import com.example.data.model.UiState
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.BillingScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.CodeEditorScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.ImageStudioScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.Scene3DScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SharedProjectsScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.screens.VoiceLiveScreen
import com.example.ui.theme.NexCodeTheme
import com.example.ui.viewmodel.WorkspaceViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

object AppRoute {
    const val CHAT = "chat"
    const val HISTORY = "history"
    const val PROJECTS = "projects"
    const val VAULT = "vault"
    const val EDITOR = "editor"
    const val EXPLORE = "explore"
    const val SHARED = "shared"
    const val VOICE = "voice"
    const val IMAGES = "images"
    const val SCENE_3D = "scene_3d"
    const val SETTINGS = "settings"
    const val ACCOUNT = "account"
    const val BILLING = "billing"
    const val ADMIN = "admin"
}

private data class NavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val CORE_NAV_ITEMS = listOf(
    NavItem(AppRoute.CHAT, "AI Chat", Icons.Outlined.AutoAwesome),
    NavItem(AppRoute.HISTORY, "History", Icons.Outlined.History),
    NavItem(AppRoute.PROJECTS, "RAG Projects", Icons.Outlined.FolderSpecial),
    NavItem(AppRoute.VAULT, "Script Vault", Icons.Outlined.FolderZip),
    NavItem(AppRoute.EDITOR, "Code Editor", Icons.Outlined.Code),
    NavItem(AppRoute.EXPLORE, "Explore", Icons.Outlined.Explore),
    NavItem(AppRoute.SHARED, "Shared Links", Icons.Outlined.Share),
    NavItem(AppRoute.VOICE, "Voice Live", Icons.Outlined.Mic),
    NavItem(AppRoute.IMAGES, "Image Studio", Icons.Outlined.Image),
    NavItem(AppRoute.SCENE_3D, "3D Studio", Icons.Outlined.ViewInAr),
    NavItem(AppRoute.BILLING, "Billing", Icons.Outlined.CreditCard),
    NavItem(AppRoute.SETTINGS, "Settings", Icons.Outlined.Settings),
    NavItem(AppRoute.ACCOUNT, "Account", Icons.Outlined.AccountCircle)
)

@Composable
fun NexCodeAppRoot(container: AppContainer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        container.authRepo.attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onUnauthenticated = { currentUser = Firebase.auth.currentUser }
        )
    }

    val user = currentUser
    if (user == null) {
        NexCodeTheme(darkTheme = true) {
            LoginScreen(
                authRepo = container.authRepo,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        }
    } else {
        key(user.uid) {
            AuthenticatedWorkspace(
                uid = user.uid,
                container = container,
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedWorkspace(
    uid: String,
    container: AppContainer,
    onSignedOut: () -> Unit
) {
    val workspaceViewModel: WorkspaceViewModel = viewModel(
        key = uid,
        factory = WorkspaceViewModel.provideFactory(uid, container)
    )
    val profileState by workspaceViewModel.profileState.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data
    val darkTheme = (profile?.theme ?: "dark") == "dark"
    val actionMsg by workspaceViewModel.actionMessage.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: AppRoute.CHAT

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(actionMsg) {
        if (!actionMsg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(actionMsg!!)
            workspaceViewModel.clearActionMessage()
        }
    }

    val navItems = remember(profile?.adminAccess) {
        if (profile?.adminAccess == true) {
            CORE_NAV_ITEMS + NavItem(AppRoute.ADMIN, "Admin Console", Icons.Outlined.AdminPanelSettings)
        } else {
            CORE_NAV_ITEMS
        }
    }

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
        scope.launch { drawerState.close() }
    }

    NexCodeTheme(darkTheme = darkTheme) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpanded = maxWidth >= 840.dp

            val contentScaffold: @Composable () -> Unit = {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        val title = navItems.firstOrNull { it.route == currentRoute }?.label ?: "NexCode Studio"
                        TopAppBar(
                            title = { Text(title) },
                            navigationIcon = {
                                if (!isExpanded) {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.testTag("drawer_menu_button")
                                    ) {
                                        Icon(Icons.Outlined.Menu, contentDescription = "Open navigation menu")
                                    }
                                }
                            }
                        )
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = AppRoute.CHAT
                        ) {
                            composable(AppRoute.CHAT) {
                                ChatScreen(
                                    viewModel = workspaceViewModel,
                                    onOpenBilling = { navigateTo(AppRoute.BILLING) },
                                    onOpenEditor = { navigateTo(AppRoute.EDITOR) },
                                    onOpenImageStudio = { navigateTo(AppRoute.IMAGES) }
                                )
                            }
                            composable(AppRoute.HISTORY) {
                                HistoryScreen(
                                    viewModel = workspaceViewModel,
                                    onOpenChat = { chatId ->
                                        workspaceViewModel.selectChat(chatId)
                                        navigateTo(AppRoute.CHAT)
                                    }
                                )
                            }
                            composable(AppRoute.PROJECTS) {
                                ProjectsScreen(
                                    viewModel = workspaceViewModel,
                                    onUseProjectInChat = { projId ->
                                        workspaceViewModel.selectProject(projId)
                                        navigateTo(AppRoute.CHAT)
                                    }
                                )
                            }
                            composable(AppRoute.VAULT) {
                                VaultScreen(
                                    viewModel = workspaceViewModel,
                                    onOpenEditor = { file ->
                                        workspaceViewModel.openFileInEditor(file)
                                        navigateTo(AppRoute.EDITOR)
                                    }
                                )
                            }
                            composable(AppRoute.EDITOR) {
                                CodeEditorScreen(viewModel = workspaceViewModel)
                            }
                            composable(AppRoute.EXPLORE) {
                                ExploreScreen(
                                    viewModel = workspaceViewModel,
                                    onOpenEditor = { file ->
                                        workspaceViewModel.openFileInEditor(file)
                                        navigateTo(AppRoute.EDITOR)
                                    }
                                )
                            }
                            composable(AppRoute.SHARED) {
                                SharedProjectsScreen(viewModel = workspaceViewModel)
                            }
                            composable(AppRoute.VOICE) {
                                VoiceLiveScreen(viewModel = workspaceViewModel)
                            }
                            composable(AppRoute.IMAGES) {
                                ImageStudioScreen(viewModel = workspaceViewModel)
                            }
                            composable(AppRoute.SCENE_3D) {
                                Scene3DScreen(viewModel = workspaceViewModel)
                            }
                            composable(AppRoute.SETTINGS) {
                                SettingsScreen(viewModel = workspaceViewModel)
                            }
                            composable(AppRoute.ACCOUNT) {
                                AccountScreen(
                                    viewModel = workspaceViewModel,
                                    authRepo = container.authRepo,
                                    onOpenBilling = { navigateTo(AppRoute.BILLING) },
                                    onOpenAdmin = { navigateTo(AppRoute.ADMIN) },
                                    onSignedOut = onSignedOut
                                )
                            }
                            composable(AppRoute.BILLING) {
                                BillingScreen(viewModel = workspaceViewModel)
                            }
                            composable(AppRoute.ADMIN) {
                                AdminDashboardScreen(viewModel = workspaceViewModel)
                            }
                        }
                    }
                }
            }

            if (isExpanded) {
                Row(modifier = Modifier.fillMaxSize()) {
                    NavigationRail(
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    ) {
                        Spacer(Modifier.height(12.dp))
                        navItems.forEach { item ->
                            NavigationRailItem(
                                selected = currentRoute == item.route,
                                onClick = { navigateTo(item.route) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) }
                            )
                        }
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        contentScaffold()
                    }
                }
            } else {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(
                            modifier = Modifier
                                .width(290.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = "NexCode Studio",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                            )
                            navItems.forEach { item ->
                                NavigationDrawerItem(
                                    label = { Text(item.label) },
                                    selected = currentRoute == item.route,
                                    onClick = { navigateTo(item.route) },
                                    icon = { Icon(item.icon, contentDescription = item.label) },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(Modifier.height(16.dp))
                        }
                    },
                    content = contentScaffold
                )
            }
        }
    }
}
