package com.example.data.local

import androidx.annotation.StringRes
import com.example.R

enum class DismissMethod(
    val titleAr: String,
    val descriptionAr: String
) {
    STARS("ذاكرة النجوم", "احفظ مواقع النجوم الثلاث ثم اضغط عليها بعد اختفائها"),
    PAIRS("الأزواج المخفية", "اقلب البطاقات وطابق الأزواج الثلاثة"),
    DIGITS("رمز رقمي", "أدخل الأرقام الأربعة من اليسار إلى اليمين"),
    SHAPES("تسلسل الأشكال", "طابق الأشكال الملوّنة من اليسار إلى اليمين"),
    WORD(
        titleAr = "كلمة عشوائية",
        descriptionAr = "اكتب الكلمة الظاهرة على الشاشة لإيقاف الرنين"
    ),
    PATTERN(
        titleAr = "رسم النمط",
        descriptionAr = "ارسم النمط المطلوب على شبكة النقاط التسع"
    ),
    MATH(
        titleAr = "مسألة حسابية",
        descriptionAr = "حل مسألة رياضية سريعة لتنشيط ذهنك"
    ),
    TAP(
        titleAr = "نقر متتابع",
        descriptionAr = "اضغط على الأهداف المضيئة 10 مرات متتالية"
    ),
    SLIDE(
        titleAr = "سحب عادي",
        descriptionAr = "اسحب زر الإيقاف لإغلاق المنبه"
    )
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

enum class SoundPreset(val titleAr: String) {
    DEFAULT_ALARM("نغمة النظام الافتراضية"),
    GENTLE_DAWN("فجر هادئ"),
    BRIGHT_CHIME("رنين مشرق"),
    DEEP_BELL("جرس كلاسيكي")
}

object RepeatDays {
    // Bitmask: bit 0 = Saturday .. bit 6 = Friday (or Calendar.SUNDAY..SATURDAY)
    // Let's use Calendar.SUNDAY = 1 -> bit 0 ... Calendar.SATURDAY = 7 -> bit 6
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
        if (bitmask == 0b1111111) return "يومياً"
        val weekdaysMask = (1 shl 0) or (1 shl 1) or (1 shl 2) or (1 shl 3) or (1 shl 4)
        if (bitmask == weekdaysMask) return "أيام العمل (أحد - خميس)"
        val weekendMask = (1 shl 5) or (1 shl 6)
        if (bitmask == weekendMask) return "نهاية الأسبوع"
        return dayNamesShortAr
            .filter { (day, _) -> isDaySelected(bitmask, day) }
            .joinToString("، ") { it.second }
    }
}
