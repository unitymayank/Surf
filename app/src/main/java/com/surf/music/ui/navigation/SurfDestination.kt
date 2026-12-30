package com.surf.music.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector

enum class SurfDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val showInPrimaryBar: Boolean = false,
    val showInRail: Boolean = true
) {
    HOME("home", "Home", Icons.Rounded.Home, showInPrimaryBar = true),
    EXPLORE("explore", "Explore", Icons.Rounded.Explore, showInPrimaryBar = true),
    SEARCH("search", "Search", Icons.Rounded.Search, showInPrimaryBar = true),
    LIBRARY("library", "Library", Icons.Rounded.LibraryMusic, showInPrimaryBar = true),
    AUDIO_LAB("audio_lab", "Audio Lab", Icons.Rounded.Equalizer, showInPrimaryBar = true),
    DOWNLOADS("downloads", "Downloads", Icons.Rounded.Download),
    STATS("stats", "Stats", Icons.Rounded.AutoGraph),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings),
    DETAIL("detail", "Detail", Icons.Rounded.Album, showInPrimaryBar = false, showInRail = false);

    companion object {
        val primaryItems: List<SurfDestination> = entries.filter { it.showInPrimaryBar }
        val railItems: List<SurfDestination> = entries.filter { it.showInRail }
    }
}
