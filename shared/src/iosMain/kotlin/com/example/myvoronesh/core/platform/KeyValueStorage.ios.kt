package com.example.myvoronesh.core.platform

import platform.Foundation.NSUserDefaults

actual class KeyValueStorage {

    private val defaults = NSUserDefaults.standardUserDefaults

    actual fun getBoolean(key: String, defaultValue: Boolean): Boolean {
        return if (defaults.objectForKey(key) == null) {
            defaultValue
        } else {
            defaults.boolForKey(key)
        }
    }

    actual fun putBoolean(key: String, value: Boolean) {
        defaults.setBool(value, forKey = key)
    }

    actual fun getString(key: String, defaultValue: String?): String? {
        return defaults.stringForKey(key) ?: defaultValue
    }

    actual fun putString(key: String, value: String?) {
        if (value == null) {
            defaults.removeObjectForKey(key)
        } else {
            defaults.setObject(value, forKey = key)
        }
    }

    actual fun remove(key: String) {
        defaults.removeObjectForKey(key)
    }
}
