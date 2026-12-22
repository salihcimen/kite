package io.github.salihcimen.kite.data

import android.content.Context
import android.content.Intent
import io.github.salihcimen.kite.MainActivity

/**
 * Simple two-language text: t("Türkçe", "English").
 * Changing the language restarts the process, so top-level lists are rebuilt in the new language too.
 */
object I18n {
    @Volatile var en = false
        private set
    private const val KEY = "lang"

    fun init(c: Context) {
        val sp = c.getSharedPreferences("kite", Context.MODE_PRIVATE)
        en = when (sp.getString(KEY, null)) {
            "en" -> true
            "tr" -> false
            else -> java.util.Locale.getDefault().language != "tr"
        }
    }

    val locale: java.util.Locale get() = if (en) java.util.Locale.ENGLISH else java.util.Locale.forLanguageTag("tr")

    /** Saves the language and reopens the app in it. */
    fun set(c: Context, english: Boolean) {
        if (english == en) return
        c.getSharedPreferences("kite", Context.MODE_PRIVATE).edit().putString(KEY, if (english) "en" else "tr").commit()
        val i = Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        c.startActivity(i)
        Runtime.getRuntime().exit(0)
    }
}

/** UI text: Turkish or English, by the current language */
fun t(tr: String, en: String): String = if (I18n.en) en else tr

/** Uppercase (with the Turkish İ/ı rules) */
fun up(s: String): String = s.uppercase(I18n.locale)

/** Notification preferences on the phone */
object NotifPrefs {
    private fun sp() = Remote.app.getSharedPreferences("kite", Context.MODE_PRIVATE)
    var match: Boolean
        get() = sp().getBoolean("n_match", true)
        set(v) { sp().edit().putBoolean("n_match", v).apply() }
    var turn: Boolean
        get() = sp().getBoolean("n_turn", true)
        set(v) { sp().edit().putBoolean("n_turn", v).apply() }
    var result: Boolean
        get() = sp().getBoolean("n_result", true)
        set(v) { sp().edit().putBoolean("n_result", v).apply() }
    var onboarded: Boolean
        get() = sp().getBoolean("onboarded", false)
        set(v) { sp().edit().putBoolean("onboarded", v).apply() }
}

/** The app's display name (changed in one place) */
const val BRAND = "Kite"
