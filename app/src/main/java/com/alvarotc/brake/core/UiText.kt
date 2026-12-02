package com.alvarotc.brake.core

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes

/**
 * Text that is decided away from the UI (view model, services, pure core) and turned into a string at the edge,
 * where a Context knows the language. Arguments may themselves be [UiText]; they are resolved first.
 */
sealed interface UiText {
    data class Res(@StringRes val id: Int, val args: List<Any> = emptyList()) : UiText
    data class Plural(@PluralsRes val id: Int, val count: Int, val args: List<Any> = emptyList()) : UiText

    /** Text that is not ours to translate: a profile name, an app name, a system error detail. */
    data class Raw(val value: String) : UiText
}

fun uiText(@StringRes id: Int, vararg args: Any): UiText = UiText.Res(id, args.toList())

fun uiPlural(@PluralsRes id: Int, count: Int, vararg args: Any): UiText = UiText.Plural(id, count, args.toList())

fun uiRaw(value: String): UiText = UiText.Raw(value)

/** Where strings come from. Backed by a Context in the app, by a fake in tests. */
interface TextSource {
    fun string(@StringRes id: Int, args: Array<Any>): String
    fun plural(@PluralsRes id: Int, count: Int, args: Array<Any>): String
}

fun UiText.resolve(source: TextSource): String = when (this) {
    is UiText.Raw -> value
    is UiText.Res -> source.string(id, resolveArgs(args, source))
    is UiText.Plural -> source.plural(id, count, resolveArgs(args, source))
}

private fun resolveArgs(args: List<Any>, source: TextSource): Array<Any> =
    Array(args.size) { (args[it] as? UiText)?.resolve(source) ?: args[it] }
