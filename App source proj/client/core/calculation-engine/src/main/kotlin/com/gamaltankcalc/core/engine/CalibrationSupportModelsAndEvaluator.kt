package com.gamaltankcalc.core.engine

import com.gamaltankcalc.core.common.*
import com.gamaltankcalc.core.units.*
import kotlinx.serialization.Serializable
import kotlin.math.PI

@Serializable
enum class CalibrationMethodId(
    val standardReference: String,
    val maturity: FeatureMaturityStatus,
    val titleEn: String,
    val titleAr: String,
    val scopeNoteEn: String,
    val scopeNoteAr: String
) {
    VERTICAL_MANUAL_STRAPPING_DRAFT(
        standardReference = "Reference concepts: ISO 7507-1:2003 / API MPMS Ch. 2.2A (2nd Ed., 2019) / OIML R 71:2008",
        maturity = FeatureMaturityStatus.PARTIALLY_IMPLEMENTED,
        titleEn = "Upright Cylinder Multi-Course Strapping Survey (Draft Worksheet)",
        titleAr = "مسح التحزيم اليدوي متعدد الحلقات للخزانات الرأسية (مسودة هندسية)",
        scopeNoteEn = "Computes course-by-course draft internal radii from measured external circumferences and plate thicknesses with optional linear shell thermal expansion. Excludes liquid-head hydrostatic expansion, floating-roof displacement, and legal metrology certification.",
        scopeNoteAr = "يحسب أنصاف الأقطار الداخلية المسودة لكل حلقة جدارية من المحيط الخارجي المقاس وسماكة الصاج مع معامل التمدد الحراري الخطي الاختياري. لا يشمل تمدد ضغط السائل الهيدروستاتيكي أو إزاحة السقف العائم أو الاعتماد القانوني."
    ),
    HORIZONTAL_SURVEY_RECORD_DRAFT(
        standardReference = "Reference concepts: ISO 12917-1:2017 + Amd 1:2025",
        maturity = FeatureMaturityStatus.PARTIALLY_IMPLEMENTED,
        titleEn = "Horizontal Tank Field Survey & Tilt Observation Record",
        titleAr = "سجل المسح الميداني ورصد الميل للخزانات الأفقية",
        scopeNoteEn = "Captures field gauge observations, instrument traceability metadata, and measured tilt angle for review; requires independent specialist verification.",
        scopeNoteAr = "يسجل القياسات الميدانية وبيانات أدوات القياس وزاوية الميل المقاسة للمراجعة الهندسية؛ يتطلب تدقيقاً مستقلاً."
    ),
    OPTICAL_REFERENCE_LINE_2_2B(
        standardReference = "API MPMS Ch. 2.2B / ISO 7507-2",
        maturity = FeatureMaturityStatus.PLANNED_FOR_LATER_4X,
        titleEn = "Optical Reference Line Method (ORLM)",
        titleAr = "طريقة خط المرجع البصري (ORLM)",
        scopeNoteEn = "Unavailable in V4.0.0: optical station trolley reduction not implemented.",
        scopeNoteAr = "غير مفعل في الإصدار 4.0.0: معالجة محطات الرصد البصري مجدولة لإصدار قادم."
    ),
    ELECTRO_OPTICAL_EODR_2_2D(
        standardReference = "API MPMS Ch. 2.2D / ISO 7507-4",
        maturity = FeatureMaturityStatus.PLANNED_FOR_LATER_4X,
        titleEn = "Internal Electro-Optical Distance Ranging (EODR)",
        titleAr = "طريقة القياس الكهروبصري الداخلي للمسافات (EODR)",
        scopeNoteEn = "Unavailable in V4.0.0: laser station point-cloud solver not implemented.",
        scopeNoteAr = "غير مفعل في الإصدار 4.0.0: معالج المسح الليزري الداخلي مجدول لإصدار قادم."
    ),
    STATIC_PETROLEUM_QUANTITY_12_1_1(
        standardReference = "API MPMS Ch. 12.1.1",
        maturity = FeatureMaturityStatus.UNSUPPORTED,
        titleEn = "Static Petroleum Quantity Calculation (CTL / CPL / NSV)",
        titleAr = "حساب الكميات البترولية الساكنة القياسية (CTL / CPL / NSV)",
        scopeNoteEn = "Excluded from V4.0.0 geometric/survey baseline to prevent unverified custody-transfer claims.",
        scopeNoteAr = "مستبعد من الإصدار 4.0.0 لمنع الخلط بين السعة الهندسية وحسابات نقل الملكية البترولية القياسية."
    )
}

@Serializable
data class InstrumentRecord(
    val instrumentId: String,
    val instrumentType: String,
    val serialNumber: String,
    val calibrationCertificateRef: String = "",
    val calibrationDueDateIso: String = ""
)

@Serializable
data class StrappingCourseObservation(
    val courseNumber: Int,
    val courseHeight: EnteredLength,
    val measuredExternalCircumference: EnteredLength,
    val plateThickness: EnteredLength
)

@Serializable
data class CalibrationJobSpec(
    val jobId: String,
    val projectId: String,
    val tankId: String,
    val methodId: CalibrationMethodId,
    val operatorName: String,
    val organizationName: String,
    val jobDateIso: String,
    val ambientTemperature: EnteredTemperature = EnteredTemperature(20.0, TemperatureUnit.CELSIUS),
    val referenceShellTemperature: EnteredTemperature = EnteredTemperature(15.0, TemperatureUnit.CELSIUS),
    val enableShellThermalCorrection: Boolean = false,
    val shellLinearExpansionPerC: Double = 1.12e-5, // Mild carbon steel ~11.2e-6 /°C
    val instruments: List<InstrumentRecord> = emptyList(),
    val courses: List<StrappingCourseObservation> = emptyList(),
    val deviationsAndNotes: String = "",
    val reviewerName: String = "", // Remains blank / unsigned unless entered by human reviewer
    val createdAtEpochMillis: Long = 0L
)

@Serializable
data class EvaluatedCourseResult(
    val courseNumber: Int,
    val elevationStartMeters: Double,
    val elevationEndMeters: Double,
    val derivedInternalRadiusMeters: Double,
    val thermallyCorrectedVolumeM3: Double,
    val cumulativeVolumeM3: Double
)

@Serializable
data class CalibrationEvaluationResult(
    val status: CalculationStatus,
    val standardEditionCitation: String,
    val thermalAreaFactorApplied: Double,
    val courseResults: List<EvaluatedCourseResult>,
    val totalDraftStrappedCapacityM3: Double?,
    val mandatoryDisclaimer: BilingualText,
    val issues: List<ValidationIssue>
)

object CalibrationSupportEvaluator {

    fun evaluate(job: CalibrationJobSpec): CalibrationEvaluationResult {
        val disclaimer = BilingualText(
            en = "DRAFT SURVEY WORKSHEET ONLY — NOT A CALIBRATION CERTIFICATE. Workflow mapped to ${job.methodId.standardReference} concepts; excludes hydrostatic shell expansion, bottom contour survey, and accredited metrology approval.",
            ar = "مسودة حساب مسح ميداني فقط — ليست شهادة معايرة رسمية أو معتمدة. تتطلب مراجعة واعتماد جهة مترولوجية مختصة."
        )

        if (!job.methodId.maturity.isOperational && job.methodId.maturity != FeatureMaturityStatus.PARTIALLY_IMPLEMENTED) {
            return CalibrationEvaluationResult(
                status = CalculationStatus.UNSUPPORTED_CONFIGURATION,
                standardEditionCitation = job.methodId.standardReference,
                thermalAreaFactorApplied = 1.0,
                courseResults = emptyList(),
                totalDraftStrappedCapacityM3 = null,
                mandatoryDisclaimer = disclaimer,
                issues = listOf(
                    ValidationIssue(
                        code = "UNSUPPORTED_CALIBRATION_METHOD",
                        severity = IssueSeverity.ERROR,
                        fieldId = "methodId",
                        message = BilingualText(job.methodId.scopeNoteEn, job.methodId.scopeNoteAr)
                    )
                )
            )
        }

        val issues = mutableListOf<ValidationIssue>()
        if (job.operatorName.isBlank()) {
            issues += ValidationIssue(
                code = "MISSING_OPERATOR_NAME",
                severity = IssueSeverity.WARNING,
                fieldId = "operatorName",
                message = BilingualText(
                    en = "Survey operator name is blank; field traceability record is incomplete.",
                    ar = "اسم القائم بالمسح الميداني فارغ؛ سجل التتبع غير مكتمل."
                )
            )
        }
        if (job.instruments.isEmpty()) {
            issues += ValidationIssue(
                code = "NO_INSTRUMENTS_RECORDED",
                severity = IssueSeverity.WARNING,
                fieldId = "instruments",
                message = BilingualText(
                    en = "No strapping tape / gauge instrument serials recorded.",
                    ar = "لم يتم تسجيل بيانات وأرقام تسلسل أدوات القياس (شريط التحزيم)."
                )
            )
        }

        if (job.methodId == CalibrationMethodId.HORIZONTAL_SURVEY_RECORD_DRAFT) {
            issues += ValidationIssue(
                code = "HORIZONTAL_SURVEY_RECORD_ONLY",
                severity = IssueSeverity.WARNING,
                message = BilingualText(
                    en = "Horizontal survey job stores field instrument & tilt metadata; run the linked tank's Geometric Solver for the tilted capacity table.",
                    ar = "يحفظ هذا السجل بيانات المسح والميل للخزان الأفقي؛ استخدم محرك الحساب الهندسي المرتبط بالخزان لتوليد جدول السعة المائل."
                )
            )
            return CalibrationEvaluationResult(
                status = CalculationStatus.VALID_WITH_WARNINGS,
                standardEditionCitation = job.methodId.standardReference,
                thermalAreaFactorApplied = 1.0,
                courseResults = emptyList(),
                totalDraftStrappedCapacityM3 = null,
                mandatoryDisclaimer = disclaimer,
                issues = issues
            )
        }

        if (job.courses.isEmpty()) {
            issues += ValidationIssue(
                code = "EMPTY_STRAPPING_COURSES",
                severity = IssueSeverity.ERROR,
                fieldId = "courses",
                message = BilingualText(
                    en = "At least one shell course circumference observation is required.",
                    ar = "يلزم إدخال بيانات حلقة جدارية واحدة على الأقل (الارتفاع والمحيط الخارجي وسماكة الصاج)."
                )
            )
            return CalibrationEvaluationResult(
                status = CalculationStatus.INVALID_INPUT,
                standardEditionCitation = job.methodId.standardReference,
                thermalAreaFactorApplied = 1.0,
                courseResults = emptyList(),
                totalDraftStrappedCapacityM3 = null,
                mandatoryDisclaimer = disclaimer,
                issues = issues
            )
        }

        val tAmbC = job.ambientTemperature.toCanonical().inUnit(TemperatureUnit.CELSIUS)
        val tRefC = job.referenceShellTemperature.toCanonical().inUnit(TemperatureUnit.CELSIUS)
        val thermalFactor = if (job.enableShellThermalCorrection) {
            // Area scales by ~ (1 + 2 * alpha * (T_ref - T_meas)) when reducing measured circumference at T_meas to T_ref
            1.0 + 2.0 * job.shellLinearExpansionPerC * (tRefC - tAmbC)
        } else 1.0

        var cumulativeH = 0.0
        var cumulativeV = 0.0
        val evaluated = mutableListOf<EvaluatedCourseResult>()

        for (course in job.courses.sortedBy { it.courseNumber }) {
            val hCourse = course.courseHeight.toCanonical().meters
            val circExt = course.measuredExternalCircumference.toCanonical().meters
            val tPlate = course.plateThickness.toCanonical().meters
            val rExt = circExt / (2.0 * PI)
            val rIn = rExt - tPlate
            if (hCourse <= 0.0 || circExt <= 0.0 || tPlate < 0.0 || rIn <= 0.0) {
                issues += ValidationIssue(
                    code = "INVALID_COURSE_OBSERVATION",
                    severity = IssueSeverity.ERROR,
                    fieldId = "courses.${course.courseNumber}",
                    message = BilingualText(
                        en = "Course #${course.courseNumber} has invalid dimensions (derived internal radius = $rIn m).",
                        ar = "الحلقة رقم ${course.courseNumber} تحتوي على أبعاد غير صالحة فيزيائياً."
                    )
                )
                return CalibrationEvaluationResult(
                    status = CalculationStatus.INVALID_INPUT,
                    standardEditionCitation = job.methodId.standardReference,
                    thermalAreaFactorApplied = thermalFactor,
                    courseResults = emptyList(),
                    totalDraftStrappedCapacityM3 = null,
                    mandatoryDisclaimer = disclaimer,
                    issues = issues
                )
            }
            val vCourse = PI * rIn * rIn * hCourse * thermalFactor
            val startH = cumulativeH
            cumulativeH += hCourse
            cumulativeV += vCourse
            evaluated += EvaluatedCourseResult(
                courseNumber = course.courseNumber,
                elevationStartMeters = startH,
                elevationEndMeters = cumulativeH,
                derivedInternalRadiusMeters = rIn,
                thermallyCorrectedVolumeM3 = vCourse,
                cumulativeVolumeM3 = cumulativeV
            )
        }

        issues += ValidationIssue(
            code = "DRAFT_STRAPPING_LIMITATIONS",
            severity = IssueSeverity.WARNING,
            message = disclaimer
        )

        return CalibrationEvaluationResult(
            status = CalculationStatus.VALID_WITH_WARNINGS,
            standardEditionCitation = job.methodId.standardReference,
            thermalAreaFactorApplied = thermalFactor,
            courseResults = evaluated,
            totalDraftStrappedCapacityM3 = cumulativeV,
            mandatoryDisclaimer = disclaimer,
            issues = issues
        )
    }
}
