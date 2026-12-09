package com.example.ternakku.ui.navigation

import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.createGraph
import androidx.navigation.navArgument
import com.example.ternakku.AppContainer
import com.example.ternakku.data.repository.KatalogRepository
import com.example.ternakku.ui.Retry
import com.example.ternakku.ui.TernakScreen
import com.example.ternakku.ui.katalog.DetailHewanRoute
import com.example.ternakku.ui.katalog.DetailHewanViewModel
import com.example.ternakku.ui.katalog.FormHewanRoute
import com.example.ternakku.ui.katalog.FormHewanViewModel
import com.example.ternakku.ui.katalog.KatalogRoute
import com.example.ternakku.ui.katalog.KatalogViewModel
import com.example.ternakku.ui.login.LoginRoute
import com.example.ternakku.ui.login.LoginViewModel

@Composable
internal fun TernakNavHost(container: AppContainer) {
    val session: SessionViewModel = viewModel(
        factory = viewModelFactory { initializer { SessionViewModel(container.auth) } },
    )
    val sessionState = session.state.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    var previousSessionId by rememberSaveable { mutableStateOf<String?>(null) }

    // Gunakan grafik yang sama saat state sesi berubah atau layar direkomposisi.
    val graph = remember(navController, container, session, sessionState) {
        navController.createGraph(startDestination = TernakRoutes.SESSION, route = TernakRoutes.ROOT) {
            composable(TernakRoutes.SESSION) {
                SessionScreen(sessionState.value, session::observeSession)
            }
            navigation(startDestination = TernakRoutes.LOGIN, route = TernakRoutes.AUTH) {
                composable(TernakRoutes.LOGIN) {
                    val current = sessionState.value
                    if (current == SessionState.SignedOut) {
                        val model: LoginViewModel = viewModel(
                            factory = viewModelFactory { initializer { LoginViewModel(container.auth) } },
                        )
                        LoginRoute(model)
                    } else {
                        SessionScreen(current, session::observeSession)
                    }
                }
            }
            addCatalogGraph(navController, container, session, sessionState)
        }
    }

    NavHost(navController = navController, graph = graph)
    val current = sessionState.value
    LaunchedEffect(navController, current) {
        val newId = (current as? SessionState.SignedIn)?.sessionId
        val restartMain = newId != null && previousSessionId != null && previousSessionId != newId
        navController.showSessionGraph(current, restartMain)
        when (current) {
            is SessionState.SignedIn -> previousSessionId = current.sessionId
            SessionState.SignedOut -> previousSessionId = null
            else -> Unit
        }
    }
}

private fun NavGraphBuilder.addCatalogGraph(
    navController: NavHostController,
    container: AppContainer,
    session: SessionViewModel,
    sessionState: State<SessionState>,
) {
    fun NavGraphBuilder.catalogDestination(
        route: String,
        arguments: List<NamedNavArgument> = emptyList(),
        content: @Composable (NavBackStackEntry, KatalogRepository, String) -> Unit,
    ) {
        composable(route, arguments = arguments) { entry ->
            val current = sessionState.value
            if (current is SessionState.SignedIn) {
                val owner = remember(entry) { navController.getBackStackEntry(TernakRoutes.MAIN) }
                val catalog: CatalogGraphViewModel = viewModel(
                    viewModelStoreOwner = owner,
                    key = current.sessionId,
                    factory = viewModelFactory {
                        initializer { CatalogGraphViewModel(container.createKatalogRepository()) }
                    },
                )
                content(entry, catalog.repository, current.sessionId)
            } else {
                SessionScreen(current, session::observeSession)
            }
        }
    }

    val idArgument = navArgument(TernakRoutes.HEWAN_ID) { type = NavType.IntType }
    navigation(startDestination = TernakRoutes.KATALOG, route = TernakRoutes.MAIN) {
        catalogDestination(TernakRoutes.KATALOG) { _, repository, sessionId ->
            val model: KatalogViewModel = viewModel(
                key = sessionId,
                factory = viewModelFactory { initializer { KatalogViewModel(repository) } },
            )
            KatalogRoute(
                viewModel = model,
                onAdd = { navController.navigate(TernakRoutes.HEWAN_BARU) },
                onOpen = { id -> navController.navigate(TernakRoutes.detail(id)) },
                onLogout = session::logout,
            )
        }
        catalogDestination(TernakRoutes.HEWAN_BARU) { _, repository, sessionId ->
            val model: FormHewanViewModel = viewModel(
                key = sessionId,
                factory = viewModelFactory { initializer { FormHewanViewModel(repository, savedState = createSavedStateHandle()) } },
            )
            FormHewanRoute(model, editing = false, onBack = { navController.popBackStack() })
        }
        catalogDestination(TernakRoutes.HEWAN_DETAIL, arguments = listOf(idArgument)) { entry, repository, sessionId ->
            val id = requireNotNull(entry.arguments).getInt(TernakRoutes.HEWAN_ID)
            val model: DetailHewanViewModel = viewModel(
                key = sessionId,
                factory = viewModelFactory { initializer { DetailHewanViewModel(repository, id) } },
            )
            DetailHewanRoute(
                viewModel = model,
                onBack = { navController.popBackStack() },
                onEdit = { navController.navigate(TernakRoutes.edit(id)) },
            )
        }
        catalogDestination(TernakRoutes.HEWAN_EDIT, arguments = listOf(idArgument)) { entry, repository, sessionId ->
            val id = requireNotNull(entry.arguments).getInt(TernakRoutes.HEWAN_ID)
            val model: FormHewanViewModel = viewModel(
                key = sessionId,
                factory = viewModelFactory { initializer { FormHewanViewModel(repository, id) } },
            )
            FormHewanRoute(model, editing = true, onBack = { navController.popBackStack() })
        }
    }
}

@Composable
private fun SessionScreen(state: SessionState, onRetry: () -> Unit) {
    TernakScreen("TernakKU") {
        if (state == SessionState.StorageError) {
            Retry("Sesi tidak dapat dibaca dari penyimpanan.", onRetry)
        } else {
            CircularProgressIndicator()
        }
    }
}

private class CatalogGraphViewModel(val repository: KatalogRepository) : ViewModel()
