package com.mirabelle.shared.dto

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.serialization.json.Json

class AuthSessionStatusDtoTest {
    @Test
    fun sessionsFromOlderServersHaveNoAccountManagementAction() {
        for (mode in AuthModeDto.entries) {
            val session =
                Json.decodeFromString<AuthSessionStatusDto>(
                    """{"mode":"${mode.name}","authenticated":true}"""
                )
            assertNull(session.accountManagementUrl)
        }
    }

    @Test
    fun hostedSessionRetainsItsConfiguredAccountDestination() {
        val session =
            Json.decodeFromString<AuthSessionStatusDto>(
                """{"mode":"ExternalJwt","authenticated":true,"accountManagementUrl":"https://accounts.hosting.test/account"}"""
            )
        assertEquals("https://accounts.hosting.test/account", session.accountManagementUrl)
    }
}
