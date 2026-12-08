package com.quriva.app.data

/** Stored by key so backups survive renaming or reordering the choices in the UI. */
enum class PlayerScenery(val key: String) {
    ORIGINAL("original"), DUNES("dunes"), LAKE("lake"), FOREST("forest");

    companion object {
        fun fromKey(key: String?): PlayerScenery = entries.firstOrNull { it.key == key } ?: ORIGINAL
    }
}
