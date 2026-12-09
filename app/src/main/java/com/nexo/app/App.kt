package com.nexo.app

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

data class NavTab(val route: String, val label: String, val icon: ImageVector)

@Composable
fun NexoApp(vm: MainViewModel) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val tabs = remember {
        listOf(
            NavTab("home", "Главная", Icons.Filled.Home),
            NavTab("notes", "Заметки", Icons.Filled.Description),
            NavTab("tasks", "Задачи", Icons.Filled.CheckCircle),
            NavTab("passwords", "Пароли", Icons.Filled.Lock),
            NavTab("folders", "Папки", Icons.Filled.Folder)
        )
    }
    val idArg = listOf(navArgument("id") { type = NavType.LongType })

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (tabs.any { it.route == route }) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    tabs.forEach { t ->
                        NavigationBarItem(
                            selected = route == t.route,
                            onClick = {
                                nav.navigate(t.route) {
                                    popUpTo("home") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(t.icon, t.label) },
                            label = { Text(t.label, fontSize = 11.sp) }
                        )
                    }
                }
            }
        }
    ) { pad ->
        NavHost(nav, startDestination = "home", modifier = Modifier.padding(pad)) {
            composable("home") { HomeScreen(vm, nav) }
            composable("notes") { NotesScreen(vm, nav) }
            composable("tasks") { TasksScreen(vm, nav) }
            composable("passwords") { PasswordsScreen(vm, nav) }
            composable("folders") { FoldersScreen(vm, nav) }
            composable("note/{id}", arguments = idArg) { NoteEditor(vm, nav, it.arguments?.getLong("id") ?: 0L) }
            composable("task/{id}", arguments = idArg) { TaskEditor(vm, nav, it.arguments?.getLong("id") ?: 0L) }
            composable("pass/{id}", arguments = idArg) { PasswordEditor(vm, nav, it.arguments?.getLong("id") ?: 0L) }
            composable("folder/{id}", arguments = idArg) { FolderViewScreen(vm, nav, it.arguments?.getLong("id") ?: 0L) }
            composable("folder_edit/{id}", arguments = idArg) { FolderEditor(vm, nav, it.arguments?.getLong("id") ?: 0L) }
        }
    }
}
