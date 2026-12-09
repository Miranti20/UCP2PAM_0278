package com.example.ternakku.ui.navigation

import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.createGraph
import androidx.navigation.navArgument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [28])
class SessionNavigationTest {
    private lateinit var nav: NavHostController

    @Before
    fun setUp() {
        nav = NavHostController(RuntimeEnvironment.getApplication())
        nav.navigatorProvider.addNavigator(ComposeNavigator())
        nav.graph = nav.createGraph(startDestination = TernakRoutes.SESSION, route = TernakRoutes.ROOT) {
            composable(TernakRoutes.SESSION) {}
            navigation(startDestination = TernakRoutes.LOGIN, route = TernakRoutes.AUTH) {
                composable(TernakRoutes.LOGIN) {}
            }
            navigation(startDestination = TernakRoutes.KATALOG, route = TernakRoutes.MAIN) {
                composable(TernakRoutes.KATALOG) {}
                composable(
                    TernakRoutes.HEWAN_DETAIL,
                    arguments = listOf(navArgument(TernakRoutes.HEWAN_ID) { type = NavType.IntType }),
                ) {}
            }
        }
    }

    @Test
    fun loginPopsAuthAndBackCannotReturnToLogin() {
        nav.showSessionGraph(SessionState.SignedOut)
        assertEquals(TernakRoutes.LOGIN, nav.currentDestination?.route)
        nav.showSessionGraph(SessionState.SignedIn("sesi-1"))
        assertEquals(TernakRoutes.KATALOG, nav.currentDestination?.route)
        assertThrows(IllegalArgumentException::class.java) { nav.getBackStackEntry(TernakRoutes.AUTH) }
        assertNull(nav.previousBackStackEntry)
        assertFalse(nav.popBackStack())
    }

    @Test
    fun expiredSessionDiscardsCatalogHistoryBeforeReturningToLogin() {
        nav.showSessionGraph(SessionState.SignedIn("sesi-1"))
        nav.navigate(TernakRoutes.detail(7))
        assertEquals(TernakRoutes.HEWAN_DETAIL, nav.currentDestination?.route)

        nav.showSessionGraph(SessionState.SignedOut)
        assertEquals(TernakRoutes.LOGIN, nav.currentDestination?.route)
        assertThrows(IllegalArgumentException::class.java) { nav.getBackStackEntry(TernakRoutes.MAIN) }
        assertNull(nav.previousBackStackEntry)
        nav.showSessionGraph(SessionState.SignedIn("sesi-2"))
        assertEquals(TernakRoutes.KATALOG, nav.currentDestination?.route)
    }

    @Test
    fun unchangedSessionKeepsCurrentCatalogDestination() {
        val active = SessionState.SignedIn("sesi-1")
        nav.showSessionGraph(active)
        nav.navigate(TernakRoutes.detail(7))
        nav.showSessionGraph(SessionState.Loading)
        nav.showSessionGraph(active)
        assertEquals(TernakRoutes.HEWAN_DETAIL, nav.currentDestination?.route)
        nav.showSessionGraph(SessionState.SignedIn("sesi-2"), restartMain = true)
        assertEquals(TernakRoutes.KATALOG, nav.currentDestination?.route)
    }
}
