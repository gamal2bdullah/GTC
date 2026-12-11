package com.gamaltankcalc.core.reporting

import com.gamaltankcalc.core.common.*
import com.gamaltankcalc.core.units.*
import kotlinx.serialization.Serializable

@Serializable
enum class ReportFormat(val extension: String, val mimeType: String, val labelEn: String, val labelAr: String) {
    PDF("pdf", "application/pdf", "Engineering PDF Report (.pdf)", "تقرير هندسي PDF (.pdf)"),
    XLSX(
        "xlsx",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "Multi-Sheet Excel Workbook (.xlsx)",
        "مصنف إكسل متعدد الأوراق (.xlsx)"
    ),
    CSV("csv", "text/csv", "Machine-Readable Capacity CSV (.csv)", "ملف جدول السعة القياسي (.csv)")
}

@Serializable
enum class ReportSection(val labelEn: String, val labelAr: String) {
    PROJECT_AND_TANK_METADATA("Project, Site & Tank Metadata", "بيانات المشروع والموقع والخزان"),
    GEOMETRY_DIAGRAM("2D Engineering Geometry & Fill Diagram", "المخطط الهندسي ومنسوب الامتلاء"),
    DIMENSIONS_AND_BASIS("Dimensions & Internal/External Basis", "جدول الأبعاد وأساس القياس"),
    ORIENTATION_SENSOR_DATUM("Orientation, Inclination, Sensor & Datum", "الوضع والميل والحساس ونقطة المرجع"),
    MATERIALS_AND_CONTENTS("Wall Material, Fluid Density & Mass", "مادة الجدار وكثافة السائل والكتل"),
    CALCULATION_SUMMARY("Calculation Summary & Status", "ملخص نتائج الحساب والحالة"),
    CAPACITY_CURVE_CHART("Level-to-Volume Capacity Curve", "منحنى العلاقة بين الارتفاع والحجم"),
    CAPACITY_TABLE("Height-Volume Capacity Table", "جدول السعة التفصيلي (الارتفاع - الحجم)"),
    ENGINE_AND_SOLVER_METADATA("Engine Version, Solver & Convergence", "إصدار المحرك وطريقة الحل والتقارب"),
    WARNINGS_AND_ASSUMPTIONS("Warnings, Exclusions & Assumptions", "التنبيهات والاستثناءات والافتراضات"),
    REVIEW_SIGN_OFF_BLOCK("Unsigned Engineering Review Block", "خانة المراجعة الهندسية (غير موقعة)")
}

@Serializable
data class ReportDisplayUnits(
    val lengthUnit: LengthUnit = LengthUnit.METER,
    val areaUnit: AreaUnit = AreaUnit.SQUARE_METER,
    val volumeUnit: VolumeUnit = VolumeUnit.LITER,
    val densityUnit: DensityUnit = DensityUnit.KG_PER_CUBIC_METER,
    val massUnit: MassUnit = MassUnit.KILOGRAM,
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS
) {
    companion object {
        fun fromSystem(system: UnitSystem): ReportDisplayUnits = when (system) {
            UnitSystem.METRIC_SI -> ReportDisplayUnits(
                lengthUnit = LengthUnit.METER,
                areaUnit = AreaUnit.SQUARE_METER,
                volumeUnit = VolumeUnit.LITER,
                densityUnit = DensityUnit.KG_PER_CUBIC_METER,
                massUnit = MassUnit.KILOGRAM,
                temperatureUnit = TemperatureUnit.CELSIUS
            )
            UnitSystem.IMPERIAL_US -> ReportDisplayUnits(
                lengthUnit = LengthUnit.INCH,
                areaUnit = AreaUnit.SQUARE_FOOT,
                volumeUnit = VolumeUnit.US_GALLON,
                densityUnit = DensityUnit.POUND_PER_CUBIC_FOOT,
                massUnit = MassUnit.POUND,
                temperatureUnit = TemperatureUnit.FAHRENHEIT
            )
        }
    }
}

@Serializable
data class ReportExportConfig(
    val reportId: String,
    val reportTitle: String,
    val projectName: String,
    val siteName: String = "",
    val clientOrOwner: String = "",
    val preparedBy: String = "",
    val generatedIsoTimestamp: String,
    val format: ReportFormat,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val units: ReportDisplayUnits = ReportDisplayUnits(),
    val decimalPrecision: Int = 3,
    val sections: Set<ReportSection> = ReportSection.entries.toSet(),
    val fullCapacityTable: Boolean = true,
    val maxPreviewTableRows: Int = 50,
    val csvLocaleFormatted: Boolean = false
)
