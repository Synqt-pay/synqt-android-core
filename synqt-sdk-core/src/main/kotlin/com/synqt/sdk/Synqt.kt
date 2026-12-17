package com.synqt.sdk

import com.synqt.sdk.internal.parseErrors
import com.synqt.sdk.internal.parseOperators
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Entry point of the SYNQT payins SDK. Create one per environment, then one [Payin] per order:
 *
 * ```
 * val payin = Synqt(Synqt.Environment.SANDBOX)
 *     .payin(token, payinId, Money(BigDecimal("100.00"), "ZAR"), returnUrl, callbackUrl)
 * val offered = payin.availablePaymentOptions()
 * val result = payin.create(paymentMethod) // or the payment sheet in synqt-android-ui
 * ```
 *
 * The token is minted per order by YOUR backend (POST /auth-tokens-by-action, action PAYIN_CREATE, with `money`
 * set). The merchant private key and Secret key must never ship in the app. A payment is only paid when your
 * backend's own GET /payins/{id} says SUCCESS; nothing the app sees is proof.
 */
public class Synqt(private val environment: Environment) {
    /** The base URL calls go to. Apps use the environment's; tests of this SDK and its modules point it at a stub. */
    private var apiBaseUrl = environment.apiBaseUrl

    /** Points the client at [apiBaseUrl] instead of the environment's, for tests against a stub server. Not for apps. */
    @InternalSynqtApi
    public constructor(environment: Environment, apiBaseUrl: String) : this(environment) {
        this.apiBaseUrl = apiBaseUrl
    }

    /** Where each SYNQT environment lives. The base URLs are public for backend calls such as minting tokens. */
    public enum class Environment(public val apiBaseUrl: String, public val paymentAppBaseUrl: String) {
        SANDBOX("https://api.sandbox.synqt.io", "https://payment.sandbox.synqt.io/"),

        /** SYNQT internal development platform. Not for merchants. */
        STABLE("https://api.stable.aopay.io", "https://payment.stable.aopay.io/"),
        LIVE("https://api.synqt.io", "https://payment.synqt.io/"),
    }

    /**
     * One order's payin. [payinId] is your own ID for it (letters, digits, `_` and `-`, at most 250) and must match
     * the token. [returnUrl] must be https: the Payment Web App rejects other schemes.
     *
     * @throws IllegalArgumentException if [payinId] is not a valid ID or [returnUrl] is not an https URL.
     */
    public fun payin(token: String, payinId: String, money: Money, returnUrl: String, callbackUrl: String): Payin {
        require(payinId.length <= 250 && ID.matches(payinId)) { "payinId must match ^[A-Za-z0-9_-]+$, max 250" }
        require(returnUrl.startsWith("https://", ignoreCase = true)) { "returnUrl must be an https URL" }
        return Payin(this, environment, token, payinId, money, returnUrl, callbackUrl)
    }

    /**
     * Every bank and provider SYNQT knows, with the providers behind each. SYNQT may add codes at any time, so treat
     * unknown ones as normal. For what this merchant can use on a payin, use [Payin.availablePaymentOptions] instead.
     *
     * [token] must allow `GET /payment-operators`. PAYIN_CREATE tokens do not, so mint one on your backend with
     * `POST /auth-tokens` and that operation.
     */
    public suspend fun paymentOperators(token: String): List<PaymentOperator> =
        parseOperators(JSONObject(call("GET", "/payment-operators", token)).optJSONArray("data"))

    internal suspend fun call(method: String, path: String, token: String, body: JSONObject? = null): String =
        withContext(Dispatchers.IO) {
            val conn = URL(apiBaseUrl + path).openConnection() as HttpURLConnection
            try {
                conn.requestMethod = method
                conn.connectTimeout = 15_000
                conn.readTimeout = 30_000
                conn.setRequestProperty("Accept", "application/json")
                conn.setRequestProperty("X-API-Version", "2") // missing header gives 404, not 400
                conn.setRequestProperty("Authorization", "Bearer $token")
                if (body != null) {
                    conn.doOutput = true
                    conn.setRequestProperty("Content-Type", "application/json")
                    conn.outputStream.use { it.write(body.toString().toByteArray()) }
                }
                val code = conn.responseCode
                val stream = if (code < 400) conn.inputStream else conn.errorStream
                val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                // The body is parsed into codes here and then dropped: 406 attrValue echoes what the payer typed.
                if (code !in 200..299) throw SynqtException(code, parseErrors(text))
                text
            } finally {
                conn.disconnect()
            }
        }

    public companion object {
        private val ID = Regex("^[A-Za-z0-9_-]+$")
    }
}
