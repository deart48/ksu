package com.example.myvoronesh.core.platform

interface TokenStore {
    fun getString(key: String, defaultValue: String? = null): String?
    fun putString(key: String, value: String?)
    fun getLong(key: String, defaultValue: Long = 0L): Long
    fun putLong(key: String, value: Long)
    fun clear()
}

expect class SecureStorage : TokenStore {
    override fun getString(key: String, defaultValue: String?): String?
    override fun putString(key: String, value: String?)
    override fun getLong(key: String, defaultValue: Long): Long
    override fun putLong(key: String, value: Long)
    override fun clear()
}
