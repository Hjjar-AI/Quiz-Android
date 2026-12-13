package com.mukhtabir.android.core

import android.annotation.SuppressLint
import android.content.SharedPreferences

/** Durable writes must surface a failed commit before work depending on them proceeds. */
@SuppressLint("UseKtx", "ApplySharedPref")
internal fun SharedPreferences.commitChecked(change: SharedPreferences.Editor.() -> Unit) {
    val editor = edit()
    editor.change()
    check(editor.commit())
}
