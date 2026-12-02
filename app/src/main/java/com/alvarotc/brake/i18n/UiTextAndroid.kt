package com.alvarotc.brake.i18n

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.alvarotc.brake.core.TextSource
import com.alvarotc.brake.core.UiText
import com.alvarotc.brake.core.resolve

/** Resolves against [Context.getResources], so it follows the app language. */
class ContextTextSource(private val context: Context) : TextSource {
    override fun string(id: Int, args: Array<Any>): String = context.resources.getString(id, *args)
    override fun plural(id: Int, count: Int, args: Array<Any>): String = context.resources.getQuantityString(id, count, *args)
}

fun UiText.asString(context: Context): String = resolve(ContextTextSource(context))

/** For Compose call sites: recomposes when the configuration (language) changes. */
@Composable
fun UiText.asString(): String = asString(LocalContext.current)
