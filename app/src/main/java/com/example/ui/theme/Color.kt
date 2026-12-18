package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Primary Refined Emerald (Modern Digital Bank)
val ForestEmerald = Color(0xFF0D523E)
val DeepPine = Color(0xFF073225)
val VibrantSage = Color(0xFF1A8A64)
val SoftMintContainer = Color(0xFFD8F3E7)
val OnSoftMint = Color(0xFF062E20)

// Warm Refined Gold Accent (Savings, Conquests & Highlights)
val HarvestGold = Color(0xFFC28512)
val SoftGoldContainer = Color(0xFFFFF2D4)
val OnSoftGold = Color(0xFF3E2900)
val LuminousGold = Color(0xFFF5C75B)

// Terracotta Coral (Extra / Frivolous Spending Alert)
val ImpulseCoral = Color(0xFFD65632)
val SoftCoralContainer = Color(0xFFFFE6DE)
val OnSoftCoral = Color(0xFF4A1405)
val DarkCoral = Color(0xFFFF8F6E)

// Planned Wants / Desires (Deep Slate Blue)
val DesireTeal = Color(0xFF2563A8)
val SoftDesireContainer = Color(0xFFDCEEFF)
val DarkDesireBlue = Color(0xFF82BCFF)

// Light Neutrals (Warm Ivory Editorial)
val AlabasterBg = Color(0xFFF7F8F4)
val WarmSurface = Color(0xFFFFFFFF)
val SoftSageSurfaceVariant = Color(0xFFEAEFE9)
val CharcoalInk = Color(0xFF131F1A)
val MutedPineInk = Color(0xFF4A5D54)
val SubtleBorderLight = Color(0xFFDCE4DF)

// Dark Neutrals (Refined Obsidian Pine)
val NightPineBg = Color(0xFF0A1310)
val NightCardSurface = Color(0xFF12201B)
val NightElevatedSurface = Color(0xFF192B24)
val NightSurfaceVariant = Color(0xFF20362D)
val MistInk = Color(0xFFECF3EF)
val SoftSageInk = Color(0xFFA7BCB1)
val SubtleBorderDark = Color(0xFF243A31)
val LuminousMint = Color(0xFF6AE0B0)

@Immutable
data class FinanceExtendedColors(
    val income: Color,
    val incomeContainer: Color,
    val essential: Color,
    val essentialContainer: Color,
    val desire: Color,
    val desireContainer: Color,
    val frivolous: Color,
    val frivolousContainer: Color,
    val goldAccent: Color,
    val goldContainer: Color,
    val heroCardStart: Color,
    val heroCardEnd: Color,
    val cardBorder: Color,
)

val LightFinanceColors = FinanceExtendedColors(
    income = VibrantSage,
    incomeContainer = SoftMintContainer,
    essential = ForestEmerald,
    essentialContainer = Color(0xFFE1F2EB),
    desire = DesireTeal,
    desireContainer = SoftDesireContainer,
    frivolous = ImpulseCoral,
    frivolousContainer = SoftCoralContainer,
    goldAccent = HarvestGold,
    goldContainer = SoftGoldContainer,
    heroCardStart = Color(0xFF0F5B45),
    heroCardEnd = DeepPine,
    cardBorder = SubtleBorderLight,
)

val DarkFinanceColors = FinanceExtendedColors(
    income = LuminousMint,
    incomeContainer = Color(0xFF113C2C),
    essential = Color(0xFF56CC9C),
    essentialContainer = Color(0xFF15382B),
    desire = DarkDesireBlue,
    desireContainer = Color(0xFF163250),
    frivolous = DarkCoral,
    frivolousContainer = Color(0xFF471F14),
    goldAccent = LuminousGold,
    goldContainer = Color(0xFF3E2F0D),
    heroCardStart = Color(0xFF15513D),
    heroCardEnd = Color(0xFF0A281F),
    cardBorder = SubtleBorderDark,
)
