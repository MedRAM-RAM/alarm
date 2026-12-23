package com.example.data.local

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot

/** How far below the horizon the sun stands at Fajr, as the authorities publish it, and where each one is followed. */
enum class PrayerMethod(val titleAr: String, val angle: Double, vararg val countries: String) {
    WORLD_LEAGUE("رابطة العالم الإسلامي", 18.0),
    UMM_AL_QURA("أم القرى", 18.5, "SA"),
    EGYPT("الهيئة المصرية للمساحة", 19.5, "EG"),
    DUBAI("دبي", 18.2, "AE"),
    MOROCCO("المغرب", 19.0, "MA", "EH"),
    SOUTHEAST_ASIA("جنوب شرق آسيا", 20.0, "MY", "ID", "SG", "BN"),
    RUSSIA("مسلمو روسيا", 16.0, "RU"),
    NORTH_AMERICA("أمريكا الشمالية", 15.0, "US", "CA"),
    FRANCE("مسلمو فرنسا", 12.0);

    companion object {
        fun of(country: String) = entries.firstOrNull { country in it.countries } ?: WORLD_LEAGUE
    }
}

/** Where Fajr is worked out for, and by which rule. */
data class PrayerPlace(val name: String, val latitude: Double, val longitude: Double, val method: PrayerMethod) {
    /** A method that was picked by hand goes along to the new place. */
    fun keepingMethodOf(old: PrayerPlace?): PrayerPlace =
        if (old == null || old.method == at(old.latitude, old.longitude).method) this else copy(method = old.method)

    companion object {
        /** A measured position, named after the city it is in or near. */
        fun at(latitude: Double, longitude: Double): PrayerPlace {
            fun away(city: City) = 111 * hypot(
                city.latitude - latitude,
                // Across the date line too.
                ((city.longitude - longitude + 540).mod(360.0) - 180) * cos(latitude * PI / 180)
            )
            val near = City.all.minBy(::away)
            val name = when (away(near).toInt()) {
                in 0..15 -> near.name
                in 16..80 -> "قرب ${near.name}"
                else -> "موقعي"
            }
            return PrayerPlace(name, latitude, longitude, PrayerMethod.of(near.country))
        }
    }
}

/**
 * Kept in device-protected storage, like the alarms: after a reboot the next Fajr is worked out before the phone is
 * first unlocked, when the other settings cannot be read yet.
 */
class PrayerPlaceStore(context: Context) {
    private val prefs = context.createDeviceProtectedStorageContext().getSharedPreferences("prayer_place", Context.MODE_PRIVATE)
    private val current = MutableStateFlow(read())
    val place: StateFlow<PrayerPlace?> = current.asStateFlow()

    fun save(place: PrayerPlace) {
        prefs.edit {
            putString("name", place.name)
            putString("latitude", place.latitude.toString())
            putString("longitude", place.longitude.toString())
            putString("method", place.method.name)
        }
        current.value = place
    }

    private fun read(): PrayerPlace? {
        return PrayerPlace(
            prefs.getString("name", null) ?: return null,
            prefs.getString("latitude", null)?.toDoubleOrNull() ?: return null,
            prefs.getString("longitude", null)?.toDoubleOrNull() ?: return null,
            PrayerMethod.entries.firstOrNull { it.name == prefs.getString("method", null) } ?: PrayerMethod.WORLD_LEAGUE
        )
    }
}

class City(val name: String, val country: String, val latitude: Double, val longitude: Double) {
    val countryName: String get() = Locale.Builder().setRegion(country).build().getDisplayCountry(Locale.forLanguageTag("ar"))
    val place get() = PrayerPlace(name, latitude, longitude, PrayerMethod.of(country))

    companion object {
        val all: List<City> by lazy {
            CITIES.lines().flatMap { line ->
                line.substring(3).split(';').map { entry ->
                    val (name, latitude, longitude) = entry.split(',')
                    City(name, line.take(2), latitude.toDouble(), longitude.toDouble())
                }
            }
        }

        /** Finds a city however its name is typed: أ or ا, ة or ه, with or without ال. */
        fun search(query: String): List<City> {
            val typed = plain(query)
            return all.filter { typed in plain(it.name) }.sortedByDescending { plain(it.name).startsWith(typed) }
        }

        private fun plain(name: String) = name.trim().split(' ').joinToString(" ") { it.removePrefix("ال") }
            .replace(Regex("[أإآ]"), "ا").replace('ة', 'ه').replace('ى', 'ي').replace(Regex("[\u064B-\u0652]"), "")
    }
}

/** Country, then its cities. Positions from GeoNames (geonames.org), CC BY 4.0. */
private const val CITIES = """SA مكة المكرمة,21.43,39.83;المدينة المنورة,24.47,39.61;الرياض,24.69,46.72;جدة,21.49,39.19;الدمام,26.43,50.1;الطائف,21.27,40.42;تبوك,28.4,36.57;بريدة,26.33,43.97;خميس مشيط,18.3,42.73;أبها,18.22,42.51;حائل,27.52,41.69;نجران,17.49,44.13;جازان,16.89,42.55;الهفوف,25.36,49.59;الجبيل,27.02,49.62;ينبع,24.09,38.06;حفر الباطن,28.43,45.97;عرعر,30.98,41.04;سكاكا,29.97,40.21;الباحة,20.01,41.47
AE دبي,25.08,55.31;أبوظبي,24.45,54.4;الشارقة,25.33,55.41;العين,24.19,55.76;عجمان,25.4,55.48;رأس الخيمة,25.79,55.94;الفجيرة,25.12,56.34
KW الكويت,29.37,47.97;الجهراء,29.34,47.66
QA الدوحة,25.29,51.53
BH المنامة,26.23,50.59
OM مسقط,23.58,58.41;صلالة,17.02,54.09;صحار,24.35,56.71;نزوى,22.93,57.53
YE صنعاء,15.35,44.21;عدن,12.78,45.04;تعز,13.58,44.02;الحديدة,14.8,42.95;المكلا,14.54,49.12;إب,13.97,44.18;سيئون,15.17,44.32
IQ بغداد,33.34,44.4;البصرة,30.51,47.78;الموصل,36.34,43.12;أربيل,36.19,44.01;النجف,32.03,44.35;كربلاء,32.62,44.02;كركوك,35.47,44.39;السليمانية,35.56,45.43;الناصرية,31.06,46.26
SY دمشق,33.51,36.29;حلب,36.2,37.16;حمص,34.72,36.73;حماة,35.13,36.76;اللاذقية,35.53,35.79;دير الزور,35.34,40.14;إدلب,35.93,36.63;درعا,32.62,36.1
LB بيروت,33.89,35.5;طرابلس الشام,34.43,35.84;صيدا,33.56,35.37
JO عمّان,31.96,35.95;إربد,32.56,35.85;الزرقاء,32.07,36.09;العقبة,29.53,35.01
PS القدس,31.78,35.23;غزة,31.5,34.47;الخليل,31.53,35.09;نابلس,32.22,35.25;رام الله,31.9,35.2
EG القاهرة,30.06,31.25;الإسكندرية,31.2,29.92;الجيزة,30.01,31.21;المنصورة,31.04,31.38;طنطا,30.79,31;بورسعيد,31.27,32.3;السويس,29.97,32.53;الإسماعيلية,30.6,32.27;أسيوط,27.18,31.18;سوهاج,26.56,31.69;قنا,26.16,32.73;الأقصر,25.7,32.64;أسوان,24.09,32.9;المنيا,28.09,30.76;الفيوم,29.31,30.84;الزقازيق,30.59,31.5;دمياط,31.42,31.81;الغردقة,27.26,33.81
SD الخرطوم,15.55,32.53;أم درمان,15.64,32.48;بورتسودان,19.62,37.22;كسلا,15.45,36.4;الأبيض,13.18,30.22;ود مدني,14.4,33.52;نيالا,12.05,24.88
LY طرابلس الغرب,32.89,13.19;بنغازي,32.11,20.07;مصراتة,32.38,15.09;سبها,27.04,14.43;البيضاء,32.76,21.76
TN تونس,36.82,10.17;صفاقس,34.74,10.76;سوسة,35.83,10.64;القيروان,35.68,10.1;قابس,33.88,10.1;بنزرت,37.27,9.87
DZ الجزائر,36.73,3.09;وهران,35.7,-0.64;قسنطينة,36.37,6.61;عنابة,36.9,7.77;سطيف,36.19,5.41;باتنة,35.56,6.17;ورقلة,31.95,5.33;تلمسان,34.88,-1.31;بسكرة,34.85,5.73
MA الدار البيضاء,33.59,-7.61;الرباط,34.01,-6.83;فاس,34.03,-5;مراكش,31.63,-8;طنجة,35.77,-5.8;أكادير,30.42,-9.6;مكناس,33.89,-5.55;وجدة,34.68,-1.91
EH العيون,27.14,-13.19
MR نواكشوط,18.09,-15.98;نواذيبو,20.94,-17.04
SO مقديشو,2.04,45.34;هرجيسا,9.56,44.06
DJ جيبوتي,11.59,43.15
KM موروني,-11.7,43.26
TR إسطنبول,41.01,28.95;أنقرة,39.92,32.85;إزمير,38.41,27.14;بورصة,40.2,29.06;غازي عنتاب,37.06,37.38;قونية,37.87,32.48;أنطاليا,36.91,30.7;شانلي أورفة,37.17,38.79
IR طهران,35.69,51.42;مشهد,36.3,59.61;الأهواز,31.32,48.68
AF كابل,34.53,69.17;هراة,34.35,62.2
PK كراتشي,24.86,67.01;لاهور,31.56,74.35;إسلام آباد,33.72,73.04;بيشاور,34.01,71.58
IN دلهي,28.65,77.23;مومباي,19.07,72.88;حيدر آباد,17.38,78.46;كلكتا,22.56,88.36
BD دكا,23.71,90.41;شيتاغونغ,22.34,91.83
MY كوالالمبور,3.14,101.69
ID جاكرتا,-6.21,106.85;سورابايا,-7.25,112.75
SG سنغافورة,1.29,103.85
BN بندر سري بكاوان,4.89,114.94
UZ طشقند,41.26,69.22;سمرقند,39.65,66.96
KZ ألماتي,43.25,76.91
AZ باكو,40.38,49.89
RU موسكو,55.75,37.62;قازان,55.79,49.12;غروزني,43.31,45.69
CN بكين,39.91,116.4;أورومتشي,43.8,87.6
JP طوكيو,35.69,139.69
KR سيول,37.57,126.98
NG كانو,12,8.52;لاغوس,6.45,3.39;أبوجا,9.06,7.5
SN داكار,14.69,-17.44
ML باماكو,12.61,-7.98
NE نيامي,13.51,2.11
TD نجامينا,12.11,15.04
ET أديس أبابا,9.02,38.75
ER أسمرة,15.34,38.93
KE نيروبي,-1.28,36.82
TZ دار السلام,-6.82,39.27
ZA جوهانسبرغ,-26.2,28.04;كيب تاون,-33.93,18.42
GB لندن,51.51,-0.13;برمنغهام,52.48,-1.9;مانشستر,53.48,-2.24
FR باريس,48.85,2.35;مرسيليا,43.3,5.38;ليون,45.75,4.85
DE برلين,52.52,13.41;هامبورغ,53.55,9.99;ميونخ,48.14,11.58;فرانكفورت,50.12,8.68;كولونيا,50.93,6.95
AT فيينا,48.21,16.37
CH جنيف,46.2,6.15
BE بروكسل,50.85,4.35
NL أمستردام,52.37,4.89;روتردام,51.92,4.48
ES مدريد,40.42,-3.7;برشلونة,41.39,2.16
IT روما,41.89,12.51;ميلانو,45.46,9.19
GR أثينا,37.98,23.73
SE ستوكهولم,59.33,18.07;مالمو,55.61,13;غوتنبرغ,57.71,11.97
NO أوسلو,59.91,10.75
DK كوبنهاغن,55.68,12.57
FI هلسنكي,60.17,24.94
BA سراييفو,43.85,18.36
AL تيرانا,41.33,19.82
UA كييف,50.45,30.52
US نيويورك,40.71,-74.01;لوس أنجلوس,34.05,-118.24;شيكاغو,41.85,-87.65;هيوستن,29.76,-95.36;ديربورن,42.32,-83.18;واشنطن,38.9,-77.04
CA تورونتو,43.71,-79.4;مونتريال,45.51,-73.59;كالغاري,51.05,-114.09;فانكوفر,49.25,-123.12
BR ساو باولو,-23.55,-46.64
AU سيدني,-33.87,151.21;ملبورن,-37.81,144.96;بيرث,-31.95,115.86
NZ أوكلاند,-36.85,174.76"""
