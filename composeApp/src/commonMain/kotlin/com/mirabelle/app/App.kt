package com.mirabelle.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.savedstate.serialization.SavedStateConfiguration
import com.mirabelle.app.i18n.AppEnvironment
import com.mirabelle.app.i18n.LanguageState
import com.mirabelle.app.navigation.*
import com.mirabelle.app.theme.Background
import com.mirabelle.app.theme.MirabelleTheme
import com.mirabelle.app.ui.auth.AuthLoadingScreen
import com.mirabelle.app.ui.auth.AuthSessionViewModel
import com.mirabelle.app.ui.auth.LoginScreen
import com.mirabelle.app.ui.components.MirabelleBottomBar
import com.mirabelle.app.ui.components.MirabelleSidebar
import com.mirabelle.shared.usecase.GetUserSettingsUseCase
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

// Serialization config for NavKey (required on KMP for saved state restoration)
val navSavedStateConfig = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(Route.RecipeList::class, Route.RecipeList.serializer())
            subclass(Route.RecipeImages::class, Route.RecipeImages.serializer())
            subclass(Route.ShoppingList::class, Route.ShoppingList.serializer())
            subclass(Route.WineCellar::class, Route.WineCellar.serializer())
            subclass(Route.DrinkCellar::class, Route.DrinkCellar.serializer())
            subclass(Route.CocktailList::class, Route.CocktailList.serializer())
            subclass(Route.Settings::class, Route.Settings.serializer())
            subclass(Route.IngredientManagement::class, Route.IngredientManagement.serializer())
            subclass(Route.MeasurementTokens::class, Route.MeasurementTokens.serializer())
            subclass(Route.RecipeDetail::class, Route.RecipeDetail.serializer())
            subclass(Route.WineDetail::class, Route.WineDetail.serializer())
            subclass(Route.DrinkDetail::class, Route.DrinkDetail.serializer())
            subclass(Route.CocktailDetail::class, Route.CocktailDetail.serializer())
            subclass(Route.RecipeCooking::class, Route.RecipeCooking.serializer())
            subclass(Route.DinnerCooking::class, Route.DinnerCooking.serializer())
            subclass(Route.RecipeForm::class, Route.RecipeForm.serializer())
            subclass(Route.WineForm::class, Route.WineForm.serializer())
            subclass(Route.DrinkForm::class, Route.DrinkForm.serializer())
            subclass(Route.CocktailForm::class, Route.CocktailForm.serializer())
            subclass(Route.DinnerList::class, Route.DinnerList.serializer())
            subclass(Route.DinnerDetail::class, Route.DinnerDetail.serializer())
            subclass(Route.DinnerForm::class, Route.DinnerForm.serializer())
        }
    }
}

@Composable
fun App() {
    AppEnvironment {
        MirabelleTheme {
            val authViewModel: AuthSessionViewModel = koinViewModel()
            val getUserSettings: GetUserSettingsUseCase = koinInject()
            val authState by authViewModel.state.collectAsState()
            val onManageAccount =
                com.mirabelle.app.platform.rememberAccountManagementAction(
                    authState.accountManagementUrl
                )
            LaunchedEffect(authState.authorizationUrlToOpen) {
                authState.authorizationUrlToOpen?.let { url ->
                    runCatching { com.mirabelle.app.auth.ExternalUrlLauncher.open(url) }
                        .onSuccess { authViewModel.markAuthorizationUrlOpened() }
                        .onFailure { authViewModel.browserLaunchFailed() }
                }
            }
            var isLanguageReady by remember { mutableStateOf(false) }

            LaunchedEffect(authState.isLoading, authState.isAuthenticated, authState.accountKey) {
                isLanguageReady = false
                if (authState.isAuthenticated) {
                    runCatching { getUserSettings() }
                        .onSuccess { LanguageState.selectCode(it.language) }
                        .onFailure { LanguageState.reset() }
                    isLanguageReady = true
                } else if (!authState.isLoading) {
                    LanguageState.reset()
                    isLanguageReady = true
                }
            }

            if (authState.isLoading || !isLanguageReady) {
                AuthLoadingScreen()
                return@MirabelleTheme
            }

            if (!authState.isAuthenticated) {
                LoginScreen(state = authState, viewModel = authViewModel)
                return@MirabelleTheme
            }

            if (authState.hosted && authState.error != null) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = authViewModel::dismissError,
                    title = { androidx.compose.material3.Text("Connection to Mirabelle") },
                    text = { androidx.compose.material3.Text(authState.error.orEmpty()) },
                    confirmButton = {
                        androidx.compose.material3.TextButton(onClick = authViewModel::startOidc) {
                            androidx.compose.material3.Text("Sign in again")
                        }
                    },
                    dismissButton = {
                        androidx.compose.material3.TextButton(
                            onClick = authViewModel::dismissError
                        ) {
                            androidx.compose.material3.Text("Keep editing")
                        }
                    },
                )
            }
            key(authState.accountKey) {
                val accountStore = remember { ViewModelStore() }
                val accountOwner =
                    remember(accountStore) {
                        object : ViewModelStoreOwner {
                            override val viewModelStore = accountStore
                        }
                    }
                DisposableEffect(accountStore) { onDispose { accountStore.clear() } }
                CompositionLocalProvider(LocalViewModelStoreOwner provides accountOwner) {
                    val initialBrowserBackStack = remember {
                        (initialBrowserRoute() ?: Route.RecipeList).browserBackStack()
                    }
                    val backStack =
                        rememberNavBackStack(navSavedStateConfig, initialBrowserBackStack.last())
                    LaunchedEffect(Unit) {
                        if (initialBrowserBackStack.size > 1) {
                            backStack.clear()
                            initialBrowserBackStack.forEach { backStack.add(it) }
                        }
                    }
                    LaunchedEffect(backStack.lastOrNull()) {
                        (backStack.lastOrNull() as? Route)?.let { replaceBrowserRoute(it) }
                    }
                    BrowserRouteObserver { route ->
                        if (route != backStack.lastOrNull()) {
                            backStack.clear()
                            route.browserBackStack().forEach { backStack.add(it) }
                        }
                    }
                    val currentTopLevelRoute: Route by remember {
                        derivedStateOf {
                            ((backStack.lastOrNull() as? Route) ?: Route.RecipeList).topLevelRoute()
                        }
                    }
                    BoxWithConstraints(
                        Modifier.fillMaxSize().background(Background).statusBarsPadding()
                    ) {
                        val isDesktop = maxWidth >= 900.dp

                        if (isDesktop) {
                            // ── Desktop: sidebar + content ──
                            Row(Modifier.fillMaxSize()) {
                                MirabelleSidebar(
                                    currentRoute = currentTopLevelRoute,
                                    onManageAccount = onManageAccount,
                                    onTabSelected = { route ->
                                        // Replace stack with new top-level tab
                                        backStack.clear()
                                        backStack.add(route)
                                    },
                                )
                                Column(Modifier.weight(1f).fillMaxHeight()) {
                                    Box(Modifier.weight(1f).fillMaxWidth()) {
                                        AppNavHost(
                                            backStack,
                                            onLogout = authViewModel::logout,
                                            onManageAccount = onManageAccount,
                                        )
                                    }
                                }
                            }
                        } else {
                            // ── Mobile: content + bottom bar ──
                            Column(Modifier.fillMaxSize()) {
                                Box(Modifier.weight(1f).fillMaxWidth()) {
                                    AppNavHost(
                                        backStack,
                                        onLogout = authViewModel::logout,
                                        onManageAccount = onManageAccount,
                                    )
                                }
                                MirabelleBottomBar(
                                    currentRoute = currentTopLevelRoute,
                                    onTabSelected = { route ->
                                        backStack.clear()
                                        backStack.add(route)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun Route.topLevelRoute(): Route =
    when (this) {
        is Route.RecipeList,
        is Route.RecipeDetail,
        is Route.RecipeCooking,
        is Route.RecipeForm -> Route.RecipeList
        is Route.ShoppingList -> Route.ShoppingList
        is Route.WineCellar,
        is Route.WineDetail,
        is Route.WineForm -> Route.WineCellar
        is Route.DrinkCellar,
        is Route.DrinkDetail,
        is Route.DrinkForm -> Route.DrinkCellar
        is Route.CocktailList,
        is Route.CocktailDetail,
        is Route.CocktailForm -> Route.CocktailList
        is Route.DinnerList,
        is Route.DinnerDetail,
        is Route.DinnerCooking,
        is Route.DinnerForm -> Route.DinnerList
        is Route.Settings,
        is Route.RecipeImages,
        is Route.IngredientManagement,
        is Route.MeasurementTokens -> Route.Settings
    }
