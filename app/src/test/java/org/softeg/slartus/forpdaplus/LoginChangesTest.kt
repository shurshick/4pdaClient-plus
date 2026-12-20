package org.softeg.slartus.forpdaplus

import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.softeg.slartus.forpdaplus.core.entities.UserInfo
import org.softeg.slartus.forpdaplus.repositories.loginChanges

class LoginChangesTest {
    @Test
    fun reloadsOnlyOnLoginOrAccountChange() = runBlocking {
        val account = UserInfo(id = "1", name = "Member", logined = true)
        val guest = UserInfo(name = "Guest")
        val changes = flowOf(account, account.copy(qmsCount = 2), account.copy(mentionsCount = 5),
            guest, account, account.copy(reputation = "42"), account.copy(id = "2"))
            .loginChanges().toList()
        assertEquals(listOf("1", "2"), changes)
    }
}
