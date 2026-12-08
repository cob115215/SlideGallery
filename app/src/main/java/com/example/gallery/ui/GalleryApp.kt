package com.example.origin.gallery.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.origin.gallery.di.AppContainer
import com.example.origin.gallery.domain.model.Photo
import com.example.origin.gallery.ui.detail.DetailRoute
import com.example.origin.gallery.ui.gallery.GalleryRoute
import com.example.origin.gallery.ui.settings.SettingsRoute
import com.example.origin.gallery.ui.slideshow.SlideshowRoute
import com.example.origin.gallery.ui.theme.OriginTheme
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Composable
fun GalleryApp(container: AppContainer, onFinish: () -> Unit) {
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { container.settingsRepository.initialize() }
    OriginTheme(settings) {
        val navController = rememberNavController()
        Surface(Modifier.fillMaxSize()) {
            NavHost(navController, startDestination = "gallery") {
                composable("gallery") {
                    GalleryRoute(
                        repository = container.mediaRepository,
                        onOpen = { photos, index -> navController.navigate(detailPath(photos, index)) },
                        onSlideshow = { photos, index -> navController.navigate(slideshowPath(photos, index)) },
                        onSettings = { navController.navigate("settings") }
                    )
                }
                composable(
                    "detail?photos={photos}&index={index}",
                    arguments = listOf(navArgument("photos") { nullable = true }, navArgument("index") { defaultValue = 0 })
                ) { entry ->
                    val photos = entry.arguments?.getString("photos")?.let { Json.decodeFromString<List<Photo>>(it) } ?: emptyList()
                    DetailRoute(
                        photos = photos,
                        startIndex = entry.arguments?.getInt("index") ?: 0,
                        onBack = { navController.popBackStack() },
                        onSlideshow = { index -> navController.navigate(slideshowPath(photos, index)) }
                    )
                }
                composable(
                    "slideshow?photos={photos}&index={index}",
                    arguments = listOf(navArgument("photos") { nullable = true }, navArgument("index") { defaultValue = 0 })
                ) { entry ->
                    val photos = entry.arguments?.getString("photos")?.let { Json.decodeFromString<List<Photo>>(it) } ?: emptyList()
                    SlideshowRoute(
                        photos = photos,
                        startIndex = entry.arguments?.getInt("index") ?: 0,
                        settings = settings,
                        settingsRepository = container.settingsRepository,
                        onExit = { navController.popBackStack() }
                    )
                }
                composable("settings") {
                    SettingsRoute(settings, container.settingsRepository) { navController.popBackStack() }
                }
            }
        }
    }
}

fun detailPath(photos: List<Photo>, index: Int): String = "detail?photos=${Json.encodeToString(photos)}&index=$index"
fun slideshowPath(photos: List<Photo>, index: Int): String = "slideshow?photos=${Json.encodeToString(photos)}&index=$index"
