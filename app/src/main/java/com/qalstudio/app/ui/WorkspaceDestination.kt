package com.qalstudio.app.ui

enum class WorkspaceDestination(val amharic: String, val english: String) {
    HOME("መነሻ", "Home"),
    BIBLE("መጽሐፍ", "Bible"),
    SERMON("ስብከት", "Sermon"),
    RECORDING("ቅጂ", "Record"),
    LIBRARY("ቤተ መጻሕፍት", "Library");

    fun label(english: Boolean): String = if (english) this.english else amharic

    companion object {
        fun fromStoredName(value: String): WorkspaceDestination =
            entries.firstOrNull { it.name == value } ?: HOME
    }
}
