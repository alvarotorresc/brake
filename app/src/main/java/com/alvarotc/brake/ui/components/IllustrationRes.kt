package com.alvarotc.brake.ui.components

import androidx.annotation.DrawableRes
import com.alvarotc.brake.R
import com.alvarotc.brake.core.Illustration

/** The WebP resource of each illustration. Exhaustive, so a new entry cannot ship without its file. */
@get:DrawableRes
val Illustration.res: Int
    get() = when (this) {
        Illustration.TUT_WHAT_IT_DOES -> R.drawable.ill_tut_que_hace
        Illustration.TUT_KEY -> R.drawable.ill_tut_llave
        Illustration.TUT_TWO_WAYS -> R.drawable.ill_tut_dos_formas
        Illustration.TUT_WHAT_BLOCKS -> R.drawable.ill_tut_que_se_bloquea
        Illustration.TUT_CODES -> R.drawable.ill_tut_codigos
        Illustration.TUT_CONNECTION -> R.drawable.ill_tut_conexion
        Illustration.EMPTY_ACTIVITY -> R.drawable.ill_empty_activity
        Illustration.EMPTY_KEY_LOST -> R.drawable.ill_empty_llave_perdida
        Illustration.EMPTY_NO_APPS -> R.drawable.ill_empty_sin_apps
        Illustration.EMPTY_ONLY_DEFAULT -> R.drawable.ill_empty_solo_default
        Illustration.EMPTY_NO_CONNECTION -> R.drawable.ill_empty_sin_conexion
        Illustration.PAIR_WAITING -> R.drawable.ill_pair_espera
        Illustration.PAIR_SUCCESS -> R.drawable.ill_pair_exito
        Illustration.PAIR_KEY_TYPES -> R.drawable.ill_pair_tipos_llave
    }
