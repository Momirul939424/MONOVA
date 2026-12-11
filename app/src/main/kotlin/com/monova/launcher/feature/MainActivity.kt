package com.monova.launcher.feature

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.compose.*
import com.monova.launcher.core.DefaultPalette
import com.monova.launcher.core.MonovaTheme
import com.monova.launcher.core.MonovaViewModel

private val tabs = listOf("home" to "Home", "explore" to "Explore", "editor" to "Editor", "mythemes" to "My Themes", "profile" to "Profile")

class MainActivity : ComponentActivity() {
    private val vm: MonovaViewModel by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val theme by vm.activeTheme.collectAsState()
            MonovaTheme(theme?.palette ?: DefaultPalette, theme?.font ?: "sans") {
                val nav = rememberNavController()
                val route = nav.currentBackStackEntryAsState().value?.destination?.route
                Scaffold(bottomBar = {
                    NavigationBar {
                        tabs.forEach { (r, label) ->
                            NavigationBarItem(selected = route == r, onClick = {
                                nav.navigate(r) { popUpTo("home"); launchSingleTop = true }
                            }, icon = { Text(label.take(1)) }, label = { Text(label, maxLines = 1) })
                        }
                    }
                }) { pad ->
                    NavHost(nav, "home", Modifier.padding(pad)) {
                        composable("home") { HomeTab(vm) }
                        composable("explore") { ExploreTab(vm) { nav.navigate("editor") } }
                        composable("editor") { EditorTab(vm) }
                        composable("mythemes") { MyThemesTab(vm) }
                        composable("profile") { ProfileTab(vm) }
                    }
                }
            }
        }
    }
}
