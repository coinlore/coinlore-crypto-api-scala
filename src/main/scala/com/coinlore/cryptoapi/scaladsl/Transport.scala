package com.coinlore.cryptoapi.scaladsl

import java.io.IOException
import java.net.URI
import java.net.http.{HttpClient, HttpRequest, HttpResponse, HttpTimeoutException}
import java.nio.charset.StandardCharsets
import java.security.cert.CertificateException
import javax.net.ssl.{SSLHandshakeException, SSLPeerUnverifiedException}

import scala.concurrent.duration.FiniteDuration
import scala.jdk.CollectionConverters._

/** One HTTP GET request, as given to a [[Transport]]. */
final case class Request(url: String, headers: Seq[(String, String)], timeout: FiniteDuration)

/** An HTTP response, as returned by a [[Transport]]. Header names are lowercase. */
final case class Response(status: Int, headers: Map[String, String], body: String)

/** Sends HTTP requests. Replace the default, [[JdkTransport]], to use another HTTP client or in tests. Throw
  * [[TransportException]] when no response arrives.
  */
trait Transport {
  def send(request: Request): Response
}

/** The default transport, built on the JDK's `java.net.http.HttpClient`. */
final class JdkTransport(connectTimeout: FiniteDuration) extends Transport {
  private val client = HttpClient
    .newBuilder()
    .connectTimeout(java.time.Duration.ofMillis(connectTimeout.toMillis))
    .followRedirects(HttpClient.Redirect.NORMAL)
    .build()

  def send(request: Request): Response = {
    val builder = HttpRequest
      .newBuilder(URI.create(request.url))
      .timeout(java.time.Duration.ofMillis(request.timeout.toMillis))
      .GET()
    request.headers.foreach { case (k, v) => builder.header(k, v) }
    val response =
      try client.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
      catch {
        case e: HttpTimeoutException => throw new TransportException(e.toString, e, isTimeout = true, false)
        case e: IOException =>
          throw new TransportException(e.toString, e, isTimeout = false, isCertificateError = certificateError(e))
        case e: InterruptedException =>
          Thread.currentThread().interrupt()
          throw new ConnectionException(s"Interrupted while calling ${request.url}", e, false)
      }
    val headers = response.headers().map().asScala.collect {
      case (name, values) if !values.isEmpty => name.toLowerCase -> values.get(0)
    }.toMap
    Response(response.statusCode(), headers, response.body())
  }

  private def certificateError(e: Throwable): Boolean =
    Iterator.iterate(e)(_.getCause).takeWhile(_ != null).exists {
      case _: SSLHandshakeException | _: SSLPeerUnverifiedException | _: CertificateException => true
      case _                                                                                 => false
    }
}
