package com.synqt.sdk

import com.synqt.sdk.internal.parseErrors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ErrorParsingTest {

    private val refused = """[{"code":"INVALID_ACCOUNT_NUMBER","description":"Bad account","attrCode":"account.accountNumber","attrValue":"1234567890"}]"""

    @Test
    fun errorsKeepCodeAndFieldButNeverTheValue() {
        val error = SynqtException(406, parseErrors(refused))
        assertEquals(listOf(SynqtError("INVALID_ACCOUNT_NUMBER", "account.accountNumber", "Bad account")), error.errors)
        assertEquals("SYNQT HTTP 406: INVALID_ACCOUNT_NUMBER (account.accountNumber)", error.message)
        assertFalse(error.toString().contains("1234567890"))
    }

    @Test
    fun aBodyThatIsNotJsonGivesNoErrors() {
        assertEquals(emptyList<SynqtError>(), parseErrors("<html>"))
    }
}
