package com.odorizzioficial.tvotimizada.data

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import java.util.Locale

/**
 * Idioma escolhido em Configuracoes. Vazio = o mesmo do aparelho.
 * Funciona em qualquer Android (8+), sem depender do seletor de idioma do sistema.
 */
object LocaleHelper {

    const val AUTO = ""
    val SUPPORTED = listOf(AUTO, "pt-BR", "en", "es")

    private const val PREFS = "tv"
    private const val KEY = "language"

    fun get(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, AUTO).orEmpty()

    fun set(context: Context, tag: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, tag).commit()
    }

    /** Contexto com o idioma escolhido (ou o original, se for automatico). */
    fun wrap(base: Context): Context {
        val tag = get(base)
        if (tag == AUTO) return base
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }

    /** Idioma em uso agora (para datas). */
    fun current(context: Context): Locale {
        val tag = get(context)
        return if (tag == AUTO) context.resources.configuration.locales[0] else Locale.forLanguageTag(tag)
    }
}
