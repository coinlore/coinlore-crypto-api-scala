package com.coinlore.cryptoapi.scaladsl

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

import scala.concurrent.duration._
import scala.util.Random


/** Settings of a [[CoinLore]] client.
  *
  * @param baseUrl the API host, without /api/v2. Change it only to route requests through your own proxy or mirror.
  * @param timeout the connect and response timeout of each attempt.
  * @param maxRetries extra attempts after a network error or an HTTP 429, 502, 503 or 504 response; 0 disables them.
  * @param retryBackoff the first retry wait, doubled for each later attempt up to 8 seconds, with jitter. A
  *   Retry-After header takes precedence, up to 30 seconds.
  * @param apiKey an optional key, sent as X-API-Key. The public API needs none.
  * @param userAgent text added to the User-Agent header, such as your app's name.
  * @param transport replaces the HTTP client; the default is [[JdkTransport]].
  * @param sleep replaces the wait between retries, for tests.
  */
final case class CoinLoreOptions(
    baseUrl: String = CoinLore.DefaultBaseUrl,
    timeout: FiniteDuration = 10.seconds,
    maxRetries: Int = 2,
    retryBackoff: FiniteDuration = 500.millis,
    apiKey: Option[String] = None,
    userAgent: Option[String] = None,
    transport: Option[Transport] = None,
    sleep: FiniteDuration => Unit = d => Thread.sleep(d.toMillis)
)

/** Filters of the screener. Bounds are inclusive; None leaves a filter out.
  *
  * @param category a sector ID from [[CoinLore.sectors]].
  * @param rating bullish, bearish, or an exact daily rating such as neutral.
  * @param sort market_cap (default), volume, volume_change or rsi.
  * @param order desc (default) or asc.
  * @param limit page size: default 20 for one page, 100 for [[CoinLore.allScreenerCoins]].
  */
final case class ScreenerOptions(
    minRsi: Option[Double] = None,
    maxRsi: Option[Double] = None,
    minVolume: Option[Double] = None,
    minMarketCap: Option[Double] = None,
    category: Option[String] = None,
    rating: Option[String] = None,
    sort: Option[String] = None,
    order: Option[String] = None,
    start: Int = 0,
    limit: Option[Int] = None
)

object CoinLore {

  /** This library's version, sent in the User-Agent header. */
  val Version: String = "1.0.0"

  /** The official API host. */
  val DefaultBaseUrl: String = "https://api.coinlore.net"

  def apply(options: CoinLoreOptions = CoinLoreOptions()): CoinLore = new CoinLore(options)

  private val Retryable = Set(429, 502, 503, 504)

  private[scaladsl] def retryDelay(attempt: Int, retryAfter: Option[String], backoff: FiniteDuration, random: Double)
      : FiniteDuration = {
    val seconds = retryAfter.flatMap(s => scala.util.Try(s.trim.toDouble).toOption).filter(d => !d.isNaN && !d.isInfinite)
    seconds match {
      case Some(s) => math.round(math.min(math.max(s, 0.0), 30.0) * 1000).millis
      case None => // absent, an HTTP date or junk
        val base = math.min(8000.0, backoff.toMillis.toDouble * math.pow(2, math.min(attempt, 16).toDouble))
        math.round(base * (0.5 + random / 2)).millis
    }
  }

  /** A query value: collections are joined with commas, numbers never use exponents, and None or empty values are
    * left out.
    */
  private[scaladsl] def queryValue(value: Any): Option[String] = value match {
    case null | None                                 => None
    case Some(inner)                                 => queryValue(inner)
    case s: String                                   => Some(s).filter(_.nonEmpty)
    case d: Double if d.isNaN || d.isInfinite        => None
    case d: Double                                   => Some(plain(new java.math.BigDecimal(java.lang.Double.toString(d))))
    case f: Float if f.isNaN || f.isInfinite         => None
    case f: Float                                    => Some(plain(new java.math.BigDecimal(java.lang.Float.toString(f))))
    case b: BigDecimal                               => Some(plain(b.bigDecimal))
    case b: java.math.BigDecimal                     => Some(plain(b))
    case items: Iterable[_] =>
      val parts = items.flatMap(queryValue)
      if (parts.isEmpty) None else Some(parts.mkString(","))
    case other => Some(other.toString).filter(_.nonEmpty)
  }

  private def plain(value: java.math.BigDecimal): String =
    if (value.signum == 0) "0" else value.stripTrailingZeros.toPlainString

  // Percent-encodes a query component, keeping commas readable as list separators.
  private def encode(text: String): String =
    URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20").replace("%2C", ",")

  private[scaladsl] def apiError(status: Int, body: String): ApiException = {
    val error = scala.util.Try(Json.parse(body)).toOption.map(_("error")).getOrElse(Json.Null)
    val code = error("code") match { case Json.Str(c) => Some(c); case _ => None }
    val message = error("message") match { case Json.Str(m) => m; case _ => s"HTTP $status" }
    status match {
      case 400           => new InvalidParameterException(status, code, message, body)
      case 404           => new NotFoundException(status, code, message, body)
      case 429           => new RateLimitException(status, code, message, body)
      case 503           => new DataUnavailableException(status, code, message, body)
      case s if s >= 500 => new ServerException(status, code, message, body)
      case _             => new ApiException(status, code, message, body)
    }
  }
}

/** Client for the CoinLore cryptocurrency API v2.
  *
  * Calls block the calling thread; wrap them in a `Future` or your effect's blocking operation to run them
  * concurrently. A client holds one JDK HttpClient and is safe to share between threads.
  *
  * {{{
  * val client = CoinLore()
  * val prices = client.price(Seq("bitcoin", "ethereum"))
  * println(prices.data("bitcoin").prices("USD"))
  * }}}
  *
  * Coins can be named by slug or symbol in price, search, compare and convert. Other methods take CoinLore's coin ID
  * (Bitcoin is 90, Ethereum 80) as a number or a string.
  */
final class CoinLore(val options: CoinLoreOptions = CoinLoreOptions()) {
  import CoinLore._

  private val baseUrl = options.baseUrl.reverse.dropWhile(_ == '/').reverse
  private val userAgent = s"coinlore-crypto-api-scala/$Version" + options.userAgent.filter(_.nonEmpty).fold("")(" " + _)
  private lazy val transport: Transport = options.transport.getOrElse(new JdkTransport(options.timeout))

  // ---------------------------------------------------------------- coins and quotes

  /** Prices for up to 100 coins by ID, slug or symbol, keyed by each identifier as given. `vs` lists up to 10
    * currency codes (default USD; btc is supported); `include` any of market_cap, volume_24h and change_24h. Unknown
    * identifiers are listed in [[PriceMeta.notFound]].
    */
  def price(ids: Seq[Any], vs: Seq[String] = Nil, include: Seq[String] = Nil)
      : ApiResponse[Map[String, PriceEntry], PriceMeta] =
    wrapped("price", Seq("ids" -> ids, "vs" -> vs, "include" -> include), mapOf(PriceEntry.fromJson), PriceMeta.fromJson)

  /** Coins matching a name, symbol, slug or token contract address, best match first (up to 20). */
  def search(query: String, includeMarket: Boolean = false): ApiResponse[Vector[SearchResult], Json] =
    wrapped("search", Seq("q" -> query, "include" -> (if (includeMarket) "market" else None)), listOf(SearchResult.fromJson), raw)

  /** The asset directory. */
  def assets(): ApiResponse[Vector[Asset], Json] = wrapped("assets", Nil, listOf(Asset.fromJson), raw)

  /** Quotes for up to 100 coin IDs, in request order. `currency` (such as EUR) adds price, marketCap and volume24h
    * in that currency; `currencies` adds prices for up to 10. Use one or the other.
    */
  def ticker(ids: Seq[Any], currency: Option[String] = None, currencies: Seq[String] = Nil)
      : ApiResponse[Vector[Quote], QuoteMeta] =
    wrapped("ticker", Seq("id" -> ids, "currency" -> currency, "currencies" -> currencies), listOf(Quote.fromJson), QuoteMeta.fromJson)

  /** One page of quotes for all coins, by rank. [[QuoteMeta.nextStart]] is the next page's start, None at the end. */
  def tickers(start: Int = 0, limit: Int = 100, currency: Option[String] = None, currencies: Seq[String] = Nil)
      : ApiResponse[Vector[Quote], QuoteMeta] =
    wrapped(
      "tickers",
      Seq("start" -> start, "limit" -> limit, "currency" -> currency, "currencies" -> currencies),
      listOf(Quote.fromJson),
      QuoteMeta.fromJson
    )

  /** Every coin's quote, fetching pages of `limit` as the iterator is consumed. */
  def allTickers(limit: Int = 100, currency: Option[String] = None, currencies: Seq[String] = Nil): Iterator[Quote] =
    pages(0)(start => tickers(start, limit, currency, currencies))

  /** Coin details, links, supply, price milestones, sectors and contracts. */
  def coinInfo(coin: Any): ApiResponse[CoinInfo, Json] = wrapped("coin/info", Seq("id" -> coin), objOf(CoinInfo.fromJson), raw)

  /** Daily USD candles, newest first. `limit` is 1-365, default 365. */
  def ohlcv(coin: Any, limit: Option[Int] = None): ApiResponse[Vector[Candle], Json] =
    wrapped("coin/ohlcv", Seq("coin" -> coin, "limit" -> limit), listOf(Candle.fromJson), raw)

  /** USD prices over the last 24 hours, oldest first. `interval` is 1h (default, up to 24 points) or 30m (up to 48). */
  def history(coin: Any, interval: Option[String] = None, limit: Option[Int] = None): ApiResponse[Vector[PricePoint], Json] =
    wrapped("coin/history", Seq("id" -> coin, "interval" -> interval, "limit" -> limit), listOf(PricePoint.fromJson), raw)

  /** Chart-ready USD price series for up to 20 coins. `period` is 24h, 7d (default), 30d, 90d or 1y. */
  def sparklines(ids: Seq[Any], period: Option[String] = None): Sparklines =
    get("sparklines", "ids" -> ids, "period" -> period) match {
      case o: Json.Obj => Sparklines.fromJson(o)
      case _           => unexpected("sparklines")
    }

  /** Up to 50 markets for a coin, highest USD volume first. */
  def markets(coin: Any): ApiResponse[Vector[Market], Json] = wrapped("coin/markets", Seq("id" -> coin), listOf(Market.fromJson), raw)

  /** The daily technical rating, signal counts and indicators. Throws [[NotFoundException]] with code
    * technicals_not_available when the coin has no current data.
    */
  def technicals(coin: Any): ApiResponse[Technicals, Json] = unwrapped("coin/technicals", coin)(Technicals.fromJson)

  /** Model price projections: tomorrow, 7 days and coming years. They are model output, not guaranteed prices. Throws
    * [[NotFoundException]] with code forecast_not_available when the coin has none.
    */
  def forecast(coin: Any): ApiResponse[Forecast, ForecastMeta] =
    wrapped("coin/forecast", Seq("id" -> coin), objOf(Forecast.fromJson), ForecastMeta.fromJson)

  /** Liquidity rating, active exchange and pair counts, and data quality. */
  def liquidity(coin: Any): ApiResponse[Liquidity, LiquidityMeta] =
    wrapped("coin/liquidity", Seq("id" -> coin), objOf(Liquidity.fromJson), LiquidityMeta.fromJson)

  /** 7d, 30d, 90d, 1y and YTD returns, ATH drawdown and 30-day volatility. */
  def performance(coin: Any): ApiResponse[Performance, Json] = unwrapped("performance", coin)(Performance.fromJson)

  /** Reddit and Twitter statistics. */
  def socialStats(coin: Any): ApiResponse[Json, Json] = wrapped("coin/social_stats", Seq("id" -> coin), objOf(identity), raw)

  /** Compares 2 to 5 coins: returns, volatility, drawdown, correlation and a normalized chart. `days` is 7-365. */
  def compare(ids: Seq[Any], days: Option[Int] = None): ApiResponse[Json, Json] =
    wrapped("compare", Seq("ids" -> ids, "days" -> days), objOf(identity), raw)

  // ---------------------------------------------------------------- currencies

  /** Supported currency codes and their rates per USD. */
  def currencies(): ApiResponse[Vector[Currency], Json] = wrapped("currencies", Nil, listOf(Currency.fromJson), raw)

  /** Converts `amount` (default 1) of a coin to another coin or a fiat currency. `from` is a coin ID or slug; `to` a
    * coin ID, slug or currency code.
    */
  def convert(from: Any, to: Any, amount: Option[BigDecimal] = None): ApiResponse[Conversion, Json] =
    wrapped("convert", Seq("from" -> from, "to" -> to, "amount" -> amount), objOf(Conversion.fromJson), raw)

  // ---------------------------------------------------------------- sectors

  /** Every sector with its member count, market cap, volume and change. */
  def sectors(): ApiResponse[Vector[Sector], Json] = wrapped("sectors", Nil, listOf(Sector.fromJson), raw)

  /** One page of a sector's member quotes, by market cap. [[QuoteMeta.sector]] describes the sector. */
  def sector(sectorId: String, start: Int = 0, limit: Int = 100): ApiResponse[Vector[Quote], QuoteMeta] =
    wrapped("sector", Seq("id" -> sectorId, "start" -> start, "limit" -> limit), listOf(Quote.fromJson), QuoteMeta.fromJson)

  /** Every member quote of a sector, fetching pages as the iterator is consumed. */
  def allSectorCoins(sectorId: String): Iterator[Quote] = pages(0)(start => sector(sectorId, start))

  // ---------------------------------------------------------------- exchanges

  /** The exchange directory. */
  def exchanges(): ApiResponse[Vector[Exchange], Json] = wrapped("exchanges", Nil, listOf(Exchange.fromJson), raw)

  /** Exchange details and up to 100 trading pairs. */
  def exchange(exchangeId: Any): ApiResponse[Json, Json] = wrapped("exchange", Seq("id" -> exchangeId), objOf(identity), raw)

  // ---------------------------------------------------------------- market overview

  /** Total market cap and volume, dominance and 24-hour changes. */
  def globalMarket(): ApiResponse[GlobalMarket, Json] = wrapped("global", Nil, objOf(GlobalMarket.fromJson), raw)

  /** The Crypto Fear & Greed Index (0-100) from alternative.me. */
  def fearAndGreed(): ApiResponse[FearAndGreed, Json] = wrapped("fear-and-greed", Nil, objOf(FearAndGreed.fromJson), raw)

  /** Up to 20 biggest winners and losers. `sort` is 1h, 24h (default) or 7d. */
  def movers(sort: Option[String] = None): ApiResponse[Movers, Json] =
    wrapped("movers", Seq("sort" -> sort), objOf(Movers.fromJson), raw)

  /** Coins matching every given filter. */
  def screener(options: ScreenerOptions = ScreenerOptions()): ApiResponse[Vector[ScreenerRow], QuoteMeta] =
    wrapped(
      "screener",
      Seq(
        "min_rsi" -> options.minRsi,
        "max_rsi" -> options.maxRsi,
        "min_volume" -> options.minVolume,
        "min_market_cap" -> options.minMarketCap,
        "category" -> options.category,
        "rating" -> options.rating,
        "sort" -> options.sort,
        "order" -> options.order,
        "start" -> options.start,
        "limit" -> options.limit.getOrElse(20)
      ),
      listOf(ScreenerRow.fromJson),
      QuoteMeta.fromJson
    )

  /** Every coin matching the filters, fetching pages of `options.limit` (default 100) as the iterator is consumed. */
  def allScreenerCoins(options: ScreenerOptions = ScreenerOptions()): Iterator[ScreenerRow] = {
    val base = options.copy(limit = options.limit.orElse(Some(100)))
    pages(options.start)(start => screener(base.copy(start = start)))
  }

  // ---------------------------------------------------------------- raw access

  /** Calls any v2 route and returns its JSON. `path` is relative to /api/v2/, such as coin/info. Use it for routes
    * added after this release.
    */
  def get(path: String, params: (String, Any)*): Json = {
    val body = request(path, params)
    try Json.parse(body)
    catch { case e: IllegalArgumentException => throw new CoinLoreException(s"The API returned invalid JSON for $path", e) }
  }

  /** Calls a route as CSV and returns the text. Supported by price, tickers, coin/ohlcv and coin/history. */
  def getCsv(path: String, params: (String, Any)*): String = request(path, params :+ ("format" -> "csv"))

  /** The full URL for a route and parameters. */
  def url(path: String, params: (String, Any)*): String = {
    val query = params.flatMap { case (k, v) => queryValue(v).map(t => s"${encode(k)}=${encode(t)}") }
    val route = s"$baseUrl/api/v2/${path.dropWhile(_ == '/').reverse.dropWhile(_ == '/').reverse}/"
    if (query.isEmpty) route else route + "?" + query.mkString("&")
  }

  // ---------------------------------------------------------------- internals

  private val raw: Json => Json = j => if (j.isNull) Json.Obj(scala.collection.immutable.VectorMap.empty) else j

  private def objOf[T](f: Json => T): Json => Option[T] = {
    case o: Json.Obj => Some(f(o))
    case _           => None
  }

  private def listOf[T](f: Json => T): Json => Option[Vector[T]] = {
    case Json.Arr(items) => Some(items.collect { case o: Json.Obj => f(o) })
    case _               => None
  }

  private def mapOf[T](f: Json => T): Json => Option[Map[String, T]] = {
    case o: Json.Obj => Some(o.asObject.collect { case (k, v: Json.Obj) => k -> f(v) })
    case _           => None
  }

  private def unexpected(path: String): Nothing =
    throw new CoinLoreException(s"The API returned unexpected JSON for $path")

  private def wrapped[D, M](path: String, params: Seq[(String, Any)], data: Json => Option[D], meta: Json => M)
      : ApiResponse[D, M] = {
    val root = get(path, params: _*)
    val decoded = data(root("data")).getOrElse(unexpected(path))
    ApiResponse(decoded, meta(root("meta")))
  }

  // /coin/technicals/ and /performance/ return their fields at the top level, unlike every other v2 route. Accept
  // both shapes.
  private def unwrapped[D](path: String, coin: Any)(f: Json => D): ApiResponse[D, Json] =
    get(path, "id" -> coin) match {
      case root: Json.Obj =>
        root("data") match {
          case data: Json.Obj => ApiResponse(f(data), raw(root("meta")))
          case _              => ApiResponse(f(root), raw(Json.Null))
        }
      case _ => unexpected(path)
    }

  private def pages[T](start: Int)(fetch: Int => ApiResponse[Vector[T], QuoteMeta]): Iterator[T] =
    Iterator
      .unfold(Option(start)) {
        case None => None
        case Some(current) =>
          val page = fetch(current)
          // Stop at the end, and guard against a page that would not move forward.
          Some((page.data, page.meta.nextStart.filter(_ > current)))
      }
      .flatten

  private def request(path: String, params: Seq[(String, Any)]): String = {
    val target = url(path, params: _*)
    val headers = Seq("Accept" -> "application/json, text/csv", "User-Agent" -> userAgent) ++
      options.apiKey.filter(_.nonEmpty).map("X-API-Key" -> _)
    val req = Request(target, headers, options.timeout)

    @annotation.tailrec
    def attempt(n: Int): String = {
      val outcome =
        try Right(transport.send(req))
        catch { case e: TransportException => Left(e) }
      outcome match {
        case Right(response) if response.status >= 200 && response.status < 300 => response.body
        case Right(response) if Retryable(response.status) && n < options.maxRetries =>
          options.sleep(retryDelay(n, response.headers.get("retry-after"), options.retryBackoff, Random.nextDouble()))
          attempt(n + 1)
        case Right(response) => throw apiError(response.status, response.body)
        case Left(e) if n < options.maxRetries && !e.isCertificateError =>
          options.sleep(retryDelay(n, None, options.retryBackoff, Random.nextDouble()))
          attempt(n + 1)
        case Left(e) =>
          val reason = if (e.isTimeout) s"no response within ${options.timeout.toMillis}ms" else e.getMessage
          throw new ConnectionException(s"Could not reach $target: $reason", e, e.isTimeout)
      }
    }
    attempt(0)
  }
}
