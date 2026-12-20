package com.example.jarvisai.ui.theme

import androidx.compose.ui.graphics.Color

// ==================================================
// JARVIS AI 3.0 — OBSIDIAN & ELECTRIC CYAN PALETTE
// Refined contrast tiers, restrained glows, crisp legibility
// ==================================================

// Backgrounds & Elevation Surfaces
val JarvisBlack = Color(0xFF04060A)             // Deepest canvas black
val JarvisBackground = Color(0xFF070A10)        // Primary app canvas
val JarvisSurface = Color(0xFF0E131D)           // Default card / container surface
val JarvisSurfaceElevated = Color(0xFF141B29)   // Elevated surface (bars, dialogs, sheets)
val JarvisSurfaceVariant = Color(0xFF1A2233)    // Inputs, chips, subtle tonal fills
val JarvisSurfaceHover = Color(0xFF202A3E)      // Interactive highlight fill

// Electric Cyan Brand Identity
val JarvisPrimary = Color(0xFF00DCF5)           // Refined Electric Cyan
val JarvisPrimaryLight = Color(0xFF7CEEFF)      // Subtle highlight tint
val JarvisPrimaryDark = Color(0xFF00A6CC)       // Deeper accent blue
val JarvisPrimaryContainer = Color(0xFF082A36)  // Soft cyan container fill
val JarvisOnPrimary = Color(0xFF001C24)         // Crisp dark text on primary buttons

// Message Bubbles
val JarvisUserBubble = Color(0xFF1355A3)        // User bubble primary royal blue
val JarvisUserBubbleStart = Color(0xFF1560B8)   // User bubble gradient top
val JarvisUserBubbleEnd = Color(0xFF0E4484)     // User bubble gradient bottom
val JarvisAssistantBubble = Color(0xFF101623)   // Assistant bubble elevated obsidian

// Hairline Borders & Subtle Glows
val JarvisBorder = Color(0xFF1F2A3E)            // Standard hairline border
val JarvisBorderSubtle = Color(0xFF151E2E)      // Low-contrast inner divider
val JarvisBorderGlow = Color(0x3800DCF5)        // 22% cyan accent border

// Text Hierarchy (High-contrast accessible dark-mode neutrals)
val JarvisTextPrimary = Color(0xFFF2F6FA)       // Crisp off-white
val JarvisTextSecondary = Color(0xFF93A3BE)     // Balanced slate grey
val JarvisTextTertiary = Color(0xFF62728F)      // Muted metadata / timestamps

// Semantic Status Accents
val JarvisAccentGreen = Color(0xFF1ED98A)       // Connected / Active / OK
val JarvisAccentRed = Color(0xFFFF5263)         // Error / Delete / Stop
val JarvisAccentCyan = Color(0xFF00DCF5)        // Info / Active highlight
val JarvisAccentOrange = Color(0xFFFFA033)      // Warning / Deprecated / Quota
val JarvisAccentGold = Color(0xFFFFCA45)        // Configured (unverified) / Fallback
val JarvisAccentViolet = Color(0xFF9B7BFF)      // Secondary AI / Memory accent
val JarvisCodeBackground = Color(0xFF090E17)    // Code snippet container

// Semantic Container Tints (Subtle, refined surfaces for pills/banners)
val JarvisSuccessContainer = Color(0xFF0B261C)
val JarvisWarningContainer = Color(0xFF291E0D)
val JarvisErrorContainer = Color(0xFF2A1116)
val JarvisInfoContainer = Color(0xFF09232E)

// Unified Brand Colors for AI Providers (Single source of truth)
val ProviderColorGemini = Color(0xFF4C8DF6)
val ProviderColorOpenAi = Color(0xFF10B981)
val ProviderColorAnthropic = Color(0xFFE08B3E)
val ProviderColorGroq = Color(0xFFF56445)
val ProviderColorOpenRouter = Color(0xFF8B6CFF)
val ProviderColorDeepSeek = Color(0xFF2E8BFF)
val ProviderColorNvidia = Color(0xFF76B900)
val ProviderColorCustom = Color(0xFF00B8E6)
