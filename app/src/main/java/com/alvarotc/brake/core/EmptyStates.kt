package com.alvarotc.brake.core

import androidx.annotation.StringRes
import com.alvarotc.brake.R

/** A screen with nothing to show yet: one picture, one line, one next step. */
enum class EmptyState(val illustration: Illustration, @StringRes val title: Int, @StringRes val body: Int) {
    ACTIVITY(Illustration.EMPTY_ACTIVITY, R.string.empty_activity_title, R.string.empty_activity_body),
    NO_APPS(Illustration.EMPTY_NO_APPS, R.string.empty_no_apps_title, R.string.empty_no_apps_body),
    ONLY_DEFAULT(Illustration.EMPTY_ONLY_DEFAULT, R.string.empty_only_default_title, R.string.empty_only_default_body),
    NO_CONNECTION(Illustration.EMPTY_NO_CONNECTION, R.string.empty_no_connection_title, R.string.empty_no_connection_body),
    KEY_LOST(Illustration.EMPTY_KEY_LOST, R.string.empty_key_lost_title, R.string.empty_key_lost_body),
}
