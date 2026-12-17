package com.synqt.sdk

import com.sun.net.httpserver.HttpServer
import java.math.BigDecimal
import java.net.InetSocketAddress
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

/** The client against a stub SYNQT on localhost: the requests it sends and how it reads the answers. */
class ClientStubTest {
    private lateinit var server: HttpServer
    private lateinit var payin: Payin
    private val requests = mutableListOf<String>()
    private var lastBody = ""

    @Before
    fun startStub() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            lastBody = exchange.requestBody.bufferedReader().readText()
            val auth = exchange.requestHeaders.getFirst("Authorization")
            val version = exchange.requestHeaders.getFirst("X-API-Version")
            requests += "${exchange.requestMethod} ${exchange.requestURI.path} $auth $version"
            val (code, reply) = reply(exchange.requestMethod, exchange.requestURI.path)
            val bytes = reply.toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(code, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        val base = "http://127.0.0.1:${server.address.port}"
        payin = Synqt(Synqt.Environment.SANDBOX, base).payin("tok", "order-1", Money(BigDecimal("12.30"), "ZAR"), "https://x.io/return", "https://x.io/cb")
    }

    @After
    fun stopStub() = server.stop(0)

    private fun reply(method: String, path: String): Pair<Int, String> = when {
        method == "POST" && path == "/payins/!availablePaymentOptions" ->
            200 to """{"data":[{"paymentMethodCode":"CAPITEC_PAY","paymentOperators":[{"code":"OP1","name":"Bank One"}]}]}"""
        method == "POST" && path == "/payins/order-1" -> 200 to """{"paymentMethodResponse":{"paymentMethodCode":"PAYSHAP","reference":"R9"}}"""
        method == "POST" && path == "/payins/order-refused" ->
            406 to """[{"code":"INVALID_ACCOUNT_NUMBER","description":"Bad account","attrCode":"account.accountNumber","attrValue":"1234567890"}]"""
        method == "GET" && path == "/payins/order-1" ->
            200 to """{"process":{"status":"SUCCESS","isTest":true},"paymentRequested":{"money":{"amount":"12.30","currencyCode":"ZAR"}}}"""
        else -> 404 to """[{"code":"NOT_FOUND"}]"""
    }

    @Test
    fun availablePaymentOptionsAreReadFromSynqt() {
        val options = runBlocking { payin.availablePaymentOptions() }
        assertEquals(listOf("CAPITEC_PAY"), options.map { it.code })
        assertEquals(listOf(PaymentOperator("OP1", "Bank One")), options.single().operators)
        assertTrue(requests.contains("POST /payins/!availablePaymentOptions Bearer tok 2"))
    }

    @Test
    fun createSendsTheAmountAndReturnsTheNextStep() {
        val result = runBlocking { payin.create(PaymentMethod.CapitecPay(emailAddress = "test@example.com", phoneNumber = "0000000000", paymentOperatorCode = "OP1")) }
        assertEquals("R9", (result as CreatePayinResult.Instructions).nextStep.reference)
        assertTrue(lastBody, lastBody.contains("\"amount\":12.3,") && lastBody.contains("\"currencyCode\":\"ZAR\""))
        assertTrue(lastBody, lastBody.contains("\"paymentMethodCode\":\"CAPITEC_PAY\""))
    }

    @Test
    fun statusIsReadFromTheStub() {
        val status = runBlocking { payin.status() }
        assertEquals(PayinStatus.Status.SUCCESS, status.status)
        assertTrue(status.isTest)
        assertEquals(Money(BigDecimal("12.30"), "ZAR"), status.requested)
    }

    @Test
    fun aRefusalThrowsItsErrorsWithoutTheEchoedValue() {
        val refused = Synqt(Synqt.Environment.SANDBOX, "http://127.0.0.1:${server.address.port}")
            .payin("tok", "order-refused", Money(BigDecimal("12.30"), "ZAR"), "https://x.io/return", "https://x.io/cb")
        val error = assertThrows(SynqtException::class.java) {
            runBlocking { refused.create(PaymentMethod.CapitecPay(emailAddress = "test@example.com")) }
        }
        assertEquals(406, error.httpCode)
        assertEquals(listOf(SynqtError("INVALID_ACCOUNT_NUMBER", "account.accountNumber", "Bad account")), error.errors)
        assertTrue(!error.message!!.contains("1234567890"))
    }
}
