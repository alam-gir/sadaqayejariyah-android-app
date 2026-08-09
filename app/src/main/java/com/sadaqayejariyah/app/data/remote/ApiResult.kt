package com.sadaqayejariyah.app.data.remote

/**
 * Known error codes from the backend's `{ "error": { "code", "message" } }` envelope (see
 * BACKEND_API_SPEC.md § Error format). Anything not in this list falls back to [UNKNOWN].
 */
enum class ApiErrorCode {
    USER_BLOCKED,
    INVALID_CREDENTIALS,
    NOT_PARTICIPANT,
    COMPETITION_NOT_LIVE,
    ALREADY_SUBMITTED_TODAY,
    PHONE_TAKEN,
    RATE_LIMITED,
    USER_NOT_FOUND,
    INVALID_RESET_CODE,
    VALIDATION_ERROR,
    UNAUTHORIZED,
    FORBIDDEN,
    NOT_FOUND,
    UNKNOWN;

    companion object {
        fun fromWire(code: String?): ApiErrorCode =
            entries.firstOrNull { it.name == code }
                ?: if (code == "NOT_FOUND") NOT_FOUND else UNKNOWN
    }
}

/**
 * Wraps every network call result so callers can distinguish success from the different
 * failure shapes instead of catching generic exceptions and showing "something went wrong".
 */
sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()

    /** The server responded with a well-formed `{error:{code,message}}` envelope. */
    data class KnownError(
        val code: ApiErrorCode,
        val rawCode: String?,
        val message: String,
        val httpStatus: Int,
    ) : ApiResult<Nothing>()

    /** No connectivity, timeout, DNS failure, etc. — the request never got a response. */
    data class NetworkError(val cause: Throwable) : ApiResult<Nothing>()

    /** Response came back but wasn't the expected shape (unexpected HTTP code / bad body). */
    data class UnknownError(val cause: Throwable?, val httpStatus: Int? = null) : ApiResult<Nothing>()
}

inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(data))
    is ApiResult.KnownError -> this
    is ApiResult.NetworkError -> this
    is ApiResult.UnknownError -> this
}

fun <T> ApiResult<T>.dataOrNull(): T? = (this as? ApiResult.Success)?.data

/** Short, user-facing message for a failed [ApiResult] — used by action buttons (submit/save/ban/etc). */
fun ApiResult<*>.actionErrorMessage(): String? = when (this) {
    is ApiResult.Success -> null
    is ApiResult.NetworkError -> "You're offline — this action needs a connection."
    is ApiResult.KnownError -> message
    is ApiResult.UnknownError -> "Something went wrong. Please try again."
}
