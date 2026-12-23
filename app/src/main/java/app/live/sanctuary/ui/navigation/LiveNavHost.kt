package app.live.sanctuary.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.live.sanctuary.ui.screens.home.SanctuaryHomeScreen
import app.live.sanctuary.ui.screens.onboarding.OnboardingScreen
import app.live.sanctuary.ui.screens.shield.ShieldScreen
import app.live.sanctuary.ui.screens.vault.VaultScreen
import app.live.sanctuary.ui.screens.wordlife.WordAndLifeScreen
import app.live.sanctuary.ui.state.LiveUiActions
import app.live.sanctuary.ui.state.LiveUiState
import app.live.sanctuary.ui.theme.LiveThemeTokens

enum class SanctuaryTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    SANCTUARY("sanctuary", "Sanctuary", Icons.Rounded.Home),
    SHIELD("shield", "Shield", Icons.Rounded.Shield),
    WORD_LIFE("word_life", "Word & Life", Icons.Rounded.AutoStories),
    VAULT("vault", "Vault", Icons.Rounded.Lock)
}

@Composable
fun LiveNavHost(
    uiState: LiveUiState,
    actions: LiveUiActions,
    modifier: Modifier = Modifier,
    externalTabRequest: SanctuaryTab? = null,
    openPhysicalBibleMode: Boolean = false,
    onConsumeExternalNavigation: () -> Unit = {}
) {
    val colors = LiveThemeTokens.colors
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.bannerMessage, uiState.undoActionLabel) {
        val message = uiState.bannerMessage
        if (!message.isNullOrBlank()) {
            val undoLabel = uiState.undoActionLabel
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = undoLabel,
                duration = if (undoLabel != null) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed && undoLabel != null) {
                actions.onUndoLastDelete()
            }
            actions.onDismissBanner()
        }
    }

    if (uiState.isLoading) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(colors.canvas)
        )
        return
    }

    if (!uiState.preferences.onboardingCompleted) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = colors.canvas,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = colors.ink,
                        contentColor = colors.canvas,
                        actionColor = colors.sageSoft
                    )
                }
            }
        ) { innerPadding ->
            OnboardingScreen(
                uiState = uiState,
                actions = actions,
                modifier = Modifier.padding(innerPadding)
            )
        }
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: SanctuaryTab.SANCTUARY.route
    var openWordInPhysicalMode by remember { mutableStateOf(false) }

    fun navigateToTab(tab: SanctuaryTab) {
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(externalTabRequest, openPhysicalBibleMode) {
        if (openPhysicalBibleMode) {
            openWordInPhysicalMode = true
        }
        if (externalTabRequest != null) {
            navigateToTab(externalTabRequest)
            onConsumeExternalNavigation()
        } else if (openPhysicalBibleMode) {
            navigateToTab(SanctuaryTab.WORD_LIFE)
            onConsumeExternalNavigation()
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas),
        containerColor = colors.canvas,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = colors.ink,
                    contentColor = colors.canvas,
                    actionColor = colors.sageSoft
                )
            }
        },
        bottomBar = {
            Column {
                HorizontalDivider(color = colors.borderSubtle)
                NavigationBar(
                    containerColor = colors.surface,
                    tonalElevation = 0.dp
                ) {
                    SanctuaryTab.entries.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateToTab(tab) },
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = null
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = colors.sageDeep,
                                selectedTextColor = colors.sageDeep,
                                indicatorColor = colors.sageSoft,
                                unselectedIconColor = colors.mutedInk,
                                unselectedTextColor = colors.mutedInk
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = SanctuaryTab.SANCTUARY.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            enterTransition = { fadeIn(animationSpec = tween(200)) },
            exitTransition = { fadeOut(animationSpec = tween(160)) }
        ) {
            composable(SanctuaryTab.SANCTUARY.route) {
                SanctuaryHomeScreen(
                    uiState = uiState,
                    actions = actions,
                    onOpenSurvivalCenter = { navigateToTab(SanctuaryTab.VAULT) },
                    onOpenWordAndLife = { physicalMode ->
                        if (physicalMode) {
                            openWordInPhysicalMode = true
                        }
                        navigateToTab(SanctuaryTab.WORD_LIFE)
                    }
                )
            }
            composable(SanctuaryTab.SHIELD.route) {
                ShieldScreen(
                    uiState = uiState,
                    actions = actions
                )
            }
            composable(SanctuaryTab.WORD_LIFE.route) {
                WordAndLifeScreen(
                    uiState = uiState,
                    actions = actions,
                    initialPhysicalMode = openWordInPhysicalMode,
                    onConsumedInitialMode = { openWordInPhysicalMode = false }
                )
            }
            composable(SanctuaryTab.VAULT.route) {
                VaultScreen(
                    uiState = uiState,
                    actions = actions
                )
            }
        }
    }
}
