package com.gamaltankcalc.core.common

import kotlinx.serialization.Serializable
import java.security.MessageDigest
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object VersionMetadata {
    const val PRODUCT_NAME = "GamalTankCalc"
    const val APP_VERSION = "4.1.0"
    const val ENGINE_VERSION = "4.0.0-gtc-core"
    const val ENGINE_BUILD_ID = "2026.11.21-r2"
    const val GEOMETRY_SCHEMA_VERSION = 1
    const val SNAPSHOT_SCHEMA_VERSION = 1
    const val DATABASE_SCHEMA_VERSION = 2
    const val PROJECT_PACKAGE_FORMAT = "gtcproj/1.0"
    const val LICENSE_SPDX = "GPL-2.0-or-later"
}

@Serializable
enum class AppLanguage(val tag: String, val isRtl: Boolean, val displayNameEn: String, val displayNameAr: String) {
    ENGLISH("en", isRtl = false, displayNameEn = "English", displayNameAr = "الإنجليزية"),
    ARABIC("ar", isRtl = true, displayNameEn = "Arabic", displayNameAr = "العربية");

    companion object {
        fun fromTag(tag: String): AppLanguage =
            if (tag.lowercase(Locale.ROOT).startsWith("ar")) ARABIC else ENGLISH
    }
}

@Serializable
enum class UnitSystem(val labelEn: String, val labelAr: String) {
    METRIC_SI("Metric / SI", "النظام المتري (SI)"),
    IMPERIAL_US("Imperial / US Customary", "النظام الإمبراطوري / الأمريكي")
}

@Serializable
enum class AppThemeMode(val labelEn: String, val labelAr: String, val shortEn: String, val shortAr: String) {
    SYSTEM("System Default", "افتراضي النظام", "System", "النظام"),
    LIGHT("Light Titanium", "الوضع الفاتح الهندسي", "Light", "فاتح"),
    DARK("Dark Obsidian", "الوضع الداكن الصناعي", "Dark", "داكن"),
    FIELD_DAY("Field Daylight (High Contrast)", "ميداني نهاري (تباين عالٍ)", "Field Day", "ميداني نهاري"),
    FIELD_HIGH_CONTRAST("Field Night (High Visibility)", "ميداني ليلي (تباين عالٍ)", "Field Night", "ميداني ليلي")
}

@Serializable
enum class WorkspaceEvalState(
    val labelEn: String,
    val labelAr: String
) {
    IDLE("Idle — Enter Parameters", "جاهز للإدخال"),
    EDITING("Draft Modified — Incomplete Input", "جارٍ تعديل المدخلات"),
    CALCULATING("Calculating…", "جارٍ الحساب الهندسي…"),
    READY("Current Result", "نتيجة محدّثة"),
    WARNING("Current Result (With Warnings)", "نتيجة محدّثة (مع تنبيهات)"),
    INVALID("Invalid Physical Input", "مدخلات فيزيائية غير صالحة"),
    FAILED("Calculation Failed / Non-Convergent", "تعذّر إتمام الحساب العددي"),
    STALE("Inputs Changed — Recalculate Required", "تغيّرت المدخلات — يلزم إعادة الحساب")
}

@Serializable
enum class ValueSourceTag(
    val labelEn: String,
    val labelAr: String
) {
    USER_INPUT("User Input", "مدخل المستخدم"),
    PRESET("Standard Preset", "قيمة معيارية"),
    CALCULATED("Calculated", "محسوب بالمحرك"),
    ESTIMATED("Estimated (Linear)", "تقدير تقريبي")
}

@Serializable
enum class TankWorkspaceStatus(
    val labelEn: String,
    val labelAr: String
) {
    DRAFT("Draft", "مسودة"),
    READY("Ready", "جاهز للحساب"),
    NEEDS_REVIEW("Needs Review", "يحتاج مراجعة"),
    ARCHIVED("Archived", "مؤرشف")
}

@Serializable
enum class FeatureMaturityStatus(
    val badgeEn: String,
    val badgeAr: String,
    val isOperational: Boolean
) {
    IMPLEMENTED_AND_VALIDATED(
        badgeEn = "Supported",
        badgeAr = "مدعوم هندسياً",
        isOperational = true
    ),
    IMPLEMENTED_NOT_FULLY_VALIDATED(
        badgeEn = "Limited Scope",
        badgeAr = "نطاق محدود",
        isOperational = true
    ),
    PARTIALLY_IMPLEMENTED(
        badgeEn = "Bounded Support",
        badgeAr = "دعم جزئي محدد النطاق",
        isOperational = true
    ),
    PLANNED_FOR_LATER_4X(
        badgeEn = "Planned (4.x)",
        badgeAr = "مجدول لإصدار 4.x",
        isOperational = false
    ),
    UNSUPPORTED(
        badgeEn = "Unsupported",
        badgeAr = "غير مدعوم في هذا الإصدار",
        isOperational = false
    )
}

@Serializable
enum class CalculationStatus(
    val isUsableResult: Boolean,
    val labelEn: String,
    val labelAr: String
) {
    VALIDATED(
        isUsableResult = true,
        labelEn = "Valid Result",
        labelAr = "نتيجة صالحة"
    ),
    VALID_WITH_WARNINGS(
        isUsableResult = true,
        labelEn = "Valid with Warnings",
        labelAr = "صالح مع تنبيهات هندسية"
    ),
    NON_CONVERGENT(
        isUsableResult = false,
        labelEn = "Non-Convergent Solver",
        labelAr = "عدم تقارب عددي"
    ),
    INVALID_INPUT(
        isUsableResult = false,
        labelEn = "Invalid Physical Input",
        labelAr = "مدخلات فيزيائية غير صالحة"
    ),
    UNSUPPORTED_CONFIGURATION(
        isUsableResult = false,
        labelEn = "Unsupported Configuration",
        labelAr = "تكوين هندسي غير مدعوم"
    )
}

@Serializable
enum class IssueSeverity {
    INFO,
    WARNING,
    ERROR
}

@Serializable
data class BilingualText(
    val en: String,
    val ar: String
) {
    fun get(language: AppLanguage): String = when (language) {
        AppLanguage.ENGLISH -> en
        AppLanguage.ARABIC -> ar
    }
}

@Serializable
data class ValidationIssue(
    val code: String,
    val severity: IssueSeverity,
    val fieldId: String? = null,
    val message: BilingualText,
    val correctiveAction: BilingualText? = null
)

/**
 * Bilingual Arabic/Latin search normalizer supporting Arabic Alef variants, Ta-Marbuta,
 * Alef-Maqsura, Tatweel, and diacritics removal without distorting exact Latin tokens.
 */
object ArabicSearchNormalizer {
    fun normalize(raw: String): String {
        if (raw.isBlank()) return ""
        val sb = StringBuilder(raw.length)
        for (ch in raw.lowercase(Locale.ROOT)) {
            when (ch) {
                '\u0640' -> Unit // Tatweel
                in '\u064B'..'\u065F', '\u0670' -> Unit // Arabic harakat / diacritics
                'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
                'ة' -> sb.append('ه')
                'ى' -> sb.append('ي')
                'ؤ' -> sb.append('و')
                'ئ' -> sb.append('ي')
                '_', '-', '/', '•' -> sb.append(' ')
                else -> sb.append(ch)
            }
        }
        return sb.toString().trim().replace(Regex("\\s+"), " ")
    }

    fun matchesQuery(query: String, vararg fields: String): Boolean {
        val normQuery = normalize(query)
        if (normQuery.isEmpty()) return true
        val tokens = normQuery.split(' ').filter { it.isNotEmpty() }
        val combinedHaystack = fields.joinToString(" ") { normalize(it) }
        return tokens.all { token -> combinedHaystack.contains(token) }
    }
}

object NumberFormatters {
    fun formatInvariant(value: Double, decimals: Int = 6): String {
        if (!value.isFinite()) return "NaN"
        val clamped = decimals.coerceIn(0, 12)
        val pattern = if (clamped == 0) "0" else "0." + "0".repeat(clamped)
        val symbols = DecimalFormatSymbols(Locale.ROOT)
        val cleanVal = if (kotlin.math.abs(value) < 1e-15) 0.0 else value
        return DecimalFormat(pattern, symbols).format(cleanVal)
    }

    fun formatForUi(value: Double, decimals: Int = 3, language: AppLanguage = AppLanguage.ENGLISH): String {
        if (!value.isFinite()) {
            return if (language == AppLanguage.ARABIC) "غير متاح" else "N/A"
        }
        val clamped = decimals.coerceIn(0, 8)
        val locale = if (language == AppLanguage.ARABIC) Locale.forLanguageTag("ar-EG") else Locale.US
        val symbols = DecimalFormatSymbols.getInstance(locale)
        val pattern = if (clamped == 0) "#,##0" else "#,##0." + "0".repeat(clamped)
        val cleanVal = if (kotlin.math.abs(value) < 1e-15) 0.0 else value
        return DecimalFormat(pattern, symbols).format(cleanVal)
    }

    /**
     * Parses numeric strings entered in either Latin or Arabic-Indic / Eastern Arabic-Indic digits,
     * normalizing Arabic decimal separator '٫' and comma decimals safely.
     */
    fun parseFlexibleDouble(raw: String): Double? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val sb = StringBuilder(trimmed.length)
        for (ch in trimmed) {
            when (ch) {
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                '٫' -> sb.append('.')
                '٬', '\u00A0', ' ' -> { /* ignore grouping separator */ }
                ',' -> {
                    if (!trimmed.contains('.') && trimmed.count { it == ',' } == 1) {
                        sb.append('.')
                    }
                }
                else -> sb.append(ch)
            }
        }
        return sb.toString().toDoubleOrNull()?.takeIf { it.isFinite() }
    }
}

object Sha256Hasher {
    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(Locale.ROOT, it) }
    }

    fun sha256Hex(text: String): String = sha256Hex(text.toByteArray(Charsets.UTF_8))
}
