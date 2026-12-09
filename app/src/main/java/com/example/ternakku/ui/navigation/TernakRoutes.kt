package com.example.ternakku.ui.navigation

import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hierarchy

internal object TernakRoutes {
    const val ROOT = "ternakku"
    const val SESSION = "session"
    const val AUTH = "auth"
    const val LOGIN = "login"
    const val MAIN = "main"
    const val KATALOG = "katalog"
    const val HEWAN_BARU = "hewan-baru"
    const val HEWAN_DETAIL = "hewan/{id}"
    const val HEWAN_EDIT = "hewan/{id}/ubah"
    const val HEWAN_ID = "id"

    fun detail(id: Int) = "hewan/$id"
    fun edit(id: Int) = "hewan/$id/ubah"
}

internal fun NavController.showSessionGraph(session: SessionState, restartMain: Boolean = false) {
    val target = when (session) {
        SessionState.Loading -> return
        SessionState.StorageError -> TernakRoutes.SESSION
        SessionState.SignedOut -> TernakRoutes.AUTH
        is SessionState.SignedIn -> TernakRoutes.MAIN
    }
    if (!restartMain && currentDestination?.hierarchy?.any { it.route == target } == true) return

    navigate(target) {
        // Sisakan root saja. Halaman dan ViewModel dari sesi sebelumnya ikut dilepas.
        popUpTo(TernakRoutes.ROOT) { inclusive = false }
        launchSingleTop = true
    }
}
