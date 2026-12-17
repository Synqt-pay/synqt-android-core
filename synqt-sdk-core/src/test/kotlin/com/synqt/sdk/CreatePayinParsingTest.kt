package com.synqt.sdk

import com.synqt.sdk.internal.parseCreatePayin
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class CreatePayinParsingTest {
    @Test
    fun threeDSecureRedirectBecomesARedirect() {
        val json = JSONObject().put("paymentMethodResponse", JSONObject().put("paymentMethodCode", "CARD")
            .put("userInteraction", JSONObject().put("type", "REDIRECT").put("url", "https://acs.example/3ds"))).toString()
        assertEquals(CreatePayinResult.Redirect("GET", "https://acs.example/3ds", emptyMap()), parseCreatePayin(json))
    }
}
