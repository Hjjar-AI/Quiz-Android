package com.mukhtabir.android.util

/** Search key for local display text. Labels and filter values stay intact. */
fun String.arabicSearchKey(): String = buildString(length) {
    for (char in this@arabicSearchKey) {
        when (char) {
            in '\u064B'..'\u065F', '\u0670' -> Unit
            'أ', 'إ', 'آ', 'ٱ' -> append('ا')
            'ى' -> append('ي')
            else -> append(char)
        }
    }
}
