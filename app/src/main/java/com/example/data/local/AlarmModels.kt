package com.example.data.local

import androidx.annotation.RawRes
import com.example.R

/** Stored by name in the database: add entries freely, never rename one. */
enum class DismissMethod(val titleAr: String, val descriptionAr: String) {
    WORD("كلمة عشوائية", "اكتب الكلمة الظاهرة على الشاشة"),
    MATH("مسألة حسابية", "حل مسألة سريعة تنشّط ذهنك"),
    PATTERN("رسم النمط", "ارسم المسار الظاهر على النقاط التسع"),
    STARS("ذاكرة النجوم", "احفظ مواقع ثلاث نجوم ثم اخترها بعد اختفائها"),
    PAIRS("الأزواج المخفية", "اقلب البطاقات وطابق الأزواج الثلاثة"),
    DIGITS("رمز رقمي", "أدخل الأرقام الأربعة من اليسار إلى اليمين"),
    SHAPES("تسلسل الأشكال", "اضغط الأشكال بترتيبها من اليسار إلى اليمين"),
    SHAKE("هز الهاتف", "انهض وهز هاتفك ثلاثين مرة"),
    TAP("ملاحقة الهدف", "المس الهدف كلما غيّر مكانه عشر مرات"),
    SLIDE("سحب بسيط", "اسحب الزر إلى آخره، وهو الأسهل")
}

enum class WordDifficulty(val titleAr: String) {
    EASY("سهل"),
    MEDIUM("متوسط"),
    HARD("صعب")
}

enum class PatternMode(val titleAr: String) {
    RANDOM_TRACE("نمط عشوائي"),
    CUSTOM_PATTERN("نمطي المحفوظ")
}

/** Stored by name in the database: add entries freely, never rename one. */
enum class SoundPreset(val titleAr: String, val descriptionAr: String, @param:RawRes val res: Int) {
    GENTLE_DAWN("فجر هادئ", "نغمات دافئة تتفتح ببطء", R.raw.tone_dawn),
    BIRDS("عصافير الصباح", "تغريد يقترب شيئاً فشيئاً", R.raw.tone_birds),
    QANUN("قانون", "تقاسيم على مقام الراست", R.raw.tone_qanun),
    NEY("ناي", "نفَس ناي طويل وحنون", R.raw.tone_ney),
    DROPS("قطرات", "قطرات ماء بإيقاع خفيف", R.raw.tone_drops),
    BRIGHT_CHIME("رنين مشرق", "أجراس زجاجية صافية", R.raw.tone_chime),
    DEEP_BELL("جرس كلاسيكي", "ضربات جرس نحاسي", R.raw.tone_bell),
    PULSE("نبض", "إيقاع يتسارع ويوقظ", R.raw.tone_pulse),
    ALERT("إنذار", "قوي وواضح لمن نومه ثقيل", R.raw.tone_alert),
    DEFAULT_ALARM("نغمة الهاتف", "النغمة المختارة في إعدادات هاتفك", 0)
}

object RepeatDays {
    // Bit = Calendar day - 1, so SUNDAY is bit 0 and SATURDAY is bit 6.
    const val EVERY_DAY = 0b1111111
    const val WORK_DAYS = 0b0011111
    const val WEEKEND = 0b1100000

    val dayNamesShortAr = listOf(
        1 to "أحد",
        2 to "إثنين",
        3 to "ثلاثاء",
        4 to "أربعاء",
        5 to "خميس",
        6 to "جمعة",
        7 to "سبت"
    )

    fun isDaySelected(bitmask: Int, calendarDayOfWeek: Int): Boolean {
        val bit = 1 shl (calendarDayOfWeek - 1)
        return (bitmask and bit) != 0
    }

    fun toggleDay(bitmask: Int, calendarDayOfWeek: Int): Int {
        val bit = 1 shl (calendarDayOfWeek - 1)
        return bitmask xor bit
    }

    fun formatDaysSummary(bitmask: Int): String {
        if (bitmask == 0) return "مرة واحدة"
        if (bitmask == EVERY_DAY) return "يومياً"
        if (bitmask == WORK_DAYS) return "أيام العمل (أحد - خميس)"
        if (bitmask == WEEKEND) return "نهاية الأسبوع"
        return dayNamesShortAr
            .filter { (day, _) -> isDaySelected(bitmask, day) }
            .joinToString("، ") { it.second }
    }
}
