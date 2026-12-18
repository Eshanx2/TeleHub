package com.telemulti.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** অ্যাপের ভাষা: true = বাংলা, false = English */
object Lang {
    var bn by mutableStateOf(true)
}

fun tr(bn: String, en: String): String = if (Lang.bn) bn else en

/** TDLib এর ইংরেজি এরর কোডকে বাংলা/ইংরেজি বার্তায় রূপান্তর */
fun friendlyError(raw: String): String {
    val m = raw.uppercase()
    return when {
        "PHONE_NUMBER_INVALID" in m -> tr("ফোন নম্বর সঠিক নয়। দেশের কোডসহ লিখুন (যেমন +8801XXXXXXXXX)", "Invalid phone number. Include the country code.")
        "PHONE_CODE_INVALID" in m || "PHONE_CODE_EMPTY" in m -> tr("কোডটি ভুল হয়েছে", "The code is incorrect")
        "PHONE_CODE_EXPIRED" in m -> tr("কোডের মেয়াদ শেষ, আবার চেষ্টা করুন", "The code has expired, try again")
        "PASSWORD_HASH_INVALID" in m -> tr("পাসওয়ার্ড ভুল হয়েছে", "Wrong password")
        "FLOOD" in m || "TOO MANY" in m -> tr("অনেকবার চেষ্টা হয়েছে, কিছুক্ষণ পর আবার চেষ্টা করুন", "Too many attempts, try again later")
        "PHONE_NUMBER_BANNED" in m -> tr("এই নম্বরটি টেলিগ্রামে ব্যান করা", "This number is banned by Telegram")
        else -> raw
    }
}
