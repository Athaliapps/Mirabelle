package com.mirabelle.app.auth

import kotlinx.cinterop.CValuesRef
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDataCreate
import platform.CoreFoundation.CFDataGetBytePtr
import platform.CoreFoundation.CFDataGetLength
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFDictionarySetValue
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.CFStringCreateWithCString
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFAllocatorDefault
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFStringEncodingUTF8
import platform.Foundation.NSURL
import platform.Foundation.NSUserDefaults
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.SecItemUpdate
import platform.Security.errSecItemNotFound
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnData
import platform.Security.kSecValueData
import platform.UIKit.UIApplication
import platform.posix.memcpy

actual object AuthCredentialStore {
    private const val SERVICE = "com.mirabelle.app.auth"
    private const val ACCOUNT = "authorization-header"
    private const val LEGACY_AUTH_HEADER_KEY = "mirabelle-authorization-header"

    actual fun loadAuthorizationHeader(): String? {
        val header = loadFromKeychain()
        if (!header.isNullOrBlank()) return header

        val legacyHeader =
            NSUserDefaults.standardUserDefaults.stringForKey(LEGACY_AUTH_HEADER_KEY)?.takeIf {
                it.isNotBlank()
            }
        if (legacyHeader != null) {
            saveAuthorizationHeader(legacyHeader)
            NSUserDefaults.standardUserDefaults.removeObjectForKey(LEGACY_AUTH_HEADER_KEY)
        }
        return legacyHeader
    }

    actual fun saveAuthorizationHeader(header: String?) {
        if (header.isNullOrBlank()) {
            deleteFromKeychain()
            NSUserDefaults.standardUserDefaults.removeObjectForKey(LEGACY_AUTH_HEADER_KEY)
        } else {
            saveToKeychain(header)
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun loadFromKeychain(): String? = memScoped {
        val result = alloc<CFTypeRefVar>()
        val status = SecItemCopyMatching(keychainQuery(returnData = true), result.ptr)
        if (status != errSecSuccess) return@memScoped null

        val data: CFDataRef? = result.value?.reinterpret()
        data?.toByteArray()?.decodeToString()
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun saveToKeychain(header: String) {
        val data = header.encodeToByteArray().toCfData() ?: return
        val attributes = mutableCfDictionary()
        attributes.setCfValue(kSecValueData, data)

        val status = SecItemUpdate(keychainQuery(), attributes)
        if (status == errSecItemNotFound) {
            val item = keychainQuery()
            item.setCfValue(kSecValueData, data)
            SecItemAdd(item, null)
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun deleteFromKeychain() {
        SecItemDelete(keychainQuery())
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun keychainQuery(returnData: Boolean = false): CFDictionaryRef =
        mutableCfDictionary().apply {
            setCfValue(kSecClass, kSecClassGenericPassword)
            setCfValue(kSecAttrService, SERVICE.toCfString())
            setCfValue(kSecAttrAccount, ACCOUNT.toCfString())
            setCfValue(kSecAttrAccessible, kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly)
            if (returnData) {
                setCfValue(kSecReturnData, kCFBooleanTrue)
                setCfValue(kSecMatchLimit, kSecMatchLimitOne)
            }
        }

    @OptIn(ExperimentalForeignApi::class)
    private fun mutableCfDictionary(): CFMutableDictionaryRef =
        CFDictionaryCreateMutable(kCFAllocatorDefault, 0, null, null)
            ?: error("Could not create Keychain query")

    @OptIn(ExperimentalForeignApi::class)
    private fun CFMutableDictionaryRef.setCfValue(key: CValuesRef<*>?, value: CValuesRef<*>?) {
        CFDictionarySetValue(this, key, value)
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun String.toCfString() =
        CFStringCreateWithCString(kCFAllocatorDefault, this, kCFStringEncodingUTF8)

    @OptIn(ExperimentalForeignApi::class)
    private fun ByteArray.toCfData(): CFDataRef? = usePinned { pinned ->
        CFDataCreate(kCFAllocatorDefault, pinned.addressOf(0).reinterpret(), size.convert())
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun CFDataRef.toByteArray(): ByteArray {
        val size = CFDataGetLength(this).toInt()
        val bytes = ByteArray(size)
        val source = CFDataGetBytePtr(this) ?: return bytes
        bytes.usePinned { pinned -> memcpy(pinned.addressOf(0), source, size.convert()) }
        return bytes
    }
}

actual object ExternalUrlLauncher {
    actual fun open(url: String) {
        NSURL.URLWithString(url)?.let { UIApplication.sharedApplication.openURL(it) }
    }
}
