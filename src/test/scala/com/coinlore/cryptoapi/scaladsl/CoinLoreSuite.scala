package com.coinlore.cryptoapi.scaladsl

import java.io.IOException
import java.net.{InetSocketAddress, ServerSocket}
import java.nio.file.{Files, Paths}

import scala.concurrent.duration._

import com.sun.net.httpserver.HttpServer

import Fake._

class CoinLoreSuite extends munit.FunSuite {

  test("ticker URL, decimals and meta") {
    val fake = new Fake(
      json("""{"data":[{"id":"90","symbol":"BTC","rank":1,"price_usd":"48277.551052632","max_supply":null,
        "percent_change_1h":"-0.12","prices":{"EUR":"44000.1","GBP":null}}],"meta":{"synced_at":"2026-12-08T10:00:00Z"}}""")
    )
    val r = fake.client().ticker(Seq(90, 80), currencies = Seq("EUR", "GBP"))
    assertEquals(fake.requests.head.url, "http://api.test/api/v2/ticker/?id=90,80&currencies=EUR,GBP")
    val q = r.data.head
    assertEquals(q.symbol, Some("BTC"))
    assertEquals(q.rank, Some(1))
    assertEquals(q.priceUsd, Some(BigDecimal("48277.551052632")))
    assertEquals(q.percentChange1h, Some(BigDecimal("-0.12")))
    assertEquals(q.maxSupply, None)
    assertEquals(q.prices.map(_.toMap), Some(Map("EUR" -> BigDecimal("44000.1"))))
    assertEquals(r.meta.syncedAt, Some("2026-12-08T10:00:00Z"))
  }

  test("routes and parameters") {
    val lists = Set("search", "assets", "tickers", "coin/ohlcv", "coin/history", "coin/markets", "currencies", "sectors",
      "sector", "exchanges", "screener")
    val cases: Seq[(CoinLore => Any, String, Map[String, String])] = Seq(
      (_.price(Seq("btc", "eth"), Seq("usd", "eur"), Seq("market_cap")), "price",
        Map("ids" -> "btc,eth", "vs" -> "usd,eur", "include" -> "market_cap")),
      (_.search("bitcoin", includeMarket = true), "search", Map("q" -> "bitcoin", "include" -> "market")),
      (_.search("a b&c"), "search", Map("q" -> "a b&c")),
      (_.assets(), "assets", Map()),
      (_.tickers(100, 50, Some("EUR")), "tickers", Map("start" -> "100", "limit" -> "50", "currency" -> "EUR")),
      (_.tickers(), "tickers", Map("start" -> "0", "limit" -> "100")),
      (_.coinInfo(90), "coin/info", Map("id" -> "90")),
      (_.ohlcv(90, Some(30)), "coin/ohlcv", Map("coin" -> "90", "limit" -> "30")),
      (_.ohlcv("90"), "coin/ohlcv", Map("coin" -> "90")),
      (_.history(90, Some("30m"), Some(10)), "coin/history", Map("id" -> "90", "interval" -> "30m", "limit" -> "10")),
      (_.sparklines(Seq("bitcoin", 80), Some("30d")), "sparklines", Map("ids" -> "bitcoin,80", "period" -> "30d")),
      (_.markets(90), "coin/markets", Map("id" -> "90")),
      (_.technicals(90), "coin/technicals", Map("id" -> "90")),
      (_.forecast(90), "coin/forecast", Map("id" -> "90")),
      (_.liquidity(90), "coin/liquidity", Map("id" -> "90")),
      (_.performance(90), "performance", Map("id" -> "90")),
      (_.socialStats(90), "coin/social_stats", Map("id" -> "90")),
      (_.compare(Seq(90, "ethereum"), Some(30)), "compare", Map("ids" -> "90,ethereum", "days" -> "30")),
      (_.currencies(), "currencies", Map()),
      (_.convert("bitcoin", "EUR", Some(BigDecimal("0.50"))), "convert", Map("from" -> "bitcoin", "to" -> "EUR", "amount" -> "0.5")),
      (_.convert(90, "USD"), "convert", Map("from" -> "90", "to" -> "USD")),
      (_.sectors(), "sectors", Map()),
      (_.sector("defi", 100, 50), "sector", Map("id" -> "defi", "start" -> "100", "limit" -> "50")),
      (_.exchanges(), "exchanges", Map()),
      (_.exchange(5), "exchange", Map("id" -> "5")),
      (_.globalMarket(), "global", Map()),
      (_.fearAndGreed(), "fear-and-greed", Map()),
      (_.movers(Some("7d")), "movers", Map("sort" -> "7d")),
      (_.screener(ScreenerOptions(maxRsi = Some(30), rating = Some("bullish"))), "screener",
        Map("max_rsi" -> "30", "rating" -> "bullish", "start" -> "0", "limit" -> "20"))
    )
    cases.foreach { case (call, route, query) =>
      val fake = new Fake(json(if (lists(route)) """{"data":[]}""" else """{"data":{}}"""))
      call(fake.client())
      assertEquals(fake.path(), s"/api/v2/$route/", route)
      assertEquals(fake.query(), query, route)
    }
  }

  test("price, sparklines, forecast and missing meta") {
    val fake = new Fake(
      json("""{"data":{"btc":{"id":"90","prices":{"USD":"50000.5"},"market_cap":{"USD":990000000000}}},
        "meta":{"not_found":["nope"]}}"""),
      json("""{"period":"24h","interval_seconds":1800,"start_at":1796641200,"currency":"usd",
        "data":{"bitcoin":{"id":"90","prices":[1.5,null,2]}}}"""),
      json("""{"data":{"coin_id":"90","short_term":{"tomorrow":"50000.5","7d":"51000",
        "7d_range":{"low":"49000","high":"53000"}},"long_term":{"2030":"150000"}},"meta":{"model_version":"v3"}}"""),
      json("""{"data":{"coins_count":5}}""")
    )
    val client = fake.client()
    val p = client.price(Seq("btc", "nope"))
    assertEquals(p.data("btc").prices("USD"), BigDecimal("50000.5"))
    assertEquals(p.data("btc").marketCap.map(_("USD")), Some(BigDecimal("990000000000")))
    assertEquals(p.data("btc").volume24h, None)
    assertEquals(p.meta.notFound, Vector("nope"))

    val s = client.sparklines(Seq("bitcoin"), Some("24h"))
    assertEquals(s.series("bitcoin").prices, Vector(Some(1.5), None, Some(2.0)))
    assertEquals(s.intervalSeconds, 1800)
    assertEquals(s.startAt, 1796641200L)

    val f = client.forecast(90)
    assertEquals(f.data.shortTerm.flatMap(_.tomorrow), Some(BigDecimal("50000.5")))
    assertEquals(f.data.shortTerm.flatMap(_.days7), Some(BigDecimal("51000")))
    assertEquals(f.data.shortTerm.flatMap(_.range7d).flatMap(_.high), Some(BigDecimal("53000")))
    assertEquals(f.data.longTerm("2030"), BigDecimal("150000"))
    assertEquals(f.meta.modelVersion, Some("v3"))

    val g = client.globalMarket()
    assertEquals(g.data.coinsCount, 5)
    assertEquals(g.meta, Json.Obj(scala.collection.immutable.VectorMap.empty))
  }

  test("technicals and performance in either shape") {
    val fake = new Fake(
      json("""{"id":"90","rating":"sell","signals":{"bullish":2,"neutral":null,"bearish":5},
        "indicators":{"rsi_14":41.5,"macd":null}}"""),
      json("""{"data":{"id":"90","returns":{"7d":1.25,"1y":null}},"meta":{"x":1}}""")
    )
    val client = fake.client()
    val t = client.technicals(90).data
    assertEquals(t.rating, Some("sell"))
    assertEquals(t.signals, Signals(2, 0, 5))
    assertEquals(t.indicators.toMap, Map("rsi_14" -> Some(41.5), "macd" -> None))
    val perf = client.performance(90)
    assertEquals(perf.data.returns("7d"), Some(1.25))
    assertEquals(perf.meta("x").asInt, Some(1))
  }

  test("decimals beyond double precision, screener rows and asset type") {
    val fake = new Fake(
      json("""{"data":[{"id":"1","symbol":"X","price_usd":"0.000000000012345678901234567",
        "total_supply":123456789012345678901234567890.5,"market_cap_usd":"n/a","rsi_14":25.5,"sector_ids":["a"]}]}"""),
      json("""{"data":[{"id":"1","type":"token"}]}""")
    )
    val row = fake.client().screener().data.head
    assertEquals(row.quote.priceUsd.map(_.bigDecimal.toPlainString), Some("0.000000000012345678901234567"))
    assertEquals(row.quote.totalSupply.map(_.bigDecimal.toPlainString), Some("123456789012345678901234567890.5"))
    assertEquals(row.quote.marketCapUsd, None)
    assertEquals(row.rsi14, Some(25.5))
    assertEquals(row.sectorIds, Vector("a"))
    assertEquals(row.quote.symbol, Some("X"))
    assertEquals(fake.client().search("x").data.head.assetType, Some("token"))
  }

  test("numbers without exponents") {
    val fake = new Fake(json("""{"data":[]}"""))
    fake.client().screener(ScreenerOptions(minVolume = Some(1e21), minRsi = Some(0.0000001), maxRsi = Some(30.5),
      minMarketCap = Some(-0.0)))
    val q = fake.query()
    assertEquals(q("min_volume"), "1000000000000000000000")
    assertEquals(q("min_rsi"), "0.0000001")
    assertEquals(q("max_rsi"), "30.5")
    assertEquals(q("min_market_cap"), "0")
    assertEquals(CoinLore.queryValue(Double.NaN), None)
    assertEquals(CoinLore.queryValue(0.1f), Some("0.1"))
    assertEquals(CoinLore.queryValue(Seq("", None)), None)
    assertEquals(CoinLore.queryValue(true), Some("true"))
  }

  test("headers and URLs") {
    val fake = new Fake(json("""{"data":{}}"""))
    fake.client(CoinLoreOptions(baseUrl = "http://mirror.test/", userAgent = Some("my-bot/2"), apiKey = Some("k"))).globalMarket()
    assertEquals(fake.requests.head.url, "http://mirror.test/api/v2/global/")
    assertEquals(fake.header("User-Agent"), Some(s"coinlore-crypto-api-scala/${CoinLore.Version} my-bot/2"))
    assertEquals(fake.header("X-API-Key"), Some("k"))
    assertEquals(fake.requests.head.timeout, 10.seconds)

    val plain = new Fake(json("""{"data":{}}"""))
    plain.client().globalMarket()
    assertEquals(plain.header("User-Agent"), Some(s"coinlore-crypto-api-scala/${CoinLore.Version}"))
    assertEquals(plain.header("X-API-Key"), None)

    assertEquals(CoinLore().options.baseUrl, "https://api.coinlore.net")
    assertEquals(
      CoinLore().url("/search/", "q" -> "a b&c/é", "x" -> None, "y" -> ""),
      "https://api.coinlore.net/api/v2/search/?q=a%20b%26c%2F%C3%A9"
    )
  }

  test("CSV and raw calls") {
    val fake = new Fake(Right(Response(200, Map.empty, "time,open\r\n")), json("""{"data":{"id":"90","p":1.50}}"""))
    val client = fake.client()
    assertEquals(client.getCsv("coin/ohlcv", "coin" -> 90, "limit" -> 2), "time,open\r\n")
    assertEquals(fake.query(), Map("coin" -> "90", "limit" -> "2", "format" -> "csv"))
    val info = client.get("coin/info", "id" -> 90)
    assertEquals(info("data")("id").asString, Some("90"))
    assertEquals(info("data")("p"), Json.Num("1.50"))
    assertEquals(info.toString, """{"data":{"id":"90","p":1.50}}""")
  }

  test("JSON parser") {
    val e9 = "\\" + "u00e9" // a JSON unicode escape, built so Scala leaves it alone
    val j = Json.parse(s""" {"a":[1,-2.5e3,true,false,null,"x\\"\\\\\\/\\b\\f\\n\\r\\t$e9"],"b":{}} """)
    assertEquals(j("a")(1).asBigDecimal, Some(BigDecimal("-2500")))
    assertEquals(j("a")(5).asString, Some("x\"\\/\b\f\n\r\té"))
    assertEquals(j("a")(9), Json.Null)
    assertEquals(j("b").asObject.size, 0)
    Seq("", "{", "[1,]", "{\"a\" 1}", "01x", "1.", "\"\\x\"", "[1] 2", "tru").foreach { bad =>
      intercept[IllegalArgumentException](Json.parse(bad))
    }
  }

  test("error classes") {
    Seq(
      (400, "invalid_parameter", classOf[InvalidParameterException]),
      (404, "coin_not_found", classOf[NotFoundException]),
      (404, "forecast_not_available", classOf[NotFoundException]),
      (405, "method_not_allowed", classOf[ApiException]),
      (500, "internal_error", classOf[ServerException])
    ).foreach { case (status, code, cls) =>
      val e = intercept[ApiException](new Fake(error(status, code)).client().coinInfo(1))
      assertEquals[Any, Any](e.getClass, cls)
      assertEquals(e.statusCode, status)
      assertEquals(e.errorCode, Some(code))
      assertEquals(e.getMessage, s"$status $code: Nope.")
    }
  }

  test("non-JSON errors, invalid and unexpected JSON") {
    val fake = new Fake(json("<html>Bad Gateway</html>", 502))
    val e = intercept[ServerException](fake.client(CoinLoreOptions(baseUrl = "http://api.test", maxRetries = 0)).globalMarket())
    assertEquals(e.errorCode, None)
    assertEquals(e.getMessage, "502: HTTP 502")
    assertEquals(e.body, "<html>Bad Gateway</html>")

    val bad = intercept[CoinLoreException](new Fake(json("not json")).client().globalMarket())
    assertEquals(bad.getMessage, "The API returned invalid JSON for global")
    val wrong = intercept[CoinLoreException](new Fake(json("""{"data":{"a":1}}""")).client().assets())
    assertEquals(wrong.getMessage, "The API returned unexpected JSON for assets")
  }

  test("retries, then succeeds") {
    val fake = new Fake(error(503, "data_unavailable"), json("", 502), failure(timeout = false),
      json("""{"data":{"coins_count":5}}"""))
    assertEquals(fake.client(CoinLoreOptions(baseUrl = "http://api.test", maxRetries = 3)).globalMarket().data.coinsCount, 5)
    assertEquals(fake.requests.size, 4)
    assertEquals(fake.sleeps.size, 3)
  }

  test("gives up after max retries, and does not retry other errors") {
    val unavailable = new Fake(error(503, "data_unavailable"))
    intercept[DataUnavailableException](unavailable.client().globalMarket())
    assertEquals(unavailable.requests.size, 3)

    val limited = new Fake(error(429, "rate_limited"))
    intercept[RateLimitException](limited.client(CoinLoreOptions(baseUrl = "http://api.test", maxRetries = 0)).globalMarket())
    assertEquals(limited.requests.size, 1)

    val missing = new Fake(error(404, "coin_not_found"))
    intercept[NotFoundException](missing.client().ticker(Seq(999999)))
    assertEquals(missing.requests.size, 1)
  }

  test("Retry-After and backoff") {
    val fake = new Fake(json("{}", 429, Map("retry-after" -> "3")), json("""{"data":{}}"""))
    fake.client().globalMarket()
    assertEquals(fake.sleeps.toList, List(3.seconds))
    assertEquals(CoinLore.retryDelay(0, Some(" 120 "), 500.millis, 0.5), 30.seconds)
    assertEquals(CoinLore.retryDelay(0, Some("0.25"), 500.millis, 0.5), 250.millis)
    (0 until 8).foreach { attempt =>
      val base = math.min(8000L, 500L << attempt)
      assertEquals(CoinLore.retryDelay(attempt, Some("Wed, 21 Oct 2026 07:28:00 GMT"), 500.millis, 0.0), (base / 2).millis)
      assertEquals(CoinLore.retryDelay(attempt, None, 500.millis, 1.0), base.millis)
    }
  }

  test("transport timeouts and certificate errors") {
    val timeout = new Fake(failure(timeout = true))
    val e = intercept[ConnectionException](timeout.client(CoinLoreOptions(baseUrl = "http://api.test", timeout = 100.millis)).globalMarket())
    assert(e.isTimeout)
    assert(e.getMessage.contains("no response within 100ms"), e.getMessage)
    assertEquals(timeout.requests.size, 3)

    val cert = new Fake(failure(timeout = false, certificate = true))
    val c = intercept[ConnectionException](cert.client().globalMarket())
    assert(!c.isTimeout)
    assertEquals(cert.requests.size, 1)
  }

  test("allTickers follows nextStart") {
    val fake = new Fake(
      json("""{"data":[{"id":"1"},{"id":"2"}],"meta":{"next_start":2}}"""),
      json("""{"data":[{"id":"3"}],"meta":{"next_start":null}}""")
    )
    assertEquals(fake.client().allTickers(limit = 2).map(_.id).toList, List("1", "2", "3"))
    assertEquals(fake.query(1), Map("start" -> "2", "limit" -> "2"))
  }

  test("paging is lazy, stops when stuck, and throws on errors") {
    val stuck = new Fake(json("""{"data":[{"id":"1"}],"meta":{"next_start":0}}"""))
    assertEquals(stuck.client().allScreenerCoins(ScreenerOptions(maxRsi = Some(30))).size, 1)
    assertEquals(stuck.requests.size, 1)
    assertEquals(stuck.query()("limit"), "100")

    val lazyFake = new Fake(json("""{"data":[{"id":"1"},{"id":"2"}],"meta":{"next_start":2}}"""))
    val it = lazyFake.client().allTickers()
    assertEquals(lazyFake.requests.size, 0)
    assertEquals(it.take(1).toList.size, 1)
    assertEquals(lazyFake.requests.size, 1)

    val failing = new Fake(json("""{"data":[{"id":"1"}],"meta":{"next_start":1}}"""), error(404, "sector_not_found"))
    val seen = scala.collection.mutable.ArrayBuffer.empty[String]
    intercept[NotFoundException](failing.client().allSectorCoins("defi").foreach(q => seen += q.id))
    assertEquals(seen.toList, List("1"))
  }

  test("JDK transport: headers, Retry-After, timeouts and unreachable hosts") {
    val server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0)
    val seen = new java.util.concurrent.atomic.AtomicReference[String]("")
    val calls = new java.util.concurrent.atomic.AtomicInteger(0)
    server.createContext("/api/v2/global/", { exchange =>
      seen.set(exchange.getRequestHeaders.getFirst("User-Agent"))
      val first = calls.getAndIncrement() == 0
      val body = (if (first) """{"error":{"code":"rate_limited","message":"Slow down."}}""" else """{"data":{"coins_count":7}}""").getBytes
      if (first) exchange.getResponseHeaders.set("Retry-After", "0")
      exchange.sendResponseHeaders(if (first) 429 else 200, body.length.toLong)
      exchange.getResponseBody.write(body)
      exchange.close()
    })
    server.createContext("/api/v2/assets/", { exchange =>
      try Thread.sleep(2000)
      catch { case _: InterruptedException => () }
      try {
        exchange.sendResponseHeaders(200, -1)
        exchange.close()
      } catch { case _: IOException => () }
    })
    server.start()
    try {
      val base = s"http://127.0.0.1:${server.getAddress.getPort}"
      assertEquals(CoinLore(CoinLoreOptions(baseUrl = base, userAgent = Some("t/1"))).globalMarket().data.coinsCount, 7)
      assertEquals(seen.get, s"coinlore-crypto-api-scala/${CoinLore.Version} t/1")
      val t = intercept[ConnectionException](CoinLore(CoinLoreOptions(baseUrl = base, timeout = 200.millis, maxRetries = 0)).assets())
      assert(t.isTimeout)
    } finally server.stop(0)

    val port = { val s = new ServerSocket(0); try s.getLocalPort finally s.close() }
    val e = intercept[ConnectionException](
      CoinLore(CoinLoreOptions(baseUrl = s"http://127.0.0.1:$port", maxRetries = 1, retryBackoff = 1.milli)).globalMarket()
    )
    assert(!e.isTimeout)
  }

  test("version matches build.sbt and the changelog") {
    def read(name: String) = new String(Files.readAllBytes(Paths.get(name)), "UTF-8")
    assertEquals("""ThisBuild / version := "([^"]+)"""".r.findFirstMatchIn(read("build.sbt")).map(_.group(1)), Some(CoinLore.Version))
    assertEquals("""\n## (\S+)""".r.findFirstMatchIn(read("CHANGELOG.md")).map(_.group(1)), Some(CoinLore.Version))
  }
}
