package com.alvarotc.brake.i18n

import com.alvarotc.brake.core.TextSource
import com.alvarotc.brake.core.UiText
import com.alvarotc.brake.core.resolve
import org.w3c.dom.Element
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/** One a strings.xml, read as plain XML so unit tests can check the real copy without Android. */
class StringResources private constructor(
    val strings: Map<String, String>,
    val plurals: Map<String, Map<String, String>>,
    /** Names marked translatable="false". */
    val untranslatable: Set<String>,
) {
    companion object {
        private const val RES = "src/main/res"

        val english: StringResources by lazy { load("values") }
        val spanish: StringResources by lazy { load("values-es") }

        fun load(folder: String): StringResources {
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("$RES/$folder/strings.xml"))
            val strings = linkedMapOf<String, String>()
            val untranslatable = linkedSetOf<String>()
            val plurals = linkedMapOf<String, Map<String, String>>()
            val nodes = doc.documentElement.childNodes
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as? Element ?: continue
                val name = el.getAttribute("name")
                when (el.tagName) {
                    "string" -> {
                        strings[name] = unescape(el.textContent)
                        if (el.getAttribute("translatable") == "false") untranslatable += name
                    }
                    "plurals" -> {
                        val items = linkedMapOf<String, String>()
                        val kids = el.getElementsByTagName("item")
                        for (j in 0 until kids.length) {
                            val item = kids.item(j) as Element
                            items[item.getAttribute("quantity")] = unescape(item.textContent)
                        }
                        plurals[name] = items
                    }
                }
            }
            return StringResources(strings, plurals, untranslatable)
        }

        /** Android's string escapes: `\'`, `\"`, `\n`, `\\`, `\@`, `\?`. */
        private fun unescape(raw: String): String = buildString {
            var i = 0
            while (i < raw.length) {
                val ch = raw[i]
                if (ch == '\\' && i + 1 < raw.length) {
                    i++
                    append(if (raw[i] == 'n') '\n' else raw[i])
                } else {
                    append(ch)
                }
                i++
            }
        }

        /** Resource ids to names, read from the generated R class. */
        val stringNames: Map<Int, String> by lazy { namesOf("com.alvarotc.brake.R\$string") }
        val pluralNames: Map<Int, String> by lazy { namesOf("com.alvarotc.brake.R\$plurals") }

        private fun namesOf(className: String): Map<Int, String> =
            Class.forName(className).fields.associate { it.getInt(null) to it.name }
    }

    /** A [TextSource] over these files, so `UiText.resolve` gives the real words. English plural rule: 1 is one. */
    fun source(locale: Locale = Locale.ENGLISH): TextSource = object : TextSource {
        override fun string(id: Int, args: Array<Any>): String {
            val name = stringNames.getValue(id)
            return String.format(locale, strings.getValue(name), *args)
        }

        override fun plural(id: Int, count: Int, args: Array<Any>): String {
            val name = pluralNames.getValue(id)
            val items = plurals.getValue(name)
            val quantity = if (count == 1) "one" else "other"
            return String.format(locale, items[quantity] ?: items.getValue("other"), *args)
        }
    }
}

/** The English words of a [UiText], for assertions. */
fun UiText.en(): String = resolve(StringResources.english.source())

fun stringEn(id: Int, vararg args: Any): String = StringResources.english.source().string(id, arrayOf(*args))
