package com.kmp.base.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * A white-label identity: everything that changes from one client's app to the next inside
 * the UI. Gains, losses, warnings and the neutral greys are not part of it: green-for-up and
 * red-for-down must mean the same thing in every brand.
 *
 * Switching a brand at runtime (the demo's showcase panel does) restyles the in-app UI only.
 * The launcher name and icon, the splash screen and iOS's CFBundleDisplayName come from build
 * resources: a real white-label app picks its brand at build time (scripts/init_project.sh or
 * a product flavor) and sets [AppTheme]'s brand to match.
 */
@Immutable
data class Brand(
    val id: String,
    val name: String,
    /** The letter drawn in the procedural logo ([com.kmp.base.core.ui.components.BrandMark]). */
    val monogram: Char,
    /** Needs 4.5:1 with white, the text on it; [ContrastTest] checks every brand in [Brands]. */
    val primary: Color,
    val primaryFocus: Color,
    /** Second colour of the logo and hero gradients; 4.5:1 with white, like [primary]. */
    val secondary: Color,
    /** [primary] for dark mode: a dark brand colour would sink into the dark background. */
    val primaryOnDark: Color = primary,
)

/** The demo's brands. Every name is invented. */
object Brands {
    /** The default, and the template's own palette. */
    val Tessly = Brand(
        id = "tessly",
        name = "Tessly",
        monogram = 'T',
        primary = BrewKitsPrimary,
        primaryFocus = BrewKitsPrimaryFocus,
        secondary = BrewKitsSecondary,
        primaryOnDark = BrewKitsPrimaryOnDark,
    )

    val Verdant = Brand(
        id = "verdant",
        name = "Verdant Bank",
        monogram = 'V',
        primary = Color(0xFF0F766E),
        primaryFocus = Color(0xFF115E59),
        secondary = Color(0xFF0369A1),
        primaryOnDark = Color(0xFF2DD4BF),
    )

    val Ember = Brand(
        id = "ember",
        name = "Ember Pay",
        monogram = 'E',
        primary = Color(0xFFC2410C),
        primaryFocus = Color(0xFF9A3412),
        secondary = Color(0xFFBE185D),
        primaryOnDark = Color(0xFFFB923C),
    )

    val all: List<Brand> = listOf(Tessly, Verdant, Ember)

    fun byId(id: String?): Brand = all.firstOrNull { it.id == id } ?: Tessly
}

val LocalBrand = staticCompositionLocalOf { Brands.Tessly }

/** This palette with the brand's colours in place of the default ones. */
internal fun CustomColors.branded(
    brand: Brand,
    darkTheme: Boolean = false,
): CustomColors =
    copy(
        primary = if (darkTheme) brand.primaryOnDark else brand.primary,
        primaryHover = brand.primaryFocus,
        // A filled button carries white text in both themes, so it keeps the strong brand colour.
        buttonPrimary = brand.primary,
        utilityInfo = if (darkTheme) brand.primaryOnDark else brand.primary,
        utilityInfoFocus = brand.primaryFocus,
        utilityLink = if (darkTheme) brand.primaryOnDark else brand.primary,
    )
