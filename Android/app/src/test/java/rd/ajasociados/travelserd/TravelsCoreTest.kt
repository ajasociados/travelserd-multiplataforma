package rd.ajasociados.travelserd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TravelsCoreTest {

    @Test
    fun supportedLanguagesMatchSevenExpectedLocales() {
        assertEquals(listOf("es", "en", "fr", "de", "it", "pt", "ru"), Lang.supported)
        Lang.supported.forEach { code ->
            assertTrue("Missing display name for $code", Lang.names.containsKey(code))
        }
    }

    @Test
    fun translationHelperResolvesSpanishEnglishAndPlaceholders() {
        val previous = Lang.mode
        try {
            Lang.mode = "es"
            assertEquals("Ajustes", T("Ajustes", "Settings"))
            assertEquals("Hola RD", TF("Hola {0}", "Hello {0}", "RD"))

            Lang.mode = "en"
            assertEquals("Settings", T("Ajustes", "Settings"))
            assertEquals("Hello DR", TF("Hola {0}", "Hello {0}", "DR"))
        } finally {
            Lang.mode = previous
        }
    }

    @Test
    fun catalogProvidesValidCountriesCurrenciesAndFlags() {
        val us = Catalog.country("US")
        assertEquals("USD", us.currency)
        assertEquals("🇺🇸", us.flag)

        val fallback = Catalog.country("ZZ")
        assertEquals(Catalog.countries.first().code, fallback.code)

        val currencies = Catalog.currencies
        assertTrue(currencies.containsAll(listOf("USD", "EUR", "CAD", "GBP")))
        assertEquals(currencies.size, currencies.distinct().size)
    }

    @Test
    fun navigationTabsMatchFiveIosTabsOrder() {
        val tabs = Tab.entries
        assertEquals(5, tabs.size)
        assertEquals(listOf(Tab.INFO, Tab.NEWS, Tab.ETICKET, Tab.PERSONAL, Tab.DOCS), tabs)
    }

    @Test
    fun appearanceDefaultsMatchDockParitySpec() {
        assertEquals(AppTheme.LARIMAR, Appearance.theme)
        assertTrue(Appearance.weatherBackground)
        assertFalse(Appearance.floatingDock)
        assertFalse(Appearance.dockLabels)
        assertFalse(AppTheme.entries.isEmpty())
    }
}
