package com.example.myvoronesh.core.platform

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanTrue
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.SecItemUpdate
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnData
import platform.Security.kSecValueData
import platform.posix.memcpy

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
actual class SecureStorage : TokenStore {

    private val serviceName = "com.example.myvoronesh.auth"

    actual override fun getString(key: String, defaultValue: String?): String? {
        val data = readData(key) ?: return defaultValue
        val nsString = NSString.create(data = data, encoding = NSUTF8StringEncoding)
        return nsString?.toString() ?: defaultValue
    }

    actual override fun putString(key: String, value: String?) {
        if (value == null) {
            deleteItem(key)
            return
        }
        val nsString = NSString.create(string = value)
        val data = nsString.dataUsingEncoding(NSUTF8StringEncoding) ?: return
        saveData(key, data)
    }

    actual override fun getLong(key: String, defaultValue: Long): Long {
        return getString(key, null)?.toLongOrNull() ?: defaultValue
    }

    actual override fun putLong(key: String, value: Long) {
        putString(key, value.toString())
    }

    actual override fun clear() {
        val query = CFDictionaryCreateMutable(null, 2, null, null) ?: return
        val serviceRef = CFBridgingRetain(serviceName)
        try {
            CFDictionaryAddValue(query, kSecClass, kSecClassGenericPassword)
            CFDictionaryAddValue(query, kSecAttrService, serviceRef)
            SecItemDelete(query)
        } finally {
            if (serviceRef != null) CFRelease(serviceRef)
            CFRelease(query)
        }
    }

    private fun readData(key: String): NSData? = memScoped {
        val query = CFDictionaryCreateMutable(null, 5, null, null) ?: return null
        val serviceRef = CFBridgingRetain(serviceName)
        val accountRef = CFBridgingRetain(key)
        val resultVar = alloc<CFTypeRefVar>()
        try {
            CFDictionaryAddValue(query, kSecClass, kSecClassGenericPassword)
            CFDictionaryAddValue(query, kSecAttrService, serviceRef)
            CFDictionaryAddValue(query, kSecAttrAccount, accountRef)
            CFDictionaryAddValue(query, kSecReturnData, kCFBooleanTrue)
            CFDictionaryAddValue(query, kSecMatchLimit, kSecMatchLimitOne)

            val status = SecItemCopyMatching(query, resultVar.ptr)
            if (status == errSecSuccess) {
                CFBridgingRelease(resultVar.value) as? NSData
            } else {
                null
            }
        } finally {
            if (serviceRef != null) CFRelease(serviceRef)
            if (accountRef != null) CFRelease(accountRef)
            CFRelease(query)
        }
    }

    private fun saveData(key: String, data: NSData) {
        val query = CFDictionaryCreateMutable(null, 3, null, null) ?: return
        val serviceRef = CFBridgingRetain(serviceName)
        val accountRef = CFBridgingRetain(key)
        val dataRef = CFBridgingRetain(data)
        try {
            CFDictionaryAddValue(query, kSecClass, kSecClassGenericPassword)
            CFDictionaryAddValue(query, kSecAttrService, serviceRef)
            CFDictionaryAddValue(query, kSecAttrAccount, accountRef)

            val updateAttrs = CFDictionaryCreateMutable(null, 1, null, null)
            if (updateAttrs != null) {
                CFDictionaryAddValue(updateAttrs, kSecValueData, dataRef)
                val updateStatus = SecItemUpdate(query, updateAttrs)
                CFRelease(updateAttrs)
                if (updateStatus == errSecSuccess) return
            }

            val addAttrs = CFDictionaryCreateMutable(null, 5, null, null) ?: return
            try {
                CFDictionaryAddValue(addAttrs, kSecClass, kSecClassGenericPassword)
                CFDictionaryAddValue(addAttrs, kSecAttrService, serviceRef)
                CFDictionaryAddValue(addAttrs, kSecAttrAccount, accountRef)
                CFDictionaryAddValue(addAttrs, kSecValueData, dataRef)
                CFDictionaryAddValue(
                    addAttrs,
                    kSecAttrAccessible,
                    kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
                )
                SecItemAdd(addAttrs, null)
            } finally {
                CFRelease(addAttrs)
            }
        } finally {
            if (serviceRef != null) CFRelease(serviceRef)
            if (accountRef != null) CFRelease(accountRef)
            if (dataRef != null) CFRelease(dataRef)
            CFRelease(query)
        }
    }

    private fun deleteItem(key: String) {
        val query = CFDictionaryCreateMutable(null, 3, null, null) ?: return
        val serviceRef = CFBridgingRetain(serviceName)
        val accountRef = CFBridgingRetain(key)
        try {
            CFDictionaryAddValue(query, kSecClass, kSecClassGenericPassword)
            CFDictionaryAddValue(query, kSecAttrService, serviceRef)
            CFDictionaryAddValue(query, kSecAttrAccount, accountRef)
            SecItemDelete(query)
        } finally {
            if (serviceRef != null) CFRelease(serviceRef)
            if (accountRef != null) CFRelease(accountRef)
            CFRelease(query)
        }
    }
}
