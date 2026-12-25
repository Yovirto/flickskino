package io.github.yovirto.kinokino.data.network

import kotlinx.coroutines.delay
import java.io.IOException

class HttpStatusException(
    val statusCode: Int,
    message: String = "HTTP $statusCode",
) : IOException(message)

object RetryExecutor {
    private val DEFAULT_BACKOFF_MS = longArrayOf(1000L, 2000L, 4000L)

    suspend fun <T> execute(
        maxRetries: Int = 3,
        backoffMs: LongArray = DEFAULT_BACKOFF_MS,
        delayFn: suspend (Long) -> Unit = { delay(it) },
        block: suspend () -> T,
    ): T {
        var attempt = 0
        while (true) {
            try {
                return block()
            } catch (e: HttpStatusException) {
                val shouldRetry = e.statusCode == 429 || e.statusCode in 500..599
                if (!shouldRetry || attempt >= maxRetries) {
                    throw e
                }
            } catch (e: IOException) {
                if (attempt >= maxRetries) {
                    throw e
                }
            }

            val waitMs = backoffMs.getOrElse(attempt) { backoffMs.lastOrNull() ?: 4000L }
            delayFn(waitMs)
            attempt++
        }
    }
}
