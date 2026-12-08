package com.coinlore.cryptoapi.scaladsl

import java.net.{URI, URLDecoder}
import java.nio.charset.StandardCharsets

import scala.collection.mutable.ArrayBuffer
import scala.concurrent.duration._

/** A transport that answers from a list (the last reply repeats) and records requests and waits. */
final class Fake(replies: Either[TransportException, Response]*) extends Transport {
  val requests: ArrayBuffer[Request] = ArrayBuffer.empty
  val sleeps: ArrayBuffer[FiniteDuration] = ArrayBuffer.empty

  def send(request: Request): Response = synchronized {
    requests += request
    replies(math.min(requests.size, replies.size) - 1) match {
      case Left(e)         => throw e
      case Right(response) => response
    }
  }

  def client(options: CoinLoreOptions = CoinLoreOptions(baseUrl = "http://api.test")): CoinLore =
    CoinLore(options.copy(transport = Some(this), sleep = d => sleeps += d))

  def path(i: Int = 0): String = URI.create(requests(i).url).getPath

  def query(i: Int = 0): Map[String, String] =
    Option(URI.create(requests(i).url).getRawQuery).toSeq
      .flatMap(_.split("&"))
      .map { part =>
        val eq = part.indexOf('=')
        part.take(eq) -> URLDecoder.decode(part.drop(eq + 1), StandardCharsets.UTF_8)
      }
      .toMap

  def header(name: String, i: Int = 0): Option[String] = requests(i).headers.collectFirst { case (`name`, v) => v }
}

object Fake {
  def json(body: String, status: Int = 200, headers: Map[String, String] = Map.empty): Either[TransportException, Response] =
    Right(Response(status, headers, body))

  def error(status: Int, code: String): Either[TransportException, Response] =
    json(s"""{"error":{"code":"$code","message":"Nope."}}""", status)

  def failure(timeout: Boolean, certificate: Boolean = false): Either[TransportException, Response] =
    Left(new TransportException("boom", null, timeout, certificate))
}
