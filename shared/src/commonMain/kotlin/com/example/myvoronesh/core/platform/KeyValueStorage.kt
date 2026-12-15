package com.example.myvoronesh.core.platform

expect class KeyValueStorage {
    fun getBoolean(key: String, defaultValue: Boolean = false): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun getString(key: String, defaultValue: String? = null): String?
    fun putString(key: String, value: String?)
    fun remove(key: String)
}
