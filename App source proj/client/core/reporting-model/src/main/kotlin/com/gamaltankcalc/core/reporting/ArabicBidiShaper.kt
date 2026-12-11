package com.gamaltankcalc.core.reporting

import java.text.Bidi

/**
 * Deterministic Arabic contextual glyph shaper (Unicode Presentation Forms-B U+FE70..U+FEFC
 * including Lam-Alef ligatures) + Unicode BiDi visual-order converter (`java.text.Bidi`)
 * for PDF content streams rendered with TrueType fonts (e.g., DejaVuSans).
 */
object ArabicBidiShaper {

    // Map of Arabic base character -> [isolated, final, initial, medial] (0x0000 if dual-joining only)
    private val FORMS: Map<Char, IntArray> = mapOf(
        '\u0621' to intArrayOf(0xFE80, 0, 0, 0),
        '\u0622' to intArrayOf(0xFE81, 0xFE82, 0, 0),
        '\u0623' to intArrayOf(0xFE83, 0xFE84, 0, 0),
        '\u0624' to intArrayOf(0xFE85, 0xFE86, 0, 0),
        '\u0625' to intArrayOf(0xFE87, 0xFE88, 0, 0),
        '\u0626' to intArrayOf(0xFE89, 0xFE8A, 0xFE8B, 0xFE8C),
        '\u0627' to intArrayOf(0xFE8D, 0xFE8E, 0, 0),
        '\u0628' to intArrayOf(0xFE8F, 0xFE90, 0xFE91, 0xFE92),
        '\u0629' to intArrayOf(0xFE93, 0xFE94, 0, 0),
        '\u062A' to intArrayOf(0xFE95, 0xFE96, 0xFE97, 0xFE98),
        '\u062B' to intArrayOf(0xFE99, 0xFE9A, 0xFE9B, 0xFE9C),
        '\u062C' to intArrayOf(0xFE9D, 0xFE9E, 0xFE9F, 0xFEA0),
        '\u062D' to intArrayOf(0xFEA1, 0xFEA2, 0xFEA3, 0xFEA4),
        '\u062E' to intArrayOf(0xFEA5, 0xFEA6, 0xFEA7, 0xFEA8),
        '\u062F' to intArrayOf(0xFEA9, 0xFEAA, 0, 0),
        '\u0630' to intArrayOf(0xFEAB, 0xFEAC, 0, 0),
        '\u0631' to intArrayOf(0xFEAD, 0xFEAE, 0, 0),
        '\u0632' to intArrayOf(0xFEAF, 0xFEB0, 0, 0),
        '\u0633' to intArrayOf(0xFEB1, 0xFEB2, 0xFEB3, 0xFEB4),
        '\u0634' to intArrayOf(0xFEB5, 0xFEB6, 0xFEB7, 0xFEB8),
        '\u0635' to intArrayOf(0xFEB9, 0xFEBA, 0xFEBB, 0xFEBC),
        '\u0636' to intArrayOf(0xFEBD, 0xFEBE, 0xFEBF, 0xFEC0),
        '\u0637' to intArrayOf(0xFEC1, 0xFEC2, 0xFEC3, 0xFEC4),
        '\u0638' to intArrayOf(0xFEC5, 0xFEC6, 0xFEC7, 0xFEC8),
        '\u0639' to intArrayOf(0xFEC9, 0xFECA, 0xFECB, 0xFECC),
        '\u063A' to intArrayOf(0xFECD, 0xFECE, 0xFECF, 0xFED0),
        '\u0641' to intArrayOf(0xFED1, 0xFED2, 0xFED3, 0xFED4),
        '\u0642' to intArrayOf(0xFED5, 0xFED6, 0xFED7, 0xFED8),
        '\u0643' to intArrayOf(0xFED9, 0xFEDA, 0xFEDB, 0xFEDC),
        '\u0644' to intArrayOf(0xFEDD, 0xFEDE, 0xFEDF, 0xFEE0),
        '\u0645' to intArrayOf(0xFEE1, 0xFEE2, 0xFEE3, 0xFEE4),
        '\u0646' to intArrayOf(0xFEE5, 0xFEE6, 0xFEE7, 0xFEE8),
        '\u0647' to intArrayOf(0xFEE9, 0xFEEA, 0xFEEB, 0xFEEC),
        '\u0648' to intArrayOf(0xFEED, 0xFEEE, 0, 0),
        '\u0649' to intArrayOf(0xFEEF, 0xFEF0, 0, 0),
        '\u064A' to intArrayOf(0xFEF1, 0xFEF2, 0xFEF3, 0xFEF4),
        '\u06CC' to intArrayOf(0xFEF1, 0xFEF2, 0xFEF3, 0xFEF4)
    )

    private val LAM_ALEF: Map<Char, IntArray> = mapOf(
        '\u0622' to intArrayOf(0xFEF5, 0xFEF6),
        '\u0623' to intArrayOf(0xFEF7, 0xFEF8),
        '\u0625' to intArrayOf(0xFEF9, 0xFEFA),
        '\u0627' to intArrayOf(0xFEFB, 0xFEFC)
    )

    private fun isTashkeel(c: Char): Boolean = c.code in 0x064B..0x065F || c.code == 0x0670
    private fun canJoinAfter(c: Char): Boolean {
        if (c == '\u0640') return true // Tatweel
        val f = FORMS[c] ?: return false
        return f[2] != 0
    }

    private fun canJoinBefore(c: Char): Boolean {
        if (c == '\u0640') return true
        val f = FORMS[c] ?: return false
        return f[1] != 0
    }

    fun containsArabic(text: String): Boolean =
        text.any { it.code in 0x0600..0x06FF || it.code in 0xFE70..0xFEFF }

    /**
     * Shapes logical Arabic characters into contextual presentation glyphs and reorders
     * bidirectional runs into visual left-to-right drawing order for PDF `showText`.
     */
    fun shapeForPdfVisualOrder(logicalText: String, defaultRtl: Boolean): String {
        if (logicalText.isEmpty()) return ""
        // Strip zero-width marks or non-spacing tashkeel that lack standalone widths in basic PDF showText
        val cleaned = logicalText.filterNot { isTashkeel(it) || it == '\u200B' || it == '\u200E' || it == '\u200F' }
        if (!containsArabic(cleaned) && !defaultRtl) return cleaned

        // Step 1: Contextual Arabic shaping + Lam-Alef ligature compression in logical order
        val shapedLogical = StringBuilder(cleaned.length)
        var i = 0
        while (i < cleaned.length) {
            val ch = cleaned[i]
            val prevJoin = i > 0 && canJoinAfter(cleaned[i - 1])
            // Check Lam-Alef ligature
            if (ch == '\u0644' && i + 1 < cleaned.length && LAM_ALEF.containsKey(cleaned[i + 1])) {
                val lig = LAM_ALEF.getValue(cleaned[i + 1])
                shapedLogical.append((if (prevJoin) lig[1] else lig[0]).toChar())
                i += 2
                continue
            }
            val forms = FORMS[ch]
            if (forms != null) {
                val nextJoin = i + 1 < cleaned.length && canJoinBefore(cleaned[i + 1]) && forms[2] != 0
                val glyphCode = when {
                    prevJoin && nextJoin && forms[3] != 0 -> forms[3]
                    prevJoin && forms[1] != 0 -> forms[1]
                    nextJoin && forms[2] != 0 -> forms[2]
                    else -> forms[0]
                }
                shapedLogical.append(glyphCode.toChar())
            } else {
                shapedLogical.append(ch)
            }
            i++
        }

        // Step 2: Reorder runs into visual left-to-right order using java.text.Bidi
        val str = shapedLogical.toString()
        val flags = if (defaultRtl) Bidi.DIRECTION_DEFAULT_RIGHT_TO_LEFT else Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT
        val bidi = Bidi(str, flags)
        if (bidi.isLeftToRight) return str

        val runCount = bidi.runCount
        val levels = ByteArray(runCount)
        val runs = Array(runCount) { idx ->
            levels[idx] = bidi.getRunLevel(idx).toByte()
            idx
        }
        Bidi.reorderVisually(levels, 0, runs, 0, runCount)

        val visual = StringBuilder(str.length)
        for (runIdx in runs) {
            val start = bidi.getRunStart(runIdx)
            val limit = bidi.getRunLimit(runIdx)
            val level = bidi.getRunLevel(runIdx)
            if (level % 2 == 1) {
                // Odd BiDi level -> RTL run: reverse characters and mirror parentheses/brackets
                for (k in (limit - 1) downTo start) {
                    visual.append(mirrorBracket(str[k]))
                }
            } else {
                visual.append(str, start, limit)
            }
        }
        return visual.toString()
    }

    private fun mirrorBracket(c: Char): Char = when (c) {
        '(' -> ')'
        ')' -> '('
        '[' -> ']'
        ']' -> '['
        '{' -> '}'
        '}' -> '{'
        '<' -> '>'
        '>' -> '<'
        else -> c
    }
}

/**
 * Verifies that report text never makes prohibited metrology/compliance claims
 * per Master Plan Section 13 & Prompt Section 18.
 */
object ReportComplianceVerifier {

    private val PROHIBITED_PHRASES = listOf(
        "officially calibrated",
        "custody-transfer accurate",
        "api compliant",
        "iso compliant",
        "certified calibration",
        "approved certificate",
        "معتمد رسمياً",
        "مطابق لمعيار api",
        "مطابق لمعيار iso"
    )

    fun assertCompliantReportText(text: String) {
        val lower = text.lowercase()
        for (phrase in PROHIBITED_PHRASES) {
            // Permit explicit negation ("not an official calibration certificate", "not certified")
            val idx = lower.indexOf(phrase)
            if (idx >= 0) {
                val contextStart = (idx - 25).coerceAtLeast(0)
                val prefix = lower.substring(contextStart, idx)
                val isExplicitNegation = prefix.contains("not ") || prefix.contains("non-") || prefix.contains("غير ") || prefix.contains("ليس ")
                require(isExplicitNegation) {
                    "Prohibited metrology claim detected in report output: '$phrase'"
                }
            }
        }
    }
}
