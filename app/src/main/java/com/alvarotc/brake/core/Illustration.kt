package com.alvarotc.brake.core

/**
 * The bundled illustrations. [drawable] is the resource name (res/drawable-nodpi, WebP), written by
 * tools/illustrations.sh. Four of them are placeholders until the redo is approved; the files keep their names,
 * so swapping the art needs no code.
 */
enum class Illustration(val drawable: String) {
    TUT_WHAT_IT_DOES("ill_tut_que_hace"),
    TUT_KEY("ill_tut_llave"),
    TUT_TWO_WAYS("ill_tut_dos_formas"),
    TUT_WHAT_BLOCKS("ill_tut_que_se_bloquea"),
    TUT_CODES("ill_tut_codigos"),
    TUT_CONNECTION("ill_tut_conexion"),
    EMPTY_ACTIVITY("ill_empty_activity"),
    EMPTY_KEY_LOST("ill_empty_llave_perdida"),
    EMPTY_NO_APPS("ill_empty_sin_apps"),
    EMPTY_ONLY_DEFAULT("ill_empty_solo_default"),
    EMPTY_NO_CONNECTION("ill_empty_sin_conexion"),
    PAIR_WAITING("ill_pair_espera"),
    PAIR_SUCCESS("ill_pair_exito"),
    PAIR_KEY_TYPES("ill_pair_tipos_llave"),
}
