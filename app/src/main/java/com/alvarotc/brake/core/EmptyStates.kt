package com.alvarotc.brake.core

/** A screen with nothing to show yet: one picture, one line, one next step. */
enum class EmptyState(val illustration: Illustration, val title: String, val body: String) {
    ACTIVITY(Illustration.EMPTY_ACTIVITY, "No sessions yet", "Your first lock will show up here."),
    NO_APPS(Illustration.EMPTY_NO_APPS, "Nothing blocked yet", "Pick the apps that pause when you lock."),
    ONLY_DEFAULT(Illustration.EMPTY_ONLY_DEFAULT, "Just Default so far", "Make another profile for work or for nights."),
    NO_CONNECTION(Illustration.EMPTY_NO_CONNECTION, "Not connected", "Without a connection, a lock cannot pause apps."),
    KEY_LOST(Illustration.EMPTY_KEY_LOST, "Lost your key?", "Use an emergency code. Each one works once."),
}
