package nl.mijnoverheidzakelijk.ldv.logboekdataverwerking

import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Runs `@Logboek` in a real Quarkus container without a REST request, where the
 * injected `HttpHeaders` has nothing to read. The verwerking runs on its own thread,
 * as a worker or scheduler does, so no request of the test itself is in scope.
 */
@QuarkusTest
class LogboekInterceptorBuitenRequestTest {

    private companion object {
        const val INBOUND_TRACE_ID = "0af7651916cd43dd8448eb211c80319c"
        const val INBOUND_SPAN_ID = "b7ad6b7169203331"
    }

    @Inject
    lateinit var verwerking: BuitenRequestVerwerking

    @Inject
    lateinit var driver: RefusingLogboekDriverRegistration

    @BeforeEach
    fun reset() {
        driver.refuseInserts = false
        driver.writtenRows.clear()
    }

    @Test
    fun `a verwerking outside a REST request writes its logregel as a root action`() {
        val result = onWorkerThread { verwerking.voerUit() }

        assertEquals("ok", result)
        val row = driver.writtenRows.single()
        assertEquals("taak", row[4])
        assertNull(row[7], "without an inbound traceparent the action has no parent")
        val attributes = row[8] as String
        assertTrue(attributes.contains("https://example.org/verwerkingsactiviteiten/taak"), attributes)
        assertTrue(attributes.contains("123456789"), attributes)
    }

    @Test
    fun `a verwerking outside a REST request still fails closed when its logregel is refused`() {
        driver.refuseInserts = true

        val failure = runCatching { onWorkerThread { verwerking.voerUit() } }.exceptionOrNull()

        assertTrue(failure?.cause is LogboekWriteException, "expected a LogboekWriteException, got $failure")
    }

    @Test
    fun `inside a REST request the action still adopts the inbound traceparent`() {
        given()
            .header("traceparent", "00-$INBOUND_TRACE_ID-$INBOUND_SPAN_ID-01")
            .post("/interceptor-ordering/mutatie")
            .then()
            .statusCode(200)

        val row = driver.writtenRows.single()
        assertEquals(INBOUND_TRACE_ID, row[1])
        assertEquals(INBOUND_SPAN_ID, row[7])
    }

    private fun <T> onWorkerThread(block: () -> T): T {
        val executor = Executors.newSingleThreadExecutor()
        try {
            return executor.submit(block).get(30, TimeUnit.SECONDS)
        } finally {
            executor.shutdownNow()
        }
    }
}
