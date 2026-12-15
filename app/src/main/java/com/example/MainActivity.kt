package com.example

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.MeshAppStartState
import com.example.ui.MeshViewModel
import com.example.ui.components.MeshArcLogo
import com.example.ui.components.MeshBottomTab
import com.example.ui.screens.ChatThreadScreen
import com.example.ui.screens.EmergencySosScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.NearbyMeshScreen
import com.example.ui.screens.NetworkMapScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MeshConnectTheme
import com.example.ui.theme.MeshTheme

object MeshRoutes {
    const val ONBOARDING_1 = "onboarding_1"
    const val ONBOARDING_2 = "onboarding_2"
    const val ONBOARDING_3 = "onboarding_3"
    const val PROFILE_SETUP = "profile_setup?editing={editing}"
    const val NEARBY = "nearby"
    const val MESSAGES = "messages"
    const val MAP = "map"
    const val SOS = "sos"
    const val SETTINGS = "settings"
    const val CHAT_THREAD = "chat/{peerId}"

    fun profileSetup(editing: Boolean = false) = "profile_setup?editing=$editing"
    fun chatThread(peerId: String) = "chat/${Uri.encode(peerId)}"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: MeshViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            val darkTheme = when (settings.themeMode) {
                "DARK" -> true
                "LIGHT" -> false
                else -> isSystemInDarkTheme()
            }
            MeshConnectTheme(darkTheme = darkTheme) {
                MeshConnectApp(viewModel = vm)
            }
        }
    }
}

@Composable
fun MeshConnectApp(
    viewModel: MeshViewModel = viewModel()
) {
    val startState by viewModel.startState.collectAsStateWithLifecycle()

    when (val state = startState) {
        MeshAppStartState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MeshTheme.colors.background),
                contentAlignment = Alignment.Center
            ) {
                MeshArcLogo(color = MeshTheme.colors.onBackground)
            }
        }
        is MeshAppStartState.Ready -> {
            val navController = rememberNavController()
            val startDestination = if (state.onboardingCompleted) {
                MeshRoutes.MESSAGES
            } else {
                MeshRoutes.ONBOARDING_1
            }

            MeshNavHost(
                navController = navController,
                startDestination = startDestination,
                viewModel = viewModel
            )
        }
    }
}

@Composable
private fun MeshNavHost(
    navController: NavHostController,
    startDestination: String,
    viewModel: MeshViewModel
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val allPeers by viewModel.allPeers.collectAsStateWithLifecycle()
    val conversations by viewModel.filteredConversations.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val unreadCount by viewModel.totalUnreadCount.collectAsStateWithLifecycle()
    val peerCount by viewModel.peerCount.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val radioStatus by viewModel.radioStatus.collectAsStateWithLifecycle()
    val sosAlerts by viewModel.sosAlerts.collectAsStateWithLifecycle()
    val sosStatusMessage by viewModel.sosStatusMessage.collectAsStateWithLifecycle()
    val outboxCount by viewModel.outboxCount.collectAsStateWithLifecycle()
    val seenCacheCount by viewModel.seenCacheCount.collectAsStateWithLifecycle()
    val attachmentBytes by viewModel.attachmentBytes.collectAsStateWithLifecycle()
    val routerStats by viewModel.routerStats.collectAsStateWithLifecycle()

    fun navigateTopTab(tab: MeshBottomTab) {
        val route = when (tab) {
            MeshBottomTab.MESSAGES -> MeshRoutes.MESSAGES
            MeshBottomTab.NEARBY -> MeshRoutes.NEARBY
            MeshBottomTab.MAP -> MeshRoutes.MAP
            MeshBottomTab.SOS -> MeshRoutes.SOS
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun finishOnboardingToNearby() {
        viewModel.skipOnboarding {
            navController.navigate(MeshRoutes.NEARBY) {
                popUpTo(MeshRoutes.ONBOARDING_1) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(MeshRoutes.ONBOARDING_1) {
            OnboardingScreen(
                step = 1,
                onContinue = { navController.navigate(MeshRoutes.ONBOARDING_2) },
                onSkip = ::finishOnboardingToNearby
            )
        }

        composable(MeshRoutes.ONBOARDING_2) {
            OnboardingScreen(
                step = 2,
                onContinue = { navController.navigate(MeshRoutes.ONBOARDING_3) },
                onSkip = ::finishOnboardingToNearby
            )
        }

        composable(MeshRoutes.ONBOARDING_3) {
            OnboardingScreen(
                step = 3,
                onContinue = { navController.navigate(MeshRoutes.profileSetup(editing = false)) },
                onSkip = ::finishOnboardingToNearby
            )
        }

        composable(
            route = MeshRoutes.PROFILE_SETUP,
            arguments = listOf(navArgument("editing") {
                type = NavType.BoolType
                defaultValue = false
            })
        ) { backStackEntry ->
            val editing = backStackEntry.arguments?.getBoolean("editing") ?: false
            ProfileSetupScreen(
                profile = profile,
                radioStatus = radioStatus,
                isEditingExisting = editing,
                onBack = { navController.popBackStack() },
                onRefreshPermissions = { viewModel.refreshTelemetry() },
                onSaveIdentity = { name ->
                    viewModel.saveProfile(name, completeOnboarding = true) {
                        if (editing) {
                            navController.popBackStack()
                        } else {
                            navController.navigate(MeshRoutes.NEARBY) {
                                popUpTo(MeshRoutes.ONBOARDING_1) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    }
                }
            )
        }

        composable(MeshRoutes.NEARBY) {
            NearbyMeshScreen(
                peers = allPeers,
                peerCount = peerCount,
                unreadCount = unreadCount,
                isScanning = isScanning,
                onToggleScanning = { viewModel.toggleScanning() },
                onOpenChat = { peerId ->
                    viewModel.markConversationRead(peerId)
                    navController.navigate(MeshRoutes.chatThread(peerId))
                },
                onConnectPeer = { peerId -> viewModel.connectToPeer(peerId) },
                onOpenProfile = { navController.navigate(MeshRoutes.profileSetup(editing = true)) },
                onOpenSettings = { navController.navigate(MeshRoutes.SETTINGS) },
                onSelectTab = ::navigateTopTab
            )
        }

        composable(MeshRoutes.MESSAGES) {
            MessagesScreen(
                conversations = conversations,
                allPeers = allPeers,
                searchQuery = searchQuery,
                unreadCount = unreadCount,
                peerCount = peerCount,
                onSearchQueryChange = viewModel::updateSearchQuery,
                onOpenChat = { peerId ->
                    viewModel.markConversationRead(peerId)
                    navController.navigate(MeshRoutes.chatThread(peerId))
                },
                onCreateGroup = { name, memberIds ->
                    viewModel.createGroup(name, memberIds) { groupId ->
                        navController.navigate(MeshRoutes.chatThread(groupId))
                    }
                },
                onOpenProfile = { navController.navigate(MeshRoutes.profileSetup(editing = true)) },
                onOpenSettings = { navController.navigate(MeshRoutes.SETTINGS) },
                onSelectTab = ::navigateTopTab
            )
        }

        composable(MeshRoutes.MAP) {
            NetworkMapScreen(
                peers = allPeers,
                peerCount = peerCount,
                unreadCount = unreadCount,
                routerStats = routerStats,
                onOpenChat = { peerId ->
                    viewModel.markConversationRead(peerId)
                    navController.navigate(MeshRoutes.chatThread(peerId))
                },
                onOpenProfile = { navController.navigate(MeshRoutes.profileSetup(editing = true)) },
                onOpenSettings = { navController.navigate(MeshRoutes.SETTINGS) },
                onSelectTab = ::navigateTopTab
            )
        }

        composable(MeshRoutes.SOS) {
            EmergencySosScreen(
                alerts = sosAlerts,
                peerCount = peerCount,
                unreadCount = unreadCount,
                batteryPercent = radioStatus.batteryPercent,
                sosStatusMessage = sosStatusMessage,
                onBroadcastSos = { note -> viewModel.broadcastSos(note) },
                onResolveAlert = { alert -> viewModel.resolveSosAlert(alert) },
                onOpenProfile = { navController.navigate(MeshRoutes.profileSetup(editing = true)) },
                onOpenSettings = { navController.navigate(MeshRoutes.SETTINGS) },
                onSelectTab = ::navigateTopTab
            )
        }

        composable(MeshRoutes.SETTINGS) {
            SettingsScreen(
                profile = profile,
                localFingerprint = viewModel.localFingerprint(),
                settings = settings,
                outboxCount = outboxCount,
                seenCacheCount = seenCacheCount,
                attachmentBytes = attachmentBytes,
                onBack = { navController.popBackStack() },
                onEditIdentity = { navController.navigate(MeshRoutes.profileSetup(editing = true)) },
                onBuildQrPayload = viewModel::buildQrPayload,
                onVerifyPeerQr = viewModel::verifyPeerQr,
                onThemeChange = viewModel::updateThemeMode,
                onRelayToggle = viewModel::updateRelayEnabled,
                onBatteryModeChange = viewModel::updateBatteryMode,
                onClearRelayCache = viewModel::clearRelayCache,
                onPanicWipe = {
                    viewModel.panicWipe {
                        navController.navigate(MeshRoutes.ONBOARDING_1) {
                            popUpTo(0) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            )
        }

        composable(
            route = MeshRoutes.CHAT_THREAD,
            arguments = listOf(navArgument("peerId") { type = NavType.StringType })
        ) { backStackEntry ->
            val encodedId = backStackEntry.arguments?.getString("peerId").orEmpty()
            val peerId = Uri.decode(encodedId)
            val peer by viewModel.observePeer(peerId).collectAsStateWithLifecycle(initialValue = null)
            val messages by viewModel.observeMessages(peerId).collectAsStateWithLifecycle(initialValue = emptyList())
            val attachments by viewModel.observeAttachments(peerId).collectAsStateWithLifecycle(initialValue = emptyList())
            val groupMembers by viewModel.observeGroupMembers(peerId).collectAsStateWithLifecycle(initialValue = emptyList())

            ChatThreadScreen(
                peer = peer,
                messages = messages,
                attachments = attachments,
                groupMembers = groupMembers,
                allDirectPeers = allPeers,
                unreadCount = unreadCount,
                onBack = { navController.popBackStack() },
                onSendMessage = { text -> viewModel.sendMessage(peerId, text) },
                onSendAttachment = { uri -> viewModel.sendAttachment(peerId, uri) },
                onToggleVerification = { viewModel.togglePeerVerification(peerId) },
                onAcknowledgeKeyChange = { viewModel.acknowledgeKeyChange(peerId) },
                onAddGroupMember = { memberId -> viewModel.addGroupMember(peerId, memberId) },
                onRemoveGroupMemberAndRotateKey = { memberId ->
                    viewModel.removeGroupMemberAndRotateKey(peerId, memberId)
                },
                onSelectTab = ::navigateTopTab
            )
        }
    }
}
