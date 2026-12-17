package com.synqt.sdk

import com.synqt.sdk.internal.parseOperators
import com.synqt.sdk.internal.parsePaymentOptions
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class PaymentOptionsParsingTest {
    @Test
    fun paymentOperatorsCarryTheirExternalProviders() {
        val ops = parseOperators(JSONObject(
            """{"data":[{"code":"ZA_BANK","name":"A Bank","externalProviders":{"providers":[{"code":"P1","name":"Provider one"},{"name":"no code"}]}},
               {"code":"ZA_OTHER"},{"name":"no code"}]}""",
        ).optJSONArray("data"))
        assertEquals(
            listOf(
                PaymentOperator("ZA_BANK", "A Bank", listOf(ExternalProvider("P1", "Provider one"))),
                PaymentOperator("ZA_OTHER", "ZA_OTHER"),
            ),
            ops,
        )
    }

    @Test
    fun paymentOptionsCarryOperatorsAndPayerFacingNames() {
        val options = parsePaymentOptions(JSONObject(
            """{"data":[{"paymentMethodCode":"FPX","paymentOperators":[{"code":"MBB","name":"Maybank"},{"code":"X"}]},
               {"paymentMethodCode":"BRAND_NEW","segmentCode":"S1"}]}""",
        ))
        assertEquals(PaymentOption("FPX", listOf(PaymentOperator("MBB", "Maybank"), PaymentOperator("X", "X")), null), options[0])
        assertEquals(PaymentOption("BRAND_NEW", emptyList(), "S1"), options[1])
    }
}
