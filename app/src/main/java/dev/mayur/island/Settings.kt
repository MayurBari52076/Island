package dev.mayur.island

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore

val Context.store by preferencesDataStore("settings")
val ENABLED = booleanPreferencesKey("enabled")
val PRIVACY = booleanPreferencesKey("privacy")
val GUIDE = booleanPreferencesKey("guide")

class Dial(val name: String, val default: Int, val range: IntRange) {
    val key = intPreferencesKey(name)
}
val X = Dial("X offset", 0, -100..100)
val Y = Dial("Y offset", 0, -30..60)
val W = Dial("Width", 100, 24..240)
val H = Dial("Height", 32, 16..64)
val CORNER = Dial("Corner radius", 16, 0..32)
val DIALS = listOf(X, Y, W, H, CORNER)
