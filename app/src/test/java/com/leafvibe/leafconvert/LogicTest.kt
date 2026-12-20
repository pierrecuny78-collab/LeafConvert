package com.leafvibe.leafconvert
import org.junit.Assert.*
import org.junit.Test
class LogicTest {
    @Test fun catalogue() {
        assertEquals(13, CATEGORIES.size)
        assertEquals(88, CATEGORIES.sumOf { it.units.size })
    }
    @Test fun conversionsConnues() {
        assertEquals(1.0, convertValue("Longueur", "m", "km", 1000.0)!!, 1e-9)
        assertEquals(212.0, convertValue("Température", "°C", "°F", 100.0)!!, 1e-9)
        assertEquals(0.0, convertValue("Température", "K", "°C", 273.15)!!, 1e-9)
        assertEquals(1024.0, convertValue("Données", "Ko", "octet", 1.0)!!, 1e-9)
        assertEquals(10.0, convertValue("Consommation", "km/L", "L/100 km", 10.0)!!, 1e-9)
        assertEquals(36.0, convertValue("Vitesse", "m/s", "km/h", 10.0)!!, 1e-9)
    }
    @Test fun formats() {
        assertEquals("MMXXVI", toRoman(2026))
        assertEquals(2026, fromRoman("MMXXVI"))
        assertNull(fromRoman("IIII"))
        assertEquals("... --- ...", morseEncode("SOS"))
        assertEquals("SOS", morseDecode("... --- ..."))
    }
}
