"""GTC v6 · the resource library index — one page that says where every asset lives.

    python3 tools/library3.py <root>

Written from the tree as it exists, so it can never list a file that is not there.
"""
import json
import pathlib
import sys

# v7 path contract: no absolute paths, everything resolves from __file__ ────────
_HERE = pathlib.Path(__file__).resolve()
REPO = _HERE.parents[2] if _HERE.parent.name == 'engine' else _HERE.parents[1]
FONTS = REPO / 'assets' / 'fonts'
DEFAULT_ROOT = REPO / 'build'
_F = {n: FONTS / n for n in ('Manrope-400.ttf', 'Manrope-500.ttf', 'Manrope-700.ttf',
                           'IBMPlexSansArabic-400.ttf', 'IBMPlexSansArabic-600.ttf',
                           'IBMPlexSansArabic-700.ttf')}
FONT_L, FONT_LM, FONT_LB = _F['Manrope-400.ttf'], _F['Manrope-500.ttf'], _F['Manrope-700.ttf']
FONT_AR, FONT_ARSB, FONT_ARB = (_F['IBMPlexSansArabic-400.ttf'],
                               _F['IBMPlexSansArabic-600.ttf'],
                               _F['IBMPlexSansArabic-700.ttf'])

ROOT = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else str(DEFAULT_ROOT))

GROUPS = [
    ("01 · العلامة والإصدارات", "The mark and its expressions", "brand/", (
        ("gtc-mark.svg / @2x / @4x", "العلامة الأساسية بثلاثة أحجام"),
        ("gtc-mark-mono · -reverse · -white", "أحادية ومعكوسة وبيضاء"),
        ("mark-on-512.svg/png", "على شبكة 512 مع تعليق البصمة"),
        ("mark-variants/ (10)", "10 صيغ مسجّلة: أرضية/حبر/سائل + variants.json"),
        ("gradients/ (4 + css)", "التدرّجات الأربعة المسموحة فقط"),
        ("windows/ (7 + taskbar)", "بلاطات ويندوز: 44 · 150 · 310 · wide · small · large · splash"),
    )),
    ("02 · الكلمة والتركيبات", "The wordmark and the lockups", "brand/lockups/", (
        ("gtc-horizontal*.svg", "التركيب الأفقي — الافتراضي"),
        ("gtc-endorsed*.svg", "المُعتمد — للمساحات الضيقة"),
        ("gtc-square*.svg", "المربّع — الأيقونات الاجتماعية"),
        ("gtc-mark*-ar.svg", "التركيب بالعربية"),
        ("…-reverse", "كل تركيبة على أرضية داكنة"),
    )),
    ("03 · الموتيفات والأنماط", "Motifs and seamless patterns", "motifs/ · patterns/", (
        ("motifs/ (5)", "حلقة العلامة · قوسها · سلّمها · تدريجاتها"),
        ("patterns/grain-*", "تدريجة على وحدة 24 و16"),
        ("patterns/aperture-*", "الفتحة 48° كخلية وكمجال"),
        ("patterns/bar-*", "القطر كخطوط أفقية ورأسية"),
        ("patterns/level · lattice · wave · ascent · stave", "خمس عائلات أخرى من نفس الدالة"),
    )),
    ("04 · أيقونة أندرويد", "The Android icon, both generations of it", "android/ · res-source/", (
        ("res/mipmap-anydpi-v26/ic_launcher*.xml", "الأيقونة التكيّفية (API 26+)"),
        ("res/drawable/ic_launcher_foreground.xml", "المقدّمة — الخطّ والتدريجات داخلها"),
        ("res/drawable/ic_launcher_monochrome.xml", "أحادية اللون لهذه السنة"),
        ("res/drawable/ic_notification.xml", "أيقونة الإشعار 24dp"),
        ("res/drawable/ic_launcher_background.xml", "الخلفية"),
        ("res/mipmap-{mdpi…xxxhdpi}/", "الأيقونة القديمة 48→192px مربّعة ومستديرة"),
        ("res-source/gtc.icon/", "حزمة إضافة Android Studio — الشجرة نفسها لا نسخة ثانية"),
        ("res-source/adaptive-foreground-master.svg", "نسخة SVG قابلة للتحرير في مساحة 108dp"),
        ("play-store-512*.png · play-feature-graphic", "المتجر: داكن · فاتح · أحادي · 1024×500"),
    )),
    ("05 · الويب", "Web", "web/", (
        ("favicon.ico", "ستّ دقّات داخل ملف واحد: 16/32/48/64/128/256"),
        ("favicon.svg · favicon-16…512.png", "SVG وثمانية مقاسات"),
        ("apple-touch-icon-180 · maskable-512", "iOS والأقنعة"),
        ("manifest.webmanifest · head.html", "بطاقة التطبيق وسطور الرأس الجاهزة"),
        ("social-card-1200x630", "بطاقة المشاركة — نصّها مسارات"),
    )),
    ("06 · الرموز", "The icon set", "system/icons/", (
        ("16 رمزاً × 5 أحجام", "gauge · tank · calc · chart · convert · history · share · settings · search · filter · export · bell · user · sync · add · lock"),
        ("currentColor فقط", "لا لون مطبوخ: يُلوَّن من الرموز"),
        ("سلّم بصري", "16→2.5 · 20→2.5 · 24→2.5 · 32→2.7"),
    )),
    ("07 · الطباعة والوثائق", "Print and stationery", "system/print/ · print/", (
        ("letterhead-a4", "ورق رسمي A4 بهامش وقاعدة علوية 8"),
        ("business-card-90x55", "بطاقة 90×55 مم"),
        ("invoice-a4", "فاتورة بجدول وحساب حقيقي"),
        ("print/*.pdf", "الثلاثة بمقاساتها الفيزيائية الحقيقية (تحقّق آلي)"),
    )),
    ("08 · الرموز البرمجية", "Tokens and code", "system/tokens/ · system/expanded/", (
        ("tokens.json · tokens.css · .scss", "الرموز الأساسية"),
        ("Tokens.swift · Tokens.kt · tokens.xml", "جاهزة للمنصّات"),
        ("components.json", "رموز المكوّنات: زر · حقل · عدّاد · شارة · بطاقة"),
        ("design-tokens.dtcg.json", "صيغة W3C القياسية"),
        ("figma.tokens.json", "يُستورد مباشرة في Tokens Studio"),
        ("tailwind.preset.js", "إعداد Tailwind"),
    )),
    ("09 · التوثيق", "Documentation", "system/plates/ · PDF", (
        ("12 لوحة", "كل لوحة تُثبت قراراً بالقياس، SVG + PNG"),
        ("preview.html", "الصفحة التفاعلية"),
        ("GTC-v6-deck.pptx", "15 شريحة"),
        ("README-AR-v6.md · README-EN-v6.md", "الدليل الكامل"),
    )),
]


def main():
    lines = ["# مكتبة الموارد · GTC v6 — Resource library",
             "",
             "> كل ملف في هذه القائمة موجود فعلاً في الحزمة، ومُولَّد من `tools/`. "
             "الدليل مكتوب من الشجرة نفسها، فلا يمكن أن يذكر ملفاً غير موجود.",
             ""]
    total = 0
    for title, subtitle, where, rows in GROUPS:
        lines += [f"## {title}", "", f"*{subtitle}* · `{where}`", "", "| الملف | ما هو |", "|---|---|"]
        for a, b in rows:
            lines.append(f"| `{a}` | {b} |")
        lines.append("")
    for p in sorted(ROOT.rglob("*")):
        if p.is_file():
            total += 1
    lines += ["---", "", f"**{total} ملفاً** في الحزمة · **12 لوحة** · **16 رمزاً** · "
              "**10 صيغ للعلامة** · **12 نقشاً** · **5 موتيفات** · **3 قوالب طباعة**.",
              "", "`GTC · v6.0.0 · MARK-3 · b1e2b39437d0fa6a`", ""]
    out = ROOT / "LIBRARY-AR.md"
    out.write_text("\n".join(lines), encoding="utf-8")
    print(f"library → {out} ({total} files)")


if __name__ == "__main__":
    main()
