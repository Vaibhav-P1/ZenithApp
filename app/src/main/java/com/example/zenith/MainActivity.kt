package com.example.zenith

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.zenith.ui.components.ZenithBottomNav
import com.example.zenith.ui.navigation.ZenithNavGraph
import com.example.zenith.ui.theme.ZenithBlack
import com.example.zenith.ui.theme.ZenithTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            ZenithTheme {

                // rememberNavController — creates and remembers the nav controller
                // across recompositions. This is the brain of navigation.
                val navController = rememberNavController()

                // currentBackStackEntryAsState — observes the back stack as State.
                // Whenever navigation happens, currentRoute updates and the bottom
                // nav recomposes to show the correct selected item.
                val currentBackStack by navController.currentBackStackEntryAsState()
                val currentRoute = currentBackStack?.destination?.route

                // Scaffold handles the relationship between content and bottom bar.
                // It ensures the nav bar floats over content without pushing it up.
                androidx.compose.material3.Scaffold(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ZenithBlack),
                    containerColor = ZenithBlack,

                    bottomBar = {
                        ZenithBottomNav(
                            currentRoute = currentRoute,
                            onNavigate   = { route ->
                                navController.navigate(route) {
                                    // popUpTo removes back stack entries so pressing
                                    // back from any tab goes to Home, not the previous tab
                                    popUpTo(navController.graph.startDestinationId) {
                                        saveState = true    // remember scroll position etc
                                    }
                                    launchSingleTop = true  // don't create duplicate screens
                                    restoreState    = true  // restore saved state on reselect
                                }
                            }
                        )
                    }
                ) { innerPadding ->

                    // innerPadding contains the bottom bar height.
                    // We pass it to NavGraph so HomeScreen content
                    // doesn't hide behind the glass bar.
                    ZenithNavGraph(
                        navController = navController,
                        modifier      = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}