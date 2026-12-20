package com.leafvibe.leafconvert
import org.junit.Assert.*
import org.junit.Test
class LogicTest {
    @Test fun catalogue() {
        assertEquals(19, CATEGORIES.size)
        assertEquals(141, CATEGORIES.sumOf { it.units.size })
        assertEquals(16, TOOLS.size)
        assertEquals(TOOLS.size, TOOLS.map { it.first }.distinct().size)
        for (cat in CATEGORIES) assertEquals(cat.units.size, cat.units.map { it.name }.distinct().size)
    }
    @Test fun conversionsConnues() {
        assertEquals(1.0, convertValue("Longueur", "m", "km", 1000.0)!!, 1e-9)
        assertEquals(212.0, convertValue("Température", "°C", "°F", 100.0)!!, 1e-9)
        assertEquals(0.0, convertValue("Température", "K", "°C", 273.15)!!, 1e-9)
        assertEquals(1024.0, convertValue("Données", "Ko", "octet", 1.0)!!, 1e-9)
        assertEquals(10.0, convertValue("Consommation", "km/L", "L/100 km", 10.0)!!, 1e-9)
        assertEquals(36.0, convertValue("Vitesse", "m/s", "km/h", 10.0)!!, 1e-9)
    }
    @Test fun nouvellesConversions() {
        assertEquals(1000.0, convertValue("Force", "kN", "N", 1.0)!!, 1e-9)
        assertEquals(60.0, convertValue("Débit", "L/s", "L/min", 1.0)!!, 1e-9)
        assertEquals(1000.0, convertValue("Fréquence", "kHz", "Hz", 1.0)!!, 1e-9)
        assertEquals(1.0, convertValue("Densité", "g/cm³", "kg/L", 1.0)!!, 1e-9)
        assertEquals(9.80665, convertValue("Couple", "kgf·m", "N·m", 1.0)!!, 1e-9)
        assertEquals(10000.0, convertValue("Éclairement", "phot", "lux", 1.0)!!, 1e-9)
        assertEquals(200.0, convertValue("Longueur", "dm", "cm", 20.0)!!, 1e-9)
    }
    @Test fun formats() {
        assertEquals("MMXXVI", toRoman(2026))
        assertEquals(2026, fromRoman("MMXXVI"))
        assertNull(fromRoman("IIII"))
        assertEquals("... --- ...", morseEncode("SOS"))
        assertEquals("SOS", morseDecode("... --- ..."))
        assertEquals("Yrns", caesar("Leaf", 13))
        assertEquals("Leaf", caesar(caesar("Leaf", 7), -7))
    }
}
