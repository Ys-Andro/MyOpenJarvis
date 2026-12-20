package com.example.jarvisai.ui.theme

import androidx.compose.ui.unit.dp

/**
 * Centralized spacing scale (4.dp baseline grid).
 */
object JarvisSpacing {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val section = 14.dp
    val screenHorizontal = 16.dp
    val screenVertical = 14.dp
    val maxContentWidth = 720.dp
}

/**
 * Centralized corner radius tokens.
 */
object JarvisRadii {
    val xs = 6.dp
    val sm = 10.dp
    val md = 14.dp
    val lg = 18.dp
    val xl = 24.dp
    val pill = 999.dp
}

/**
 * Centralized elevation tokens.
 */
object JarvisElevation {
    val none = 0.dp
    val subtle = 1.dp
    val card = 2.dp
    val floating = 6.dp
    val sheet = 8.dp
}

/**
 * Centralized sizing tokens (including strict 48.dp touch target compliance).
 */
object JarvisSizes {
    val minTouchTarget = 48.dp
    val iconXs = 14.dp
    val iconSm = 16.dp
    val iconMd = 20.dp
    val iconLg = 24.dp
    val iconContainerSm = 34.dp
    val iconContainerMd = 40.dp
    val avatarSm = 32.dp
    val statusDot = 7.dp
    val borderThin = 0.75.dp
    val border = 1.dp
    val borderActive = 1.5.dp
    val buttonHeight = 48.dp
}

/**
 * Centralized motion durations for restrained, cohesive micro-animations.
 */
object JarvisMotion {
    const val fastMs = 150
    const val standardMs = 220
    const val gentleMs = 320
}
