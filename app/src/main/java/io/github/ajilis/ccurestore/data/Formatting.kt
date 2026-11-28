package io.github.ajilis.ccurestore.data

import java.util.Locale

/** Mises en forme d'affichage (logique pure, testée dans src/test). */
object Formatting {

    /** Niveau d'API Android → numéro de version commercial (« 8.0 », « 14 »…). */
    fun androidVersion(apiLevel: Int): String = when {
        apiLevel <= 21 -> "5.0"
        apiLevel == 22 -> "5.1"
        apiLevel == 23 -> "6.0"
        apiLevel == 24 -> "7.0"
        apiLevel == 25 -> "7.1"
        apiLevel == 26 -> "8.0"
        apiLevel == 27 -> "8.1"
        apiLevel == 28 -> "9"
        apiLevel <= 30 -> (apiLevel - 19).toString()   // 29 → 10, 30 → 11
        apiLevel <= 32 -> "12"                         // 31 et 32 (12L)
        else -> (apiLevel - 20).toString()             // 33 → 13, 34 → 14, 35 → 15, 36 → 16…
    }

    /** 950 → « 950 », 1 234 → « 1,2 k », 22 010 → « 22 k », 1 500 000 → « 1,5 M ». */
    fun compactCount(value: Int, locale: Locale = Locale.getDefault()): String = when {
        value < 1_000 -> value.toString()
        value < 1_000_000 -> scaled(value / 1_000.0, "k", locale)
        else -> scaled(value / 1_000_000.0, "M", locale)
    }

    private fun scaled(value: Double, suffix: String, locale: Locale): String {
        val text = if (value >= 10) "%.0f".format(locale, value) else "%.1f".format(locale, value)
        val trimmed = text.removeSuffix(",0").removeSuffix(".0")
        return "$trimmed $suffix"
    }

    /** Sépare « 36 Mo » en (« 36 », « Mo ») pour le bandeau de statistiques. */
    fun splitValueUnit(text: String): Pair<String, String> {
        val index = text.lastIndexOf(' ')
        return if (index <= 0) text to "" else text.substring(0, index) to text.substring(index + 1)
    }
}
