package com.gamaltankcalc.core.units

import com.gamaltankcalc.core.common.AppLanguage
import com.gamaltankcalc.core.common.UnitSystem
import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.tan

@Serializable
enum class LengthUnit(
    val symbolEn: String,
    val symbolAr: String,
    val labelEn: String,
    val labelAr: String,
    val metersPerUnit: Double,
    val system: UnitSystem
) {
    MILLIMETER("mm", "مم", "Millimeters (mm)", "مليمتر (مم)", 0.001, UnitSystem.METRIC_SI),
    CENTIMETER("cm", "سم", "Centimeters (cm)", "سنتيمتر (سم)", 0.01, UnitSystem.METRIC_SI),
    METER("m", "م", "Meters (m)", "متر (م)", 1.0, UnitSystem.METRIC_SI),
    INCH("in", "بوصة", "Inches (in)", "بوصة (in)", 0.0254, UnitSystem.IMPERIAL_US),
    FOOT("ft", "قدم", "Feet (ft)", "قدم (ft)", 0.3048, UnitSystem.IMPERIAL_US);

    fun symbol(lang: AppLanguage): String = if (lang == AppLanguage.ARABIC) "$symbolAr ($symbolEn)" else symbolEn
    fun label(lang: AppLanguage): String = if (lang == AppLanguage.ARABIC) labelAr else labelEn

    companion object {
        fun defaultFor(system: UnitSystem): LengthUnit = when (system) {
            UnitSystem.METRIC_SI -> METER
            UnitSystem.IMPERIAL_US -> INCH
        }
    }
}

@Serializable
enum class AreaUnit(
    val symbolEn: String,
    val symbolAr: String,
    val labelEn: String,
    val labelAr: String,
    val squareMetersPerUnit: Double,
    val system: UnitSystem
) {
    SQUARE_MILLIMETER("mm²", "مم²", "Square Millimeters (mm²)", "مليمتر مربع (مم²)", 1.0e-6, UnitSystem.METRIC_SI),
    SQUARE_CENTIMETER("cm²", "سم²", "Square Centimeters (cm²)", "سنتيمتر مربع (سم²)", 1.0e-4, UnitSystem.METRIC_SI),
    SQUARE_METER("m²", "م²", "Square Meters (m²)", "متر مربع (م²)", 1.0, UnitSystem.METRIC_SI),
    SQUARE_INCH("in²", "بوصة²", "Square Inches (in²)", "بوصة مربعة (in²)", 0.00064516, UnitSystem.IMPERIAL_US),
    SQUARE_FOOT("ft²", "قدم²", "Square Feet (ft²)", "قدم مربعة (ft²)", 0.09290304, UnitSystem.IMPERIAL_US);

    fun symbol(lang: AppLanguage): String = if (lang == AppLanguage.ARABIC) "$symbolAr ($symbolEn)" else symbolEn
    fun label(lang: AppLanguage): String = if (lang == AppLanguage.ARABIC) labelAr else labelEn

    companion object {
        fun defaultFor(system: UnitSystem): AreaUnit = when (system) {
            UnitSystem.METRIC_SI -> SQUARE_METER
            UnitSystem.IMPERIAL_US -> SQUARE_FOOT
        }
    }
}

@Serializable
enum class VolumeUnit(
    val symbolEn: String,
    val symbolAr: String,
    val labelEn: String,
    val labelAr: String,
    val cubicMetersPerUnit: Double,
    val system: UnitSystem
) {
    CUBIC_MILLIMETER("mm³", "مم³", "Cubic Millimeters (mm³)", "مليمتر مكعب (مم³)", 1.0e-9, UnitSystem.METRIC_SI),
    CUBIC_CENTIMETER("cm³", "سم³", "Cubic Centimeters (cm³)", "سنتيمتر مكعب (سم³)", 1.0e-6, UnitSystem.METRIC_SI),
    LITER("L", "لتر", "Liters (L)", "لتر (L)", 0.001, UnitSystem.METRIC_SI),
    CUBIC_METER("m³", "م³", "Cubic Meters (m³)", "متر مكعب (م³)", 1.0, UnitSystem.METRIC_SI),
    CUBIC_INCH("in³", "بوصة³", "Cubic Inches (in³)", "بوصة مكعبة (in³)", 0.000016387064, UnitSystem.IMPERIAL_US),
    CUBIC_FOOT("ft³", "قدم³", "Cubic Feet (ft³)", "قدم مكعبة (ft³)", 0.028316846592, UnitSystem.IMPERIAL_US),
    US_GALLON("gal (US)", "جالون أمريكي", "US Liquid Gallons (231 in³)", "جالون سائل أمريكي (gal US)", 0.003785411784, UnitSystem.IMPERIAL_US),
    IMPERIAL_GALLON("gal (Imp)", "جالون إمبراطوري", "Imperial Gallons (4.54609 L)", "جالون إمبراطوري بريطاني (gal Imp)", 0.00454609, UnitSystem.IMPERIAL_US),
    OIL_BARREL("bbl", "برميل نفطي", "Petroleum Barrels (42 US gal)", "برميل نفطي قياسي (42 جالون أمريكي)", 0.158987294928, UnitSystem.IMPERIAL_US);

    fun symbol(lang: AppLanguage): String = if (lang == AppLanguage.ARABIC) "$symbolAr ($symbolEn)" else symbolEn
    fun label(lang: AppLanguage): String = if (lang == AppLanguage.ARABIC) labelAr else labelEn

    companion object {
        fun defaultFor(system: UnitSystem): VolumeUnit = when (system) {
            UnitSystem.METRIC_SI -> LITER
            UnitSystem.IMPERIAL_US -> US_GALLON
        }
    }
}

@Serializable
enum class DensityUnit(
    val symbolEn: String,
    val symbolAr: String,
    val labelEn: String,
    val labelAr: String,
    val kgPerM3PerUnit: Double,
    val system: UnitSystem
) {
    KG_PER_CUBIC_METER("kg/m³", "كجم/م³", "Kilograms per m³ (kg/m³)", "كيلوجرام لكل متر مكعب (kg/m³)", 1.0, UnitSystem.METRIC_SI),
    GRAM_PER_CUBIC_CM("g/cm³", "جم/سم³", "Grams per cm³ (g/cm³)", "جرام لكل سنتيمتر مكعب (g/cm³)", 1000.0, UnitSystem.METRIC_SI),
    KG_PER_LITER("kg/L", "كجم/لتر", "Kilograms per Liter (kg/L)", "كيلوجرام لكل لتر (kg/L)", 1000.0, UnitSystem.METRIC_SI),
    POUND_PER_CUBIC_FOOT("lb/ft³", "رطل/قدم³", "Pounds per ft³ (lb/ft³)", "رطل لكل قدم مكعبة (lb/ft³)", 0.45359237 / 0.028316846592, UnitSystem.IMPERIAL_US),
    POUND_PER_US_GALLON("lb/gal (US)", "رطل/جالون أمريكي", "Pounds per US Gallon", "رطل لكل جالون أمريكي (lb/gal US)", 0.45359237 / 0.003785411784, UnitSystem.IMPERIAL_US);

    fun symbol(lang: AppLanguage): String = if (lang == AppLanguage.ARABIC) "$symbolAr ($symbolEn)" else symbolEn
    fun label(lang: AppLanguage): String = if (lang == AppLanguage.ARABIC) labelAr else labelEn

    companion object {
        fun defaultFor(system: UnitSystem): DensityUnit = when (system) {
            UnitSystem.METRIC_SI -> KG_PER_CUBIC_METER
            UnitSystem.IMPERIAL_US -> POUND_PER_CUBIC_FOOT
        }
    }
}

@Serializable
enum class MassUnit(
    val symbolEn: String,
    val symbolAr: String,
    val labelEn: String,
    val labelAr: String,
    val kilogramsPerUnit: Double,
    val system: UnitSystem
) {
    GRAM("g", "جم", "Grams (g)", "جرام (g)", 0.001, UnitSystem.METRIC_SI),
    KILOGRAM("kg", "كجم", "Kilograms (kg)", "كيلوجرام (kg)", 1.0, UnitSystem.METRIC_SI),
    METRIC_TONNE("t", "طن متري", "Metric Tonnes (t)", "طن متري (t)", 1000.0, UnitSystem.METRIC_SI),
    POUND("lb", "رطل", "Pounds (lb)", "رطل (lb)", 0.45359237, UnitSystem.IMPERIAL_US),
    SHORT_TON("ton (US)", "طن أمريكي", "US Short Tons (2000 lb)", "طن أمريكي قصير (2000 lb)", 907.18474, UnitSystem.IMPERIAL_US);

    fun symbol(lang: AppLanguage): String = if (lang == AppLanguage.ARABIC) "$symbolAr ($symbolEn)" else symbolEn
    fun label(lang: AppLanguage): String = if (lang == AppLanguage.ARABIC) labelAr else labelEn

    companion object {
        fun defaultFor(system: UnitSystem): MassUnit = when (system) {
            UnitSystem.METRIC_SI -> KILOGRAM
            UnitSystem.IMPERIAL_US -> POUND
        }
    }
}

@Serializable
enum class TemperatureUnit(
    val symbolEn: String,
    val symbolAr: String,
    val labelEn: String,
    val labelAr: String,
    val system: UnitSystem
) {
    CELSIUS("°C", "°م", "Celsius (°C)", "درجة مئوية (°C)", UnitSystem.METRIC_SI),
    FAHRENHEIT("°F", "°ف", "Fahrenheit (°F)", "فهرنهايت (°F)", UnitSystem.IMPERIAL_US),
    KELVIN("K", "كلفن", "Kelvin (K)", "كلفن (K)", UnitSystem.METRIC_SI);

    fun symbol(lang: AppLanguage): String = if (lang == AppLanguage.ARABIC) "$symbolAr ($symbolEn)" else symbolEn
    fun label(lang: AppLanguage): String = if (lang == AppLanguage.ARABIC) labelAr else labelEn

    companion object {
        fun defaultFor(system: UnitSystem): TemperatureUnit = when (system) {
            UnitSystem.METRIC_SI -> CELSIUS
            UnitSystem.IMPERIAL_US -> FAHRENHEIT
        }
    }
}

@Serializable
enum class AngleUnit(
    val symbolEn: String,
    val symbolAr: String,
    val labelEn: String,
    val labelAr: String
) {
    DEGREE("deg (°)", "درجة (°)", "Degrees (°)", "درجات (°)"),
    RADIAN("rad", "راديان", "Radians (rad)", "راديان (rad)"),
    PERCENT_SLOPE("% slope", "% ميل", "Percent Slope (%)", "نسبة الميل المئوية (%)");

    fun symbol(lang: AppLanguage): String = if (lang == AppLanguage.ARABIC) symbolAr else symbolEn
    fun label(lang: AppLanguage): String = if (lang == AppLanguage.ARABIC) labelAr else labelEn
}

// ============================================================================
// Typed Canonical SI Physical Quantities + Audit-Preserving Entered Quantities
// ============================================================================

@Serializable
data class Length(val meters: Double) : Comparable<Length> {
    fun inUnit(unit: LengthUnit): Double = meters / unit.metersPerUnit
    operator fun plus(other: Length): Length = Length(meters + other.meters)
    operator fun minus(other: Length): Length = Length(meters - other.meters)
    operator fun times(scalar: Double): Length = Length(meters * scalar)
    override fun compareTo(other: Length): Int = meters.compareTo(other.meters)

    companion object {
        val ZERO = Length(0.0)
        fun of(value: Double, unit: LengthUnit): Length = Length(value * unit.metersPerUnit)
    }
}

@Serializable
data class Area(val squareMeters: Double) : Comparable<Area> {
    fun inUnit(unit: AreaUnit): Double = squareMeters / unit.squareMetersPerUnit
    override fun compareTo(other: Area): Int = squareMeters.compareTo(other.squareMeters)

    companion object {
        val ZERO = Area(0.0)
        fun of(value: Double, unit: AreaUnit): Area = Area(value * unit.squareMetersPerUnit)
    }
}

@Serializable
data class Volume(val cubicMeters: Double) : Comparable<Volume> {
    fun inUnit(unit: VolumeUnit): Double = cubicMeters / unit.cubicMetersPerUnit
    operator fun plus(other: Volume): Volume = Volume(cubicMeters + other.cubicMeters)
    operator fun minus(other: Volume): Volume = Volume(cubicMeters - other.cubicMeters)
    override fun compareTo(other: Volume): Int = cubicMeters.compareTo(other.cubicMeters)

    companion object {
        val ZERO = Volume(0.0)
        fun of(value: Double, unit: VolumeUnit): Volume = Volume(value * unit.cubicMetersPerUnit)
    }
}

@Serializable
data class Density(val kgPerCubicMeter: Double) : Comparable<Density> {
    fun inUnit(unit: DensityUnit): Double = kgPerCubicMeter / unit.kgPerM3PerUnit
    override fun compareTo(other: Density): Int = kgPerCubicMeter.compareTo(other.kgPerCubicMeter)

    companion object {
        val WATER_AT_4C = Density(1000.0)
        val CARBON_STEEL = Density(7850.0)
        val STAINLESS_STEEL_304 = Density(8000.0)
        fun of(value: Double, unit: DensityUnit): Density = Density(value * unit.kgPerM3PerUnit)
    }
}

@Serializable
data class Mass(val kilograms: Double) : Comparable<Mass> {
    fun inUnit(unit: MassUnit): Double = kilograms / unit.kilogramsPerUnit
    operator fun plus(other: Mass): Mass = Mass(kilograms + other.kilograms)
    override fun compareTo(other: Mass): Int = kilograms.compareTo(other.kilograms)

    companion object {
        val ZERO = Mass(0.0)
        fun of(value: Double, unit: MassUnit): Mass = Mass(value * unit.kilogramsPerUnit)
        fun fromVolumeAndDensity(volume: Volume, density: Density): Mass =
            Mass(volume.cubicMeters * density.kgPerCubicMeter)
    }
}

@Serializable
data class Temperature(val kelvin: Double) : Comparable<Temperature> {
    fun inUnit(unit: TemperatureUnit): Double = when (unit) {
        TemperatureUnit.KELVIN -> kelvin
        TemperatureUnit.CELSIUS -> kelvin - 273.15
        TemperatureUnit.FAHRENHEIT -> (kelvin - 273.15) * 9.0 / 5.0 + 32.0
    }

    override fun compareTo(other: Temperature): Int = kelvin.compareTo(other.kelvin)

    companion object {
        val STANDARD_15C = of(15.0, TemperatureUnit.CELSIUS)
        val STANDARD_20C = of(20.0, TemperatureUnit.CELSIUS)
        fun of(value: Double, unit: TemperatureUnit): Temperature = when (unit) {
            TemperatureUnit.KELVIN -> Temperature(value)
            TemperatureUnit.CELSIUS -> Temperature(value + 273.15)
            TemperatureUnit.FAHRENHEIT -> Temperature((value - 32.0) * 5.0 / 9.0 + 273.15)
        }
    }
}

@Serializable
data class Angle(val radians: Double) : Comparable<Angle> {
    fun inDegrees(): Double = radians * 180.0 / PI
    fun inUnit(unit: AngleUnit): Double = when (unit) {
        AngleUnit.RADIAN -> radians
        AngleUnit.DEGREE -> radians * 180.0 / PI
        AngleUnit.PERCENT_SLOPE -> tan(radians) * 100.0
    }

    override fun compareTo(other: Angle): Int = radians.compareTo(other.radians)

    companion object {
        val ZERO = Angle(0.0)
        val VERTICAL_90 = of(90.0, AngleUnit.DEGREE)
        fun of(value: Double, unit: AngleUnit): Angle = when (unit) {
            AngleUnit.RADIAN -> Angle(value)
            AngleUnit.DEGREE -> Angle(value * PI / 180.0)
            AngleUnit.PERCENT_SLOPE -> Angle(atan(value / 100.0))
        }
    }
}

// ============================================================================
// Audit-Preserving Entered Quantities
// ============================================================================

@Serializable
data class EnteredLength(val value: Double, val unit: LengthUnit) {
    fun toCanonical(): Length = Length.of(value, unit)
    fun convertedTo(target: LengthUnit): EnteredLength = EnteredLength(toCanonical().inUnit(target), target)
}

@Serializable
data class EnteredVolume(val value: Double, val unit: VolumeUnit) {
    fun toCanonical(): Volume = Volume.of(value, unit)
    fun convertedTo(target: VolumeUnit): EnteredVolume = EnteredVolume(toCanonical().inUnit(target), target)
}

@Serializable
data class EnteredDensity(val value: Double, val unit: DensityUnit) {
    fun toCanonical(): Density = Density.of(value, unit)
    fun convertedTo(target: DensityUnit): EnteredDensity = EnteredDensity(toCanonical().inUnit(target), target)
}

@Serializable
data class EnteredTemperature(val value: Double, val unit: TemperatureUnit) {
    fun toCanonical(): Temperature = Temperature.of(value, unit)
}

@Serializable
data class EnteredAngle(val value: Double, val unit: AngleUnit) {
    fun toCanonical(): Angle = Angle.of(value, unit)
}
