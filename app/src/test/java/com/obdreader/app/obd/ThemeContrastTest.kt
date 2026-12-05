package com.obdreader.app.obd

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Text stays readable in every style, the new day and night looks too: the main, secondary,
 * warning, danger and OK text colours reach 4.5:1 on the page and on raised panels.
 */
class ThemeContrastTest {

    private val themes: File? = listOf(File("src/main/res/values/themes.xml"), File("app/src/main/res/values/themes.xml")).firstOrNull { it.isFile }

    private fun items(body: String): Map<String, String> =
        Regex("""<item name="([^"]+)">([^<]*)</item>""").findAll(body).associate { it.groupValues[1] to it.groupValues[2].trim() }

    private fun colour(hex: String): Int = java.lang.Long.parseLong(hex.removePrefix("#").let { if (it.length == 6) "FF$it" else it }, 16).toInt()

    /** [fg] (which may be see-through) laid over the solid [bg]. */
    private fun over(fg: Int, bg: Int): Int {
        val a = (fg ushr 24) / 255.0
        fun ch(shift: Int) = (((fg shr shift) and 0xFF) * a + ((bg shr shift) and 0xFF) * (1 - a)).toInt()
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    @Test fun textIsReadableInEveryStyle() {
        val xml = themes?.readText() ?: throw AssertionError("themes.xml not found from ${File(".").absolutePath}")
        val styles = Regex("""<style name="([^"]+)" parent="([^"]*)">(.*?)</style>""", RegexOption.DOT_MATCHES_ALL).findAll(xml)
            .associate { it.groupValues[1] to (it.groupValues[2] to items(it.groupValues[3])) }
        fun resolve(style: String, name: String): String? {
            var s: String? = style
            while (s != null) {
                val (parent, own) = styles[s] ?: return null
                own[name]?.let { v -> return if (v.startsWith("?attr/")) resolve(style, v.removePrefix("?attr/")) else v }
                s = parent.takeIf { it in styles }
            }
            return null
        }
        val apps = styles.keys.filter { it.startsWith("Theme.ObdReader") }
        assertTrue(apps.size >= 19)
        for (style in apps) {
            val bg = colour(resolve(style, "obdBg")!!)
            for (surface in listOf("obdBg", "obdSurfaceHigh")) {
                val under = over(colour(resolve(style, surface)!!), bg)
                for (text in listOf("obdTextPrimary", "obdTextSecondary", "obdWarnText", "obdDangerText", "obdOkText")) {
                    val ratio = Contrast.ratio(over(colour(resolve(style, text)!!), under), under)
                    assertTrue("$style $text on $surface is ${"%.2f".format(ratio)}:1", ratio >= 4.5)
                }
            }
        }
    }
}
