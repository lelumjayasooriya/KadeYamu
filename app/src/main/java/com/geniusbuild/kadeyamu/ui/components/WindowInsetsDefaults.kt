package com.geniusbuild.kadeyamu.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.union
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.runtime.Composable

/**
 * Scaffold content insets that also clear a display cutout.
 *
 * enableEdgeToEdge() puts the window in LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES (ALWAYS from
 * API 30), so the window draws into the cutout. [ScaffoldDefaults.contentWindowInsets] covers
 * only the system bars, which in portrait already contains the cutout but in landscape leaves
 * content running underneath the notch.
 */
val scaffoldContentWindowInsets: WindowInsets
    @Composable get() = ScaffoldDefaults.contentWindowInsets.union(WindowInsets.displayCutout)
