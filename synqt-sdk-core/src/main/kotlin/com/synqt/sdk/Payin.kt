package com.synqt.sdk

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.synqt.sdk.internal.parseCreatePayin
import com.synqt.sdk.internal.parsePayinStatus
import com.synqt.sdk.internal.parsePaymentOptions
import com.synqt.sdk.internal.requireSameMethod
import java.io.IOException
import java.net.URLEncoder
import org.json.JSONObject

/**
 * One order's payin, from [Synqt.payin]. Holds the token, ID, amount and URLs so each call needs only what is new.
 * Calls throw [SynqtException] when SYNQT refuses them, and [IOException] when it cannot be reached.
 */
public class Payin internal constructor(
    private val synqt: Synqt,
    private val environment: Synqt.Environment,
    private val token: String,
    public val id: String,
    public val money: Money,
    @InternalSynqtApi public val returnUrl: String,
    private val callbackUrl: String,
) {
    /**
     * Creates the payin with a payment method you built yourself. [customerIp] is checked against the merchant's
     * IP allow and deny lists, so pass the payer's real IP if you have it. A retry after a network failure is safe:
     * if SYNQT already accepted this payin ID, the existing payin is fetched instead. If that payin was made with a
     * different method, this throws [SynqtException] (409, PAYIN_ALREADY_STARTED): start a new payin to pay another way.
     */
    public suspend fun create(paymentMethod: PaymentMethod, customerIp: String? = null): CreatePayinResult =
        create(paymentMethod.toJson(), customerIp)

    /** [create] with a `paymentMethod` object an add-on built, for methods this SDK has no type for. */
    @InternalSynqtApi
    public suspend fun create(paymentMethod: JSONObject, customerIp: String? = null): CreatePayinResult {
        val body = JSONObject()
            .put("paymentRequested", JSONObject().put("money", money.toJson()))
            .put("paymentMethod", paymentMethod)
            .put("returnUrl", returnUrl)
            .put("callbackUrl", callbackUrl)
            .putOpt("customerIp", customerIp)
        val json = try {
            synqt.call("POST", "/payins/$id", token, body)
        } catch (error: SynqtException) {
            if (error.httpCode != 409) throw error
            synqt.call("GET", "/payins/$id", token).also { existing -> requireSameMethod(existing, paymentMethod.getString("paymentMethodCode")) }
        }
        return parseCreatePayin(json)
    }

    /** GET [path] with this payin's token, for add-ons that need more from SYNQT, such as the card encryption key. */
    @InternalSynqtApi
    public suspend fun get(path: String): JSONObject = JSONObject(synqt.call("GET", path, token))

    /** Methods, banks and providers SYNQT offers this merchant for [money]. Send the same [segmentCode] when paying. */
    public suspend fun availablePaymentOptions(segmentCode: String? = null): List<PaymentOption> {
        val body = JSONObject().put("money", money.toJson()).putOpt("segmentCode", segmentCode)
        return parsePaymentOptions(JSONObject(synqt.call("POST", "/payins/!availablePaymentOptions", token, body)))
    }

    /** For display only. Fulfil orders from your backend's own status check, never from this. */
    public suspend fun status(): PayinStatus = parsePayinStatus(JSONObject(synqt.call("GET", "/payins/$id", token)))

    /** The payer's bank or UTR reference, for methods that need it. The token must allow `POST /payins/{id}/!setExternalReference`. */
    public suspend fun setExternalReference(reference: String) {
        require(reference.length in 1..512) { "reference must be 1..512 characters" }
        synqt.call("POST", "/payins/$id/!setExternalReference", token, JSONObject().put("reference", reference))
    }

    /** Link to SYNQT's hosted Payment Web App for this payin. [extra] takes optional params such as `emailAddress`. */
    public fun paymentAppUrl(merchantCode: String, extra: Map<String, String> = emptyMap()): String {
        val params = linkedMapOf(
            "merchantCode" to merchantCode, "idPayin" to id, "token" to token,
            "amount" to money.amount.toPlainString(), "currencyCode" to money.currencyCode,
            "callbackUrl" to callbackUrl, "returnUrl" to returnUrl,
        ) + extra
        return environment.paymentAppBaseUrl + "?" + params.entries.joinToString("&") { (key, value) -> "${enc(key)}=${enc(value)}" }
    }

    /** Opens [paymentAppUrl] in the browser. Use a verified Android App Link as the returnUrl to come back to your app. To know when the payer is done in the app itself, use the Payment Web App in synqt-android-ui. */
    public fun openPaymentApp(context: Context, merchantCode: String, extra: Map<String, String> = emptyMap()) {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(paymentAppUrl(merchantCode, extra))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun enc(text: String) = URLEncoder.encode(text, "UTF-8")

}
