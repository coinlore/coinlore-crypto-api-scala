package com.coinlore.cryptoapi.scaladsl

/** Base of every exception thrown by this library. */
class CoinLoreException(message: String, cause: Throwable = null) extends RuntimeException(message, cause)

/** The API could not be reached, or did not answer within the timeout. */
class ConnectionException(message: String, cause: Throwable, val isTimeout: Boolean)
    extends CoinLoreException(message, cause)

/** The API answered with an HTTP error. The message is "status code: message". */
class ApiException(
    val statusCode: Int,
    val errorCode: Option[String],
    val apiMessage: String,
    val body: String
) extends CoinLoreException(errorCode.fold(s"$statusCode: $apiMessage")(c => s"$statusCode $c: $apiMessage"))

/** HTTP 400: a missing or invalid parameter. */
class InvalidParameterException(statusCode: Int, errorCode: Option[String], apiMessage: String, body: String)
    extends ApiException(statusCode, errorCode, apiMessage, body)

/** HTTP 404: an unknown coin, exchange or sector, or no data, such as technicals_not_available. */
class NotFoundException(statusCode: Int, errorCode: Option[String], apiMessage: String, body: String)
    extends ApiException(statusCode, errorCode, apiMessage, body)

/** HTTP 429: too many requests. */
class RateLimitException(statusCode: Int, errorCode: Option[String], apiMessage: String, body: String)
    extends ApiException(statusCode, errorCode, apiMessage, body)

/** HTTP 5xx. */
class ServerException(statusCode: Int, errorCode: Option[String], apiMessage: String, body: String)
    extends ApiException(statusCode, errorCode, apiMessage, body)

/** HTTP 503: data temporarily unavailable. */
class DataUnavailableException(statusCode: Int, errorCode: Option[String], apiMessage: String, body: String)
    extends ServerException(statusCode, errorCode, apiMessage, body)

/** Thrown by a [[Transport]] when no response arrives. The client retries it, unless it is a certificate error, and
  * then throws [[ConnectionException]].
  */
class TransportException(message: String, cause: Throwable, val isTimeout: Boolean, val isCertificateError: Boolean)
    extends RuntimeException(message, cause)
