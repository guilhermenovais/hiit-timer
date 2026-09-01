package com.hiittimer.app.ui.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

object NavRoutes {
    const val CONFIGURE = "configure"
}

@Composable
fun HiitTimerNavHost(navController: NavHostController = rememberNavController()) {
    NavHost(navController = navController, startDestination = NavRoutes.CONFIGURE) {
        composable(NavRoutes.CONFIGURE) {
            Box(modifier = androidx.compose.ui.Modifier.fillMaxSize())
        }
    }
}
