package com.masverr.appadv

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class PrefsManager(context: Context) {
    private val prefs = context.getSharedPreferences("appadv_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    companion object {
        const val KEY_SELECTED_APPS = "selected_apps"
        const val KEY_INTERVAL = "interval_seconds"
        const val KEY_SETS = "app_sets"
        const val KEY_PAUSE_ON_SCREEN_OFF = "pause_screen_off"
        const val DEFAULT_INTERVAL = 30
    }

    var intervalSeconds: Int
        get() = prefs.getInt(KEY_INTERVAL, DEFAULT_INTERVAL)
        set(value) = prefs.edit().putInt(KEY_INTERVAL, value).apply()

    var pauseOnScreenOff: Boolean
        get() = prefs.getBoolean(KEY_PAUSE_ON_SCREEN_OFF, true)
        set(value) = prefs.edit().putBoolean(KEY_PAUSE_ON_SCREEN_OFF, value).apply()

    fun saveSelectedApps(packages: List<String>) {
        prefs.edit().putString(KEY_SELECTED_APPS, gson.toJson(packages)).apply()
    }

    fun loadSelectedApps(): List<String> {
        val json = prefs.getString(KEY_SELECTED_APPS, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<String>>() {}.type
            gson.fromJson(json, type)
        } catch (e: Exception) { emptyList() }
    }

    fun saveSets(sets: List<AppSet>) {
        prefs.edit().putString(KEY_SETS, gson.toJson(sets)).apply()
    }

    fun loadSets(): MutableList<AppSet> {
        val json = prefs.getString(KEY_SETS, null) ?: return mutableListOf()
        return try {
            val type = object : TypeToken<MutableList<AppSet>>() {}.type
            gson.fromJson(json, type)
        } catch (e: Exception) { mutableListOf() }
    }

    fun addSet(set: AppSet) {
        val sets = loadSets()
        sets.removeIf { it.name == set.name }
        sets.add(0, set)
        saveSets(sets)
    }

    fun deleteSet(name: String) {
        val sets = loadSets()
        sets.removeIf { it.name == name }
        saveSets(sets)
    }
}
