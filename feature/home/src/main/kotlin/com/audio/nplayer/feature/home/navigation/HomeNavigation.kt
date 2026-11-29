package com.audio.nplayer.feature.home.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.audio.nplayer.feature.home.HomeNavigation
import com.audio.nplayer.feature.home.HomeRoute
import kotlinx.serialization.Serializable

@Serializable data object HomeDestination

fun NavGraphBuilder.homeScreen(navigation: HomeNavigation) {
    composable<HomeDestination> { HomeRoute(navigation) }
}
