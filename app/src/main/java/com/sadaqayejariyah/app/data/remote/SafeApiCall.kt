package com.sadaqayejariyah.app.data.remote

import com.sadaqayejariyah.app.data.remote.dto.ErrorEnvelopeDto
import kotlinx.serialization.json.Json
import okhttp3.ResponseBody
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

private val errorJson = Json { ignoreUnknownKeys = true }

/**
 * Runs a Retrofit call and maps its outcome to [ApiResult], parsing the spec's
 * `{error:{code,message}}` envelope out of non-2xx bodies.
 */
suspend fun <T> safeApiCall(block: suspend () -> Response<T>): ApiResult<T> {
    return try {
        val response = block()
        if (response.isSuccessful) {
            val body = response.body()
            @Suppress("UNCHECKED_CAST")
            ApiResult.Success(body ?: Unit as T)
        } else {
            parseErrorResponse(response.errorBody(), response.code())
        }
    } catch (e: UnknownHostException) {
        ApiResult.NetworkError(e)
    } catch (e: SocketTimeoutException) {
        ApiResult.NetworkError(e)
    } catch (e: IOException) {
        ApiResult.NetworkError(e)
    } catch (e: Exception) {
        ApiResult.UnknownError(e)
    }
}

private fun <T> parseErrorResponse(errorBody: ResponseBody?, httpStatus: Int): ApiResult<T> {
    val raw = errorBody?.string()
    if (raw.isNullOrBlank()) return ApiResult.UnknownError(null, httpStatus)
    return try {
        val envelope = errorJson.decodeFromString(ErrorEnvelopeDto.serializer(), raw)
        ApiResult.KnownError(
            code = ApiErrorCode.fromWire(envelope.error.code),
            rawCode = envelope.error.code,
            message = envelope.error.message.ifBlank { "Request failed" },
            httpStatus = httpStatus,
        )
    } catch (e: Exception) {
        ApiResult.UnknownError(e, httpStatus)
    }
}
