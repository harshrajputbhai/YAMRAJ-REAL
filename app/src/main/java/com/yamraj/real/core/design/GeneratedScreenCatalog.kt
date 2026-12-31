package com.yamraj.real.core.design

/**
 * Auto-generated from AppRoute in MainActivity.kt + DockTabId.entries.
 * Works for both normal (static) and live/animated wallpapers.
 */
object GeneratedScreenCatalog {
    val wallpaperTargets: List<Pair<String, String>>
        get() = listOf("all" to "All") +
            DockTabId.entries.map {
                it.name.lowercase() to it.name.lowercase().replaceFirstChar { ch -> ch.uppercase() }
            } +
            listOf(
        "vault" to "Vault",
        "labs_tools" to "Labs Tools",
        "notes" to "Notes",
        "torch" to "Torch",
        "battery" to "Battery",
        "network" to "Network",
        "tools" to "Tools"
            )
}
