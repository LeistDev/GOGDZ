package io.github.leistdev.gogdz.app.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import io.github.leistdev.gogdz.app.AppContainer
import io.github.leistdev.gogdz.ui.screens.about.AboutScreen
import io.github.leistdev.gogdz.ui.screens.downloads.DownloadedTextbooksScreen
import io.github.leistdev.gogdz.ui.screens.favorites.FavoritesScreen
import io.github.leistdev.gogdz.ui.screens.grades.GradesScreen
import io.github.leistdev.gogdz.ui.screens.home.HomeScreen
import io.github.leistdev.gogdz.ui.screens.settings.SettingsScreen
import io.github.leistdev.gogdz.ui.screens.subjects.SubjectsScreen
import io.github.leistdev.gogdz.ui.screens.task.TaskScreen
import io.github.leistdev.gogdz.ui.screens.textbook.TextbookScreen
import io.github.leistdev.gogdz.ui.screens.textbooks.TextbooksScreen

@Composable
fun GogdzNavHost(container: AppContainer) {
    val navController = rememberSwipeDismissableNavController()

    SwipeDismissableNavHost(
        navController = navController,
        startDestination = Routes.HOME,
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                container = container,
                onOpenSource = { sourceId -> navController.navigate(Routes.grades(sourceId)) },
                onOpenTextbook = { textbookId -> navController.navigate(Routes.textbook(textbookId)) },
                onOpenTask = { textbookId, taskId ->
                    navController.navigate(Routes.task(textbookId, taskId))
                },
                onOpenFavorites = { navController.navigate(Routes.FAVORITES) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenAbout = { navController.navigate(Routes.ABOUT) },
            )
        }

        composable(
            route = Routes.GRADES,
            arguments = listOf(navArgument(Routes.ARG_SOURCE_ID) { type = NavType.StringType }),
        ) { entry ->
            val sourceId = entry.arguments?.getString(Routes.ARG_SOURCE_ID).orEmpty()
            GradesScreen(
                container = container,
                sourceId = sourceId,
                onBack = { navController.popBackStack() },
                onOpenSubject = { source, gradeId ->
                    navController.navigate(Routes.subjects(source, gradeId))
                },
            )
        }

        composable(
            route = Routes.SUBJECTS,
            arguments = listOf(
                navArgument(Routes.ARG_SOURCE_ID) { type = NavType.StringType },
                navArgument(Routes.ARG_GRADE_ID) { type = NavType.StringType },
            ),
        ) { entry ->
            val sourceId = entry.arguments?.getString(Routes.ARG_SOURCE_ID).orEmpty()
            val gradeId = entry.arguments?.getString(Routes.ARG_GRADE_ID).orEmpty()
            SubjectsScreen(
                container = container,
                sourceId = sourceId,
                gradeId = gradeId,
                onBack = { navController.popBackStack() },
                onOpenTextbooks = { source, grade, subject ->
                    navController.navigate(Routes.textbooks(source, grade, subject))
                },
            )
        }

        composable(
            route = Routes.TEXTBOOKS,
            arguments = listOf(
                navArgument(Routes.ARG_SOURCE_ID) { type = NavType.StringType },
                navArgument(Routes.ARG_GRADE_ID) { type = NavType.StringType },
                navArgument(Routes.ARG_SUBJECT_ID) { type = NavType.StringType },
            ),
        ) { entry ->
            val sourceId = entry.arguments?.getString(Routes.ARG_SOURCE_ID).orEmpty()
            val gradeId = entry.arguments?.getString(Routes.ARG_GRADE_ID).orEmpty()
            val subjectId = entry.arguments?.getString(Routes.ARG_SUBJECT_ID).orEmpty()
            TextbooksScreen(
                container = container,
                sourceId = sourceId,
                gradeId = gradeId,
                subjectId = subjectId,
                onBack = { navController.popBackStack() },
                onOpenTextbook = { textbookId ->
                    navController.navigate(Routes.textbook(textbookId))
                },
            )
        }

        composable(
            route = Routes.TEXTBOOK,
            arguments = listOf(navArgument(Routes.ARG_TEXTBOOK_ID) { type = NavType.StringType }),
        ) { entry ->
            val textbookId = RouteCodec.decode(entry.arguments?.getString(Routes.ARG_TEXTBOOK_ID).orEmpty())
            TextbookScreen(
                container = container,
                textbookId = textbookId,
                onBack = { navController.popBackStack() },
                onOpenTask = { textbook, task -> navController.navigate(Routes.task(textbook, task)) },
            )
        }

        composable(
            route = Routes.TASK,
            arguments = listOf(
                navArgument(Routes.ARG_TEXTBOOK_ID) { type = NavType.StringType },
                navArgument(Routes.ARG_TASK_ID) { type = NavType.StringType },
            ),
        ) { entry ->
            val textbookId = RouteCodec.decode(entry.arguments?.getString(Routes.ARG_TEXTBOOK_ID).orEmpty())
            val taskId = RouteCodec.decode(entry.arguments?.getString(Routes.ARG_TASK_ID).orEmpty())
            TaskScreen(
                container = container,
                textbookId = textbookId,
                taskId = taskId,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.FAVORITES) {
            FavoritesScreen(
                container = container,
                onBack = { navController.popBackStack() },
                onOpenTextbook = { textbookId -> navController.navigate(Routes.textbook(textbookId)) },
                onOpenTask = { textbookId, taskId ->
                    navController.navigate(Routes.task(textbookId, taskId))
                },
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                container = container,
                onBack = { navController.popBackStack() },
                onOpenDownloads = { navController.navigate(Routes.DOWNLOADS) },
                onOpenAbout = { navController.navigate(Routes.ABOUT) },
            )
        }

        composable(Routes.DOWNLOADS) {
            DownloadedTextbooksScreen(
                container = container,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.ABOUT) {
            AboutScreen(
                sources = container.sourceRegistry.sources(),
                onBack = { navController.popBackStack() },
            )
        }
    }
}
