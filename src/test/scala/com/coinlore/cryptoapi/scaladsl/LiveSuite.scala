package com.coinlore.cryptoapi.scaladsl

/** Calls the real API. Run with: COINLORE_LIVE=1 sbt "testOnly *LiveSuite" */
class LiveSuite extends munit.FunSuite {
  override def munitIgnore: Boolean = !sys.env.get("COINLORE_LIVE").contains("1")

  private val client = CoinLore(CoinLoreOptions(baseUrl = sys.env.getOrElse("COINLORE_BASE_URL", CoinLore.DefaultBaseUrl)))

  test("quotes and pagination") {
    val q = client.ticker(Seq(90)).data.head
    assertEquals(q.symbol, Some("BTC"))
    assertEquals(q.rank, Some(1))
    assert(q.priceUsd.exists(_ > 0))
    val page = client.tickers(limit = 2)
    assertEquals(page.data.size, 2)
    assertEquals(page.meta.nextStart, Some(2))
    val btc = client.price(Seq("btc"), Seq("usd", "eur"), Seq("market_cap")).data("btc")
    assert(btc.prices.contains("EUR"))
    assert(btc.marketCap.exists(_.contains("USD")))
    assertEquals(client.allTickers(limit = 2).take(5).size, 5)
  }

  test("every route") {
    assert(client.search("bitcoin", includeMarket = true).data.nonEmpty)
    assert(client.assets().data.size > 1000)
    assertEquals(client.coinInfo(90).data.symbol, Some("BTC"))
    assert(client.ohlcv(90, Some(2)).data.head.close.isDefined)
    assertEquals(client.history(90, limit = Some(2)).data.size, 2)
    assert(client.sparklines(Seq("bitcoin"), Some("24h")).series("bitcoin").prices.size > 10)
    assert(client.markets(90).data.nonEmpty)
    assert(client.technicals(90).data.rating.isDefined)
    assert(client.forecast(90).data.shortTerm.flatMap(_.tomorrow).isDefined)
    assert(client.liquidity(90).data.rating.flatMap(_.rating).isDefined)
    assert(client.performance(90).data.returns.nonEmpty)
    client.socialStats(90)
    assert(!client.compare(Seq(90, 80), Some(30)).data("coins").isNull)
    assert(client.currencies().data.exists(_.code == "EUR"))
    assert(client.convert("bitcoin", "EUR", Some(BigDecimal("0.5"))).data.convertedAmount.exists(_ > 0))
    assert(client.globalMarket().data.coinsCount > 0)
    val fng = client.fearAndGreed().data.value
    assert(fng >= 0 && fng <= 100)
    assert(client.movers().data.winners.nonEmpty)
    assert(client.screener(ScreenerOptions(minMarketCap = Some(1e9), limit = Some(5))).data.nonEmpty)
  }

  test("sectors, exchanges, CSV and errors") {
    val sector = client.sectors().data.head.id
    assert(client.sector(sector, limit = 2).meta.sector.isDefined)
    val exchange = client.exchanges().data.head.id
    assert(client.exchange(exchange).data.asObject.nonEmpty)
    val csv = client.getCsv("coin/ohlcv", "coin" -> 90, "limit" -> 2)
    assert(csv.startsWith("time,"))
    assertEquals(intercept[NotFoundException](client.coinInfo(999999999)).errorCode, Some("coin_not_found"))
    intercept[InvalidParameterException](client.ticker(Seq("abc")))
  }
}
