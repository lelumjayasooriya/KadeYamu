package com.geniusbuild.kadeyamu.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.geniusbuild.kadeyamu.R

// --- HEADER CONFIGURATION (Adjust here to change globally) ---
val HEADER_HEIGHT = 75.dp
val LOGO_WIDTH_FRACTION = 0.4f
val LOGO_CONTENT_SCALE = ContentScale.Crop
// -----------------------------------------------------------

@Composable
fun BrandedHeaderImage(
    modifier: Modifier = Modifier,
    height: Dp = HEADER_HEIGHT,
    logoWidthFraction: Float = LOGO_WIDTH_FRACTION,
    contentScale: ContentScale = LOGO_CONTENT_SCALE
) {
    // Check if the current surface is dark (luminance < 0.5)
    // This works even if the user manually overrides the theme to "dark" in app settings.
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val imageRes = if (isDark) R.drawable.darkmode else R.drawable.lightmode

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height), // Use a fixed height for the container to enable cropping
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = imageRes),
            contentDescription = "KadeYamu",
            modifier = Modifier
                .fillMaxWidth(logoWidthFraction)
                .height(height), // Force the image to match the container height
            contentScale = contentScale
        )
    }
}
