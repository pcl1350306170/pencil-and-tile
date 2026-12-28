package com.simplegamegen.sudoku.ui.components

import android.app.Activity
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Landscape hands the whole screen to the board: the system bars slide away and screens drop their
 * header. Returns whether that is in force, so callers can lay out accordingly. Rotating back to
 * portrait brings everything back.
 */
@Composable
fun LandscapeImmersive(): Boolean {
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val context = LocalContext.current
    val view = LocalView.current
    LaunchedEffect(landscape, view) {
        val window = (context as? Activity)?.window ?: return@LaunchedEffect
        val bars = WindowInsetsControllerCompat(window, view)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (landscape) bars.hide(WindowInsetsCompat.Type.systemBars()) else bars.show(WindowInsetsCompat.Type.systemBars())
    }
    return landscape
}
