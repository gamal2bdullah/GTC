package com.gamaltankcalc.core.units

import com.gamaltankcalc.core.common.AppLanguage
import com.gamaltankcalc.core.common.NumberFormatters
import org.junit.Assert.*
import org.junit.Test

class PhysicalUnitsTest {

    @Test
    fun `US liquid gallon vs Imperial gallon vs Oil barrel exact NIST definitions`() {
        // 1 US gallon == 231 cubic inches exactly
        val oneUsGalInCubicInches = Volume.of(1.0, VolumeUnit.US_GALLON).inUnit(VolumeUnit.CUBIC_INCH)
        assertEquals(231.0, oneUsGalInCubicInches, 1e-11)

        // 1 US gallon == 3.785411784 Liters exactly
        val oneUsGalInLiters = Volume.of(1.0, VolumeUnit.US_GALLON).inUnit(VolumeUnit.LITER)
        assertEquals(3.785411784, oneUsGalInLiters, 1e-12)

        // 1 Imperial gallon == 4.54609 Liters exactly (distinct from US gallon!)
        val oneImpGalInLiters = Volume.of(1.0, VolumeUnit.IMPERIAL_GALLON).inUnit(VolumeUnit.LITER)
        assertEquals(4.54609, oneImpGalInLiters, 1e-12)
        assertNotEquals(oneUsGalInLiters, oneImpGalInLiters, 0.7)

        // 1 Petroleum Barrel == 42 US Gallons exactly
        val oneBarrelInUsGal = Volume.of(1.0, VolumeUnit.OIL_BARREL).inUnit(VolumeUnit.US_GALLON)
        assertEquals(42.0, oneBarrelInUsGal, 1e-11)
    }

    @Test
    fun `temperature conversions round-trip accurately across Celsius Fahrenheit Kelvin`() {
        val t15C = Temperature.of(15.0, TemperatureUnit.CELSIUS)
        assertEquals(288.15, t15C.inUnit(TemperatureUnit.KELVIN), 1e-12)
        assertEquals(59.0, t15C.inUnit(TemperatureUnit.FAHRENHEIT), 1e-12)

        val t60F = Temperature.of(60.0, TemperatureUnit.FAHRENHEIT)
        assertEquals(15.555555555555555, t60F.inUnit(TemperatureUnit.CELSIUS), 1e-12)
    }

    @Test
    fun `density and mass calculations preserve exact SI identity`() {
        val vol = Volume.of(1000.0, VolumeUnit.LITER) // 1.0 m^3
        val rho = Density.of(0.84, DensityUnit.GRAM_PER_CUBIC_CM) // 840 kg/m^3
        val mass = Mass.fromVolumeAndDensity(vol, rho)
        assertEquals(840.0, mass.inUnit(MassUnit.KILOGRAM), 1e-11)
        assertEquals(0.84, mass.inUnit(MassUnit.METRIC_TONNE), 1e-12)
        assertEquals(840.0 / 0.45359237, mass.inUnit(MassUnit.POUND), 1e-9)
    }

    @Test
    fun `Arabic-Indic and Eastern Arabic digits parse identically to Latin digits`() {
        assertEquals(12.75, NumberFormatters.parseFlexibleDouble("١٢٫٧٥") ?: Double.NaN, 1e-12)
        assertEquals(3.5, NumberFormatters.parseFlexibleDouble("۳,۵") ?: Double.NaN, 1e-12)
        assertEquals(1024.25, NumberFormatters.parseFlexibleDouble("1,024.25") ?: Double.NaN, 1e-12)
        val invariant = NumberFormatters.formatInvariant(1234.56789, 4)
        assertEquals("1234.5679", invariant)
        assertFalse(invariant.contains(','))
        val uiAr = NumberFormatters.formatForUi(12.5, 2, AppLanguage.ARABIC)
        assertTrue(uiAr.isNotBlank())
    }
}
