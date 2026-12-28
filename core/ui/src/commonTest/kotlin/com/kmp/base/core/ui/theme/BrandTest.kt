package com.kmp.base.core.ui.theme

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class BrandTest {
    @Test
    fun unknownOrMissingIdsFallBackToTheDefaultBrand() {
        assertEquals(Brands.Tessly, Brands.byId(null))
        assertEquals(Brands.Tessly, Brands.byId("no-such-brand"))
        assertEquals(Brands.Ember, Brands.byId("ember"))
    }

    @Test
    fun brandsAreDistinct() {
        assertEquals(
            Brands.all.size,
            Brands.all
                .map { it.id }
                .toSet()
                .size
        )
        assertEquals(
            Brands.all.size,
            Brands.all
                .map { it.primary }
                .toSet()
                .size
        )
    }

    @Test
    fun aBrandRecoloursItsOwnTokensAndLeavesGainsAndLossesAlone() {
        for (base in listOf(LightCustomColors, DarkCustomColors)) {
            val branded = base.branded(Brands.Verdant)
            assertEquals(Brands.Verdant.primary, branded.primary)
            assertEquals(Brands.Verdant.primaryFocus, branded.primaryHover)
            assertNotEquals(base.primary, branded.primary)
            // Green for up, red for down: the same in every brand.
            assertEquals(base.utilityPositive, branded.utilityPositive)
            assertEquals(base.utilityNegative, branded.utilityNegative)
            assertEquals(base.textPrimary, branded.textPrimary)
        }
    }

    @Test
    fun darkModeUsesTheBrandsLighterPrimary() {
        assertEquals(Brands.Verdant.primaryOnDark, DarkCustomColors.branded(Brands.Verdant, darkTheme = true).primary)
        assertEquals(Brands.Verdant.primary, LightCustomColors.branded(Brands.Verdant, darkTheme = false).primary)
    }

    @Test
    fun theDefaultBrandKeepsTheTemplatePalette() {
        assertEquals(LightCustomColors.primary, LightCustomColors.branded(Brands.Tessly).primary)
    }
}
