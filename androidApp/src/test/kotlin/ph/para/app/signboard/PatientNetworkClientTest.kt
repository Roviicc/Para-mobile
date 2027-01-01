package ph.para.app.signboard

import coil3.network.NetworkClient
import coil3.network.NetworkHeaders
import coil3.network.NetworkRequest
import coil3.network.NetworkResponse
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** Adds nothing by chance, or all it may. */
private class Dice(
    private val isHigh: Boolean,
) : Random() {
    override fun nextBits(bitCount: Int): Int = 0

    override fun nextLong(until: Long): Long = if (isHigh) until - 1 else 0L
}

@OptIn(ExperimentalCoroutinesApi::class)
class PatientNetworkClientTest {
    private val asked = mutableListOf<Long>()

    private fun TestScope.client(
        vararg answers: NetworkResponse,
        isHigh: Boolean = false,
        beforeAnswer: suspend () -> Unit = {},
    ): PatientNetworkClient {
        val left = ArrayDeque(answers.toList())
        val site =
            object : NetworkClient {
                override suspend fun <T> executeRequest(
                    request: NetworkRequest,
                    block: suspend (response: NetworkResponse) -> T,
                ): T {
                    asked += currentTime
                    beforeAnswer()
                    return block(left.removeFirst())
                }
            }
        return PatientNetworkClient(site, { refusals++ }, testTimeSource, Dice(isHigh))
    }

    private var refusals = 0

    private fun tooMany(retryAfter: String? = null): NetworkResponse {
        val headers = NetworkHeaders.Builder()
        retryAfter?.let { headers["Retry-After"] = it }
        return NetworkResponse(code = 429, headers = headers.build())
    }

    private val picture = NetworkResponse(code = 200)
    private val request = NetworkRequest("https://para.ph/data/signboards/a.svg")

    private suspend fun PatientNetworkClient.code(): Int = executeRequest(request) { it.code }

    @Test
    fun anAnswerThatIsNot429IsHandedOn() =
        runTest {
            assertEquals(404, client(NetworkResponse(code = 404)).code())
            assertEquals(listOf(0L), asked)
        }

    @Test
    fun a429IsAskedAgainAfterTheTimeTheSiteNames() =
        runTest {
            assertEquals(200, client(tooMany("5"), picture).code())
            assertEquals(listOf(0L, 5_000L), asked)
            assertEquals(1, refusals)
        }

    @Test
    fun a429ThatNamesNoTimeIsAskedAgainAfterAMinute() =
        runTest {
            assertEquals(200, client(tooMany(), picture).code())
            assertEquals(listOf(0L, 60_000L), asked)
        }

    @Test
    fun upTo15SecondsAreAddedByChance() =
        runTest {
            client(tooMany("5"), picture, isHigh = true).code()
            assertEquals(listOf(0L, 20_000L), asked)
        }

    @Test
    fun noOtherPictureIsAskedForUntilTheTimeIsUp() =
        runTest {
            val client = client(tooMany("30"), picture, picture)
            val first = launch { client.code() }
            delay(1_000)
            client.code()
            first.join()
            assertEquals(listOf(0L, 30_000L, 30_000L), asked)
        }

    @Test
    fun aShorterTimeNamedLaterDoesNotCutALongerOneShort() =
        runTest {
            val inFlight = CompletableDeferred<Unit>()
            val client =
                client(tooMany("120"), tooMany("5"), picture, picture) {
                    if (asked.size == 1) inFlight.await()
                }
            // Both are asked before either is answered.
            val first = launch { client.code() }
            runCurrent()
            val second = launch { client.code() }
            runCurrent()
            inFlight.complete(Unit)
            first.join()
            second.join()
            assertEquals(listOf(0L, 0L, 120_000L, 120_000L), asked)
        }

    @Test
    fun leavingTheCardStopsTheWaitButNotTheTimeTheSiteAskedFor() =
        runTest {
            val client = client(tooMany("30"), picture)
            val left = launch { client.code() }
            delay(1_000)
            left.cancelAndJoin()
            client.code()
            assertEquals(listOf(0L, 30_000L), asked)
        }
}
