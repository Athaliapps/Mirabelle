package com.mirabelle.app.auth

import com.mirabelle.app.IosApplication
import com.mirabelle.shared.auth.HostedAuthRuntime
import com.mirabelle.shared.auth.HostedSessionRecord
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
import kotlinx.serialization.json.Json
import platform.CoreFoundation.CFDataCreate
import platform.CoreFoundation.CFDataGetBytePtr
import platform.CoreFoundation.CFDataGetLength
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFDictionarySetValue
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFStringCreateWithCString
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFAllocatorDefault
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFStringEncodingUTF8
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.NSBundle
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
import platform.Security.kSecAttrAccessibleWhenUnlockedThisDeviceOnly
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

    fun readHostedSession(): HostedSessionRecord? =
        loadFromKeychain(hosted = true)?.let { Json.decodeFromString<HostedSessionRecord>(it) }

    fun writeHostedSession(record: HostedSessionRecord?) {
        if (record == null) deleteFromKeychain(hosted = true)
        else saveToKeychain(Json.encodeToString(record), hosted = true)
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun loadFromKeychain(hosted: Boolean = false): String? = memScoped {
        val result = alloc<CFTypeRefVar>()
        val query = keychainQuery(returnData = true, hosted = hosted)
        val status =
            try {
                SecItemCopyMatching(query, result.ptr)
            } finally {
                CFRelease(query)
            }
        if (status == errSecItemNotFound) return@memScoped null
        check(status == errSecSuccess) { "Keychain read failed: $status" }

        val data: CFDataRef? = result.value?.reinterpret()
        try {
            data?.toByteArray()?.decodeToString()
        } finally {
            result.value?.let { CFRelease(it) }
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun saveToKeychain(header: String, hosted: Boolean = false) {
        val data = requireNotNull(header.encodeToByteArray().toCfData())
        val attributes = mutableCfDictionary()
        val query = keychainQuery(hosted = hosted)
        try {
            attributes.setCfValue(kSecValueData, data)
            var status = SecItemUpdate(query, attributes)
            if (status == errSecItemNotFound) {
                query.setCfValue(kSecValueData, data)
                status = SecItemAdd(query, null)
            }
            check(status == errSecSuccess) { "Keychain write failed: $status" }
        } finally {
            CFRelease(data)
            CFRelease(attributes)
            CFRelease(query)
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun deleteFromKeychain(hosted: Boolean = false) {
        val query = keychainQuery(hosted = hosted)
        val status =
            try {
                SecItemDelete(query)
            } finally {
                CFRelease(query)
            }
        check(status == errSecSuccess || status == errSecItemNotFound) {
            "Keychain delete failed: $status"
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun keychainQuery(
        returnData: Boolean = false,
        hosted: Boolean = false,
    ): CFDictionaryRef =
        mutableCfDictionary().apply {
            setCfValue(kSecClass, kSecClassGenericPassword)
            val service =
                (if (hosted) "${NSBundle.mainBundle.bundleIdentifier}.hosted-auth" else SERVICE)
                    .toCfString()
            val account = (if (hosted) "session-v1" else ACCOUNT).toCfString()
            try {
                setCfValue(kSecAttrService, service)
                setCfValue(kSecAttrAccount, account)
            } finally {
                CFRelease(service)
                CFRelease(account)
            }
            setCfValue(
                kSecAttrAccessible,
                if (hosted) kSecAttrAccessibleWhenUnlockedThisDeviceOnly
                else kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly,
            )
            if (returnData) {
                setCfValue(kSecReturnData, kCFBooleanTrue)
                setCfValue(kSecMatchLimit, kSecMatchLimitOne)
            }
        }

    @OptIn(ExperimentalForeignApi::class)
    private fun mutableCfDictionary(): CFMutableDictionaryRef =
        CFDictionaryCreateMutable(
            kCFAllocatorDefault,
            0,
            kCFTypeDictionaryKeyCallBacks.ptr,
            kCFTypeDictionaryValueCallBacks.ptr,
        ) ?: error("Could not create Keychain query")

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
        if (size == 0) return ByteArray(0)
        val bytes = ByteArray(size)
        val source = CFDataGetBytePtr(this) ?: return bytes
        bytes.usePinned { pinned -> memcpy(pinned.addressOf(0), source, size.convert()) }
        return bytes
    }
}

actual object ExternalUrlLauncher {
    actual fun open(url: String) {
        val session = HostedAuthRuntime.session
        if (
            session != null &&
                url.startsWith("${session.config.identityOrigin}/v1/oauth/authorize?")
        ) {
            IosApplication.services.authorize(url) { callback, error ->
                if (callback != null) HostedAuthRuntime.callbacks.trySend(callback)
                else HostedAuthRuntime.browserResults.trySend(error ?: "cancelled")
            }
        } else {
            val target = requireNotNull(NSURL.URLWithString(url))
            check(UIApplication.sharedApplication.canOpenURL(target))
            UIApplication.sharedApplication.openURL(target, emptyMap<Any?, Any>(), null)
        }
    }
}
