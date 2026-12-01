package com.alvarotc.sleepnfc.core

import org.junit.Assert.assertEquals
import org.junit.Test

class AppFilterTest {
    private val all = listOf(
        "com.alvarotc.sleepnfc", "com.android.settings", "com.google.android.dialer",
        "com.google.android.apps.nexuslauncher", "com.google.android.youtube", "com.android.chrome",
        "com.instagram.android", "com.android.chrome",
    )

    @Test fun keepsSystemAppsButExcludesProtectedOnes() {
        val r = AppFilter.blockable(
            all, "com.alvarotc.sleepnfc", "com.android.settings",
            listOf("com.google.android.dialer", null), listOf("com.google.android.apps.nexuslauncher"),
        )
        assertEquals(listOf("com.google.android.youtube", "com.android.chrome", "com.instagram.android"), r)
    }

    @Test fun nullResolutionsExcludeOnlySelf() {
        val r = AppFilter.blockable(all, "com.alvarotc.sleepnfc", null, listOf(null), emptyList())
        assertEquals(6, r.size)
    }
}
