package com.alvarotc.brake.i18n

import com.alvarotc.brake.R
import com.alvarotc.brake.core.UiText
import com.alvarotc.brake.core.resolve
import com.alvarotc.brake.core.uiPlural
import com.alvarotc.brake.core.uiRaw
import com.alvarotc.brake.core.uiText
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class UiTextTest {
    private val english = StringResources.english.source()
    private val spanish = StringResources.spanish.source(Locale("es"))

    @Test fun rawIsReturnedAsIs() {
        assertEquals("Trabajo", uiRaw("Trabajo").resolve(english))
    }

    @Test fun resolvesAStringWithArguments() {
        assertEquals("The key now locks Work.", uiText(R.string.msg_default_set_named, "Work").resolve(english))
        assertEquals("La llave ahora bloquea Trabajo.", uiText(R.string.msg_default_set_named, "Trabajo").resolve(spanish))
    }

    @Test fun nestedTextIsResolvedBeforeItIsFormatted() {
        val until = uiText(R.string.fmt_until_clock, "23:40")
        assertEquals("Locked until 23:40", uiText(R.string.notice_locked_until, until).resolve(english))
        assertEquals("Bloqueado hasta las 23:40", uiText(R.string.notice_locked_until, until).resolve(spanish))
    }

    @Test fun numbersStayNumbers() {
        assertEquals("Step 2 of 6", uiText(R.string.tut_progress, 2, 6).resolve(english))
        assertEquals("Paso 2 de 6", uiText(R.string.tut_progress, 2, 6).resolve(spanish))
    }

    @Test fun pluralPicksTheQuantity() {
        assertEquals("1 day", uiPlural(R.plurals.fmt_days, 1, 1).resolve(english))
        assertEquals("3 days", uiPlural(R.plurals.fmt_days, 3, 3).resolve(english))
        assertEquals("0 days", uiPlural(R.plurals.fmt_days, 0, 0).resolve(english))
        assertEquals("1 día", uiPlural(R.plurals.fmt_days, 1, 1).resolve(spanish))
        assertEquals("3 días", uiPlural(R.plurals.fmt_days, 3, 3).resolve(spanish))
    }

    @Test fun sameDescriptionGivesEqualValues() {
        assertEquals(uiText(R.string.msg_failure), UiText.Res(R.string.msg_failure))
        assertEquals(uiPlural(R.plurals.fmt_apps, 2, 2), UiText.Plural(R.plurals.fmt_apps, 2, listOf(2)))
    }
}
