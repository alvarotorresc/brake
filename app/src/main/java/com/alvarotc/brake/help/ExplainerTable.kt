package com.alvarotc.brake.help

/**
 * Every explanation the app gives, as one table: title, plain-language body, the one-line helper that sits under a
 * risky switch, and the diagram (320 by 128 dp, coordinates from design B2). Strings live here, apart from the UI,
 * so moving them to string resources later is one mechanical pass.
 */
object Explainers {
    fun of(concept: Concept): Explainer = table.getValue(concept)

    /** The Help screen's topics, grouped by what the person is trying to do. Privacy is reached from About. */
    val helpGroups: List<HelpGroup> = listOf(
        HelpGroup("Locking", listOf(Concept.LOCK_TYPES, Concept.STRICT, Concept.PAUSE)),
        HelpGroup("Blocking", listOf(Concept.ALWAYS, Concept.SECTIONS, Concept.WEBSITES, Concept.PROFILES)),
        HelpGroup("Key and codes", listOf(Concept.CODES, Concept.REPLACE)),
        HelpGroup("Permissions", listOf(Concept.CONNECTION, Concept.A11Y, Concept.DND, Concept.HARDEN)),
    )

    private val table: Map<Concept, Explainer> = mapOf(
    Concept.LOCK_TYPES to Explainer(
        title = "Locked by key, locked from app",
        body = "A lock you start with the key can only be ended with the key. A lock you start from the app can be ended from the app, or with the key. Use the key for the hours you do not trust yourself.",
        helper = null,
        diagram = Diagram(
            Tile(16, 14, Glyph.KEY, TileStyle.KEY),
            Arrow(72, 30),
            Tile(96, 14, Glyph.LOCK, TileStyle.PLAIN),
            Label(82, 88, "Locked by key"),
            Label(82, 106, "Only the key opens it", secondary = true),
            Tile(172, 14, Glyph.DEVICE_MOBILE, TileStyle.SOFT),
            Arrow(228, 30),
            Tile(252, 14, Glyph.LOCK_OPEN, TileStyle.PLAIN, Badge.KEY),
            Label(238, 88, "Locked from app"),
            Label(238, 106, "Key or app opens it", secondary = true),
        ),
    ),
    Concept.STRICT to Explainer(
        title = "Strict mode",
        body = "While strict mode is on, emergency codes and pauses stop working. Only your key unlocks the phone, and strict mode cannot be turned off early. If you lose the key meanwhile, you wait until it ends.",
        helper = "Codes and pauses stop working. Only your key unlocks.",
        diagram = Diagram(
            Tile(42, 14, Glyph.PASSWORD, TileStyle.PLAIN, Badge.NO),
            Label(68, 88, "Codes"),
            Tile(134, 14, Glyph.PAUSE_CIRCLE, TileStyle.PLAIN, Badge.NO),
            Label(160, 88, "Pause"),
            Tile(226, 14, Glyph.KEY, TileStyle.KEY, Badge.YES),
            Label(252, 88, "Key works"),
            Label(160, 110, "Strict mode: only the key works", secondary = true),
        ),
    ),
    Concept.PAUSE to Explainer(
        title = "5-minute pause",
        body = "A pause opens your blocked apps for 5 minutes, once a day, while a lock is on. Use it for the one thing you really needed. The lock comes back by itself when the time is up.",
        helper = "Once a day, 5 minutes. Not in strict mode.",
        diagram = Diagram(
            Tile(76, 14, Glyph.PAUSE_CIRCLE, TileStyle.SOFT),
            Label(102, 88, "5 minutes open"),
            Arrow(150, 30),
            Tile(192, 14, Glyph.LOCK, TileStyle.PLAIN),
            Label(218, 88, "Lock returns"),
            Label(160, 110, "Once a day, per profile", secondary = true),
        ),
    ),
    Concept.ALWAYS to Explainer(
        title = "Always blocked",
        body = "Things on this list are blocked all the time, locked or not. Use it for habits you want gone every day, like Shorts inside an app you still need.",
        helper = "Blocked even when the phone is unlocked.",
        diagram = Diagram(
            Tile(90, 20, Glyph.LOCK, TileStyle.PLAIN),
            Label(116, 94, "Locked only"),
            Label(116, 112, "While locked", secondary = true),
            Label(160, 51, "or", secondary = true),
            Tile(178, 20, Glyph.PROHIBIT, TileStyle.SOFT),
            Label(204, 94, "Always"),
            Label(204, 112, "Locked or not", secondary = true),
        ),
    ),
    Concept.SECTIONS to Explainer(
        title = "Sections",
        body = "A section is one part of an app, like Reels in Instagram or Shorts in YouTube. Blocking a section keeps the rest of the app working. It needs the accessibility service to see which screen is open.",
        helper = "Needs the accessibility service.",
        diagram = Diagram(
            Tile(42, 14, Glyph.FILM_STRIP, TileStyle.PLAIN, Badge.NO),
            Label(68, 88, "Reels"),
            Tile(134, 14, Glyph.NEWSPAPER, TileStyle.PLAIN, Badge.YES),
            Label(160, 88, "Feed"),
            Tile(226, 14, Glyph.CHAT_CIRCLE, TileStyle.PLAIN, Badge.YES),
            Label(252, 88, "Chats"),
            Label(160, 110, "Only the Reels are blocked", secondary = true),
        ),
    ),
    Concept.WEBSITES to Explainer(
        title = "Websites",
        body = "Add a site and the browser cannot open it while the block is on. Its subdomains are blocked too. This works in Chrome, Brave and Firefox, and it needs the accessibility service.",
        helper = "Chrome, Brave and Firefox only.",
        diagram = Diagram(
            Tile(78, 14, Glyph.GLOBE, TileStyle.PLAIN, Badge.NO),
            Label(104, 88, "example.com"),
            Plus(150, 30),
            Tile(190, 14, Glyph.TREE_STRUCTURE, TileStyle.PLAIN, Badge.NO),
            Label(216, 88, "Its subdomains"),
            Label(160, 110, "Works in Chrome, Brave and Firefox", secondary = true),
        ),
    ),
    Concept.PROFILES to Explainer(
        title = "Profiles and schedules",
        body = "A profile is a list of apps, sections and websites, such as Work or Night. The key locks your default profile. The Lock button on Home locks the one you pick. A schedule locks a profile by itself on the days and hours you choose.",
        helper = "The key locks one profile. Home locks the one you pick.",
        diagram = Diagram(
            Tile(16, 14, Glyph.USER_CIRCLE, TileStyle.PLAIN),
            Arrow(72, 30),
            Tile(96, 14, Glyph.KEY, TileStyle.KEY),
            Label(82, 88, "Default"),
            Label(82, 106, "Key locks it", secondary = true),
            Tile(172, 14, Glyph.BRIEFCASE, TileStyle.SOFT),
            Arrow(228, 30),
            Tile(252, 14, Glyph.CALENDAR_CHECK, TileStyle.SOFT),
            Label(238, 88, "Work"),
            Label(238, 106, "Locks itself, weekdays", secondary = true),
        ),
    ),
    Concept.CODES to Explainer(
        title = "Emergency codes",
        body = "Codes are your way out if the key is lost or broken. You have 3 at a time and each one works once, so 2 of 3 left means one was used. A valid code unlocks the phone and lets you pair a new key. Keep them somewhere other than this phone.",
        helper = "Each code works once.",
        diagram = Diagram(
            Tile(46, 20, Glyph.KEY, TileStyle.KEY, Badge.NO),
            Label(72, 94, "Key lost"),
            Arrow(106, 36),
            Tile(134, 20, Glyph.PASSWORD, TileStyle.SOFT),
            Label(160, 94, "Use a code"),
            Arrow(194, 36),
            Tile(222, 20, Glyph.LOCK_OPEN, TileStyle.PLAIN),
            Label(248, 94, "Unlocked"),
        ),
    ),
    Concept.REPLACE to Explainer(
        title = "Replace key",
        body = "Use this when you get a new key. Tap your current key to allow it, then tap the new one. The old key stops working. If you lost the old one, use an emergency code instead.",
        helper = "Needs your current key or a code.",
        diagram = Diagram(
            Tile(90, 20, Glyph.KEY, TileStyle.KEY, Badge.NO),
            Label(116, 94, "Old key"),
            Arrow(150, 36),
            Tile(178, 20, Glyph.KEY, TileStyle.KEY, Badge.YES),
            Label(204, 94, "New key"),
        ),
    ),
    Concept.CONNECTION to Explainer(
        title = "Connection",
        body = "Android does not let an app pause other apps on its own. Brake gets that permission through Wireless debugging, a developer feature of your phone. You pair once, and after a reboot it reconnects by itself on Wi-Fi. Without it, a lock cannot pause anything.",
        helper = "Needed to pause apps. Set up once.",
        diagram = Diagram(
            Tile(46, 14, Glyph.DEVICE_MOBILE, TileStyle.PLAIN),
            Label(72, 88, "Phone"),
            Arrow(106, 30),
            Tile(134, 14, Glyph.WIFI_HIGH, TileStyle.SOFT),
            Label(160, 88, "Wi-Fi"),
            Arrow(194, 30),
            Tile(222, 14, Glyph.PLUGS_CONNECTED, TileStyle.SOFT),
            Label(248, 88, "Connected"),
            Label(160, 110, "Pair once. It reconnects on Wi-Fi.", secondary = true),
        ),
    ),
    Concept.A11Y to Explainer(
        title = "Accessibility service",
        body = "Brake uses Android's accessibility service to notice when you open a blocked section or website. It does this by checking which screen is open. It is a powerful permission, and Brake uses it only for that. You turn it on in Android settings.",
        helper = "Needed for sections and websites.",
        diagram = Diagram(
            Tile(68, 14, Glyph.PERSON_ARMS_SPREAD, TileStyle.SOFT),
            Label(94, 88, "Accessibility"),
            Arrow(150, 30),
            Tile(200, 14, Glyph.EYE, TileStyle.PLAIN),
            Label(226, 88, "Sees the open screen"),
            Label(160, 110, "Used only to find blocked parts", secondary = true),
        ),
    ),
    Concept.DND to Explainer(
        title = "Do Not Disturb",
        body = "While you are locked, Brake can turn on Do Not Disturb so notifications stay quiet. It switches back when the lock ends. You grant Do Not Disturb access once in Android settings.",
        helper = "Quiet while locked. Back to normal at unlock.",
        diagram = Diagram(
            Tile(16, 14, Glyph.LOCK, TileStyle.PLAIN),
            Arrow(72, 30),
            Tile(96, 14, Glyph.BELL_SLASH, TileStyle.SOFT),
            Label(82, 88, "While locked"),
            Label(82, 106, "Quiet", secondary = true),
            Tile(172, 14, Glyph.LOCK_OPEN, TileStyle.PLAIN),
            Arrow(228, 30),
            Tile(252, 14, Glyph.BELL, TileStyle.PLAIN),
            Label(238, 88, "Lock ends"),
            Label(238, 106, "Back to normal", secondary = true),
        ),
    ),
    Concept.HARDEN to Explainer(
        title = "Harden",
        body = "Harden stops anyone from uninstalling Brake or force-stopping it, including you. If the app breaks, only a factory reset removes it. Pair a key and save your emergency codes first. Your key turns Harden off.",
        helper = "Blocks uninstall and force stop. Your key turns it off.",
        diagram = Diagram(
            Tile(42, 14, Glyph.SHIELD_CHECK, TileStyle.SOFT),
            Label(68, 88, "Harden on"),
            Tile(134, 14, Glyph.TRASH, TileStyle.PLAIN, Badge.NO),
            Label(160, 88, "Uninstall"),
            Tile(226, 14, Glyph.HAND_PALM, TileStyle.PLAIN, Badge.NO),
            Label(252, 88, "Force stop"),
            Label(160, 110, "Your key turns it off.", secondary = true),
        ),
    ),
    Concept.PRIVACY to Explainer(
        title = "Privacy",
        body = "Brake has no account, no analytics and no servers. Your lists and settings stay on this phone. " +
            "The network permission is only used to find and talk to your own phone over Wireless debugging.",
        helper = null,
        diagram = Diagram(
            Tile(42, 14, Glyph.USER_CIRCLE, TileStyle.PLAIN, Badge.NO),
            Label(68, 88, "No account"),
            Tile(134, 14, Glyph.CHART_LINE_UP, TileStyle.PLAIN, Badge.NO),
            Label(160, 88, "No analytics"),
            Tile(226, 14, Glyph.DEVICE_MOBILE, TileStyle.SOFT, Badge.YES),
            Label(252, 88, "On this phone"),
            Label(160, 110, "Your lists and settings stay here", secondary = true),
        ),
    ),
    )
}
