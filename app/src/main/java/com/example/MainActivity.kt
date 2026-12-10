package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOutUser
import com.example.data.ai.NexoraAiService
import com.example.data.preferences.ThemePreferences
import com.example.data.repository.AdminRepository
import com.example.data.repository.NexoraRepository
import com.example.firebase.configureAppCheck
import com.example.ui.components.NexoraNeonBackdrop
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CodingCenterScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.ProfileSubscriptionScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.ToolsHubScreen
import com.example.ui.screens.VoiceAssistantScreen
import com.example.ui.theme.NexoraTheme
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.ChatViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.ToolsViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

private const val ROUTE_HOME = "home"
private const val ROUTE_CHAT = "chat"
private const val ROUTE_VOICE = "voice"
private const val ROUTE_CODING = "coding"
private const val ROUTE_TOOLS = "tools"
private const val ROUTE_PROFILE = "profile"
private const val ROUTE_ADMIN = "admin"

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val PRIMARY_TABS = listOf(
    NavDestinationItem(ROUTE_HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    NavDestinationItem(ROUTE_CHAT, "Chat", Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Outlined.Chat),
    NavDestinationItem(ROUTE_VOICE, "Voice", Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq),
    NavDestinationItem(ROUTE_CODING, "Code", Icons.Filled.Code, Icons.Outlined.Code),
    NavDestinationItem(ROUTE_TOOLS, "Tools", Icons.Filled.Widgets, Icons.Outlined.Widgets),
    NavDestinationItem(ROUTE_PROFILE, "Profile", Icons.Filled.Person, Icons.Outlined.Person)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Required before setContent, ViewModels, or any Firebase operation.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            NexoraRootApp()
        }
    }
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
private fun NexoraRootApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val themePrefs = remember(context) { ThemePreferences(context.applicationContext) }
    val localDarkTheme by themePrefs.darkThemeFlow.collectAsStateWithLifecycle(initialValue = true)
    var showSplash by rememberSaveable { mutableStateOf(true) }

    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            val credentialManager = CredentialManager.create(context)
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    NexoraTheme(darkTheme = localDarkTheme) {
        if (showSplash) {
            SplashScreen(onFinished = { showSplash = false })
        } else {
            val user = currentUser
            if (user == null) {
                AuthScreen(
                    isDarkTheme = localDarkTheme,
                    onToggleTheme = { dark ->
                        scope.launch { themePrefs.setDarkTheme(dark) }
                    },
                    onAuthSuccess = {}
                )
            } else {
                key(user.uid) {
                    AuthenticatedNexoraShell(
                        currentUser = user,
                        themePrefs = themePrefs,
                        localDarkTheme = localDarkTheme
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedNexoraShell(
    currentUser: FirebaseUser,
    themePrefs: ThemePreferences,
    localDarkTheme: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uid = currentUser.uid
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val mainViewModel: MainViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                MainViewModel(
                    repository = NexoraRepository(db),
                    adminRepository = AdminRepository(db),
                    themePreferences = themePrefs,
                    currentUserId = uid,
                    currentUserEmail = currentUser.email,
                    emailVerified = currentUser.isEmailVerified
                )
            }
        }
    )

    val chatViewModel: ChatViewModel = viewModel(
        key = "chat_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                ChatViewModel(
                    repository = NexoraRepository(db),
                    aiService = NexoraAiService(),
                    currentUserId = uid
                )
            }
        }
    )

    val toolsViewModel: ToolsViewModel = viewModel(
        key = "tools_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                ToolsViewModel(
                    repository = NexoraRepository(db),
                    aiService = NexoraAiService()
                )
            }
        }
    )

    val profileState by mainViewModel.userProfileState.collectAsStateWithLifecycle()
    val announcements by mainViewModel.announcements.collectAsStateWithLifecycle()
    val platformConfig by mainViewModel.platformConfig.collectAsStateWithLifecycle()
    val isAdmin by mainViewModel.isAdmin.collectAsStateWithLifecycle()
    val pendingChatLaunch by mainViewModel.pendingChatLaunch.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val effectiveDarkTheme = profile?.darkTheme ?: localDarkTheme
    val defaultLanguage = profile?.preferredLanguage ?: "English"

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME
    var selectedToolsSubTab by rememberSaveable { mutableIntStateOf(0) }

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    NexoraTheme(darkTheme = effectiveDarkTheme) {
        NexoraNeonBackdrop {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 600.dp
                val showChrome = currentRoute != ROUTE_ADMIN

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0f),
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        if (showChrome && !useNavRail) {
                            NavigationBar(
                                modifier = Modifier.navigationBarsPadding(),
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
                            ) {
                                PRIMARY_TABS.forEach { tab ->
                                    val selected = currentRoute == tab.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTopTab(tab.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label, maxLines = 1) },
                                        modifier = Modifier.testTag("nav_tab_${tab.route}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (showChrome && useNavRail) {
                            NavigationRail(
                                modifier = Modifier.statusBarsPadding(),
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
                            ) {
                                PRIMARY_TABS.forEach { tab ->
                                    val selected = currentRoute == tab.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTopTab(tab.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label) },
                                        modifier = Modifier.testTag("rail_tab_${tab.route}")
                                    )
                                }
                            }
                        }

                        val screenModifier = if (showChrome) {
                            Modifier
                                .weight(1f)
                                .statusBarsPadding()
                        } else {
                            Modifier.weight(1f)
                        }

                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_HOME,
                            modifier = screenModifier
                        ) {
                            composable(ROUTE_HOME) {
                                HomeDashboardScreen(
                                    profile = profile,
                                    announcements = announcements,
                                    platformConfig = platformConfig,
                                    isAdmin = isAdmin,
                                    isDarkTheme = effectiveDarkTheme,
                                    onToggleTheme = { mainViewModel.toggleDarkTheme(it) },
                                    onNavigateTab = { navigateTopTab(it) },
                                    onNavigateToolsSubTab = { selectedToolsSubTab = it },
                                    onOpenAdmin = {
                                        if (isAdmin) navController.navigate(ROUTE_ADMIN)
                                    },
                                    contentPadding = innerPadding
                                )
                            }

                            composable(ROUTE_CHAT) {
                                AiChatScreen(
                                    chatViewModel = chatViewModel,
                                    pendingLaunch = pendingChatLaunch,
                                    onConsumeLaunch = { mainViewModel.consumePendingChatLaunch() },
                                    defaultLanguage = defaultLanguage,
                                    contentPadding = innerPadding
                                )
                            }

                            composable(ROUTE_VOICE) {
                                VoiceAssistantScreen(
                                    toolsViewModel = toolsViewModel,
                                    defaultLanguage = defaultLanguage,
                                    voiceEnabled = platformConfig.voiceEnabled,
                                    contentPadding = innerPadding
                                )
                            }

                            composable(ROUTE_CODING) {
                                CodingCenterScreen(
                                    toolsViewModel = toolsViewModel,
                                    codingEnabled = platformConfig.codingCenterEnabled,
                                    contentPadding = innerPadding
                                )
                            }

                            composable(ROUTE_TOOLS) {
                                ToolsHubScreen(
                                    selectedSubTab = selectedToolsSubTab,
                                    onSelectSubTab = { selectedToolsSubTab = it },
                                    toolsViewModel = toolsViewModel,
                                    chatViewModel = chatViewModel,
                                    platformConfig = platformConfig,
                                    defaultLanguage = defaultLanguage,
                                    onLaunchChatTool = { launch ->
                                        mainViewModel.requestChatLaunch(launch)
                                        navigateTopTab(ROUTE_CHAT)
                                    },
                                    onNavigateTab = { navigateTopTab(it) },
                                    contentPadding = innerPadding
                                )
                            }

                            composable(ROUTE_PROFILE) {
                                ProfileSubscriptionScreen(
                                    mainViewModel = mainViewModel,
                                    isDarkTheme = effectiveDarkTheme,
                                    onToggleTheme = { mainViewModel.toggleDarkTheme(it) },
                                    isAdmin = isAdmin,
                                    onOpenAdmin = {
                                        if (isAdmin) navController.navigate(ROUTE_ADMIN)
                                    },
                                    onSignOut = {
                                        signOutUser(credentialManager, scope)
                                    },
                                    contentPadding = innerPadding
                                )
                            }

                            composable(ROUTE_ADMIN) {
                                if (isAdmin) {
                                    val adminViewModel: AdminViewModel = viewModel(
                                        key = "admin_$uid",
                                        factory = viewModelFactory {
                                            initializer {
                                                val app = checkNotNull(this[APPLICATION_KEY])
                                                val db = FirebaseFirestore.getInstance(
                                                    app.getString(R.string.firestore_database_id)
                                                )
                                                AdminViewModel(
                                                    adminRepository = AdminRepository(db),
                                                    adminEmail = currentUser.email.orEmpty()
                                                )
                                            }
                                        }
                                    )
                                    AdminDashboardScreen(
                                        adminViewModel = adminViewModel,
                                        platformConfig = platformConfig,
                                        onBack = { navController.popBackStack() }
                                    )
                                } else {
                                    LaunchedEffect(Unit) {
                                        navController.popBackStack()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
