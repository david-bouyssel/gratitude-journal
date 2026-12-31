package io.github.davidbouyssel.gratitude.settings

import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import io.github.davidbouyssel.gratitude.R

/** Android itself remembers the choice: from Android 13 it also appears in the phone settings. */
enum class AppLanguage(val tag: String, @param:StringRes val ownName: Int) {
    ENGLISH("en", R.string.language_en),
    FRENCH("fr", R.string.language_fr),
    ITALIAN("it", R.string.language_it),
    GERMAN("de", R.string.language_de),
    SPANISH("es", R.string.language_es),
    PORTUGUESE("pt-BR", R.string.language_pt),
    CHINESE("zh-Hans", R.string.language_zh),
    JAPANESE("ja", R.string.language_ja),
    KOREAN("ko", R.string.language_ko),
    ;

    companion object {
        /** Null when the app follows the language of the phone. */
        fun current(): AppLanguage? = of(AppCompatDelegate.getApplicationLocales())

        internal fun of(locales: LocaleListCompat): AppLanguage? =
            locales[0]?.let { chosen -> entries.find { it.tag.substringBefore('-') == chosen.language } }

        /** The screen is drawn again in the new language at once. */
        fun choose(language: AppLanguage?) = AppCompatDelegate.setApplicationLocales(
            LocaleListCompat.forLanguageTags(language?.tag.orEmpty()),
        )
    }
}
