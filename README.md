# Free Crypto API for Scala – CoinLore SDK

[![Maven Central](https://img.shields.io/maven-central/v/com.coinlore/coinlore-crypto-api-scala_3.svg)](https://central.sonatype.com/artifact/com.coinlore/coinlore-crypto-api-scala_3)
[![Tests](https://github.com/coinlore/coinlore-crypto-api-scala/actions/workflows/tests.yml/badge.svg)](https://github.com/coinlore/coinlore-crypto-api-scala/actions/workflows/tests.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](https://github.com/coinlore/coinlore-crypto-api-scala/blob/main/LICENSE)
[![API v2](https://img.shields.io/badge/API-v2-orange.svg)](https://www.coinlore.com/cryptocurrency-data-api)
[![API key: not required](https://img.shields.io/badge/API%20key-not%20required-brightgreen.svg)](https://www.coinlore.com/cryptocurrency-data-api)

**Free Crypto API for Scala. 15,000+ cryptocurrencies. 26 endpoints. No API key or registration required for public API access.**

The official Scala SDK for the free [CoinLore Cryptocurrency API](https://www.coinlore.com/cryptocurrency-data-api) (v2). Access live cryptocurrency prices, historical market data, market capitalization, trading volume and advanced crypto analytics for 15,000+ cryptocurrencies, with case classes and exact `BigDecimal` prices, for Scala 2.13 and 3.

[API documentation](https://www.coinlore.com/cryptocurrency-data-api) · [MCP server for AI assistants](https://www.coinlore.com/crypto-mcp-server) · [CoinLore website](https://www.coinlore.com) · [Changelog](https://github.com/coinlore/coinlore-crypto-api-scala/blob/main/CHANGELOG.md) · [Report an issue](https://github.com/coinlore/coinlore-crypto-api-scala/issues)

## Installation

sbt:

```scala
libraryDependencies += "com.coinlore" %% "coinlore-crypto-api-scala" % "1.0.0"
```

Scala CLI:

```scala
//> using dep com.coinlore::coinlore-crypto-api-scala:1.0.0
```

Mill:

```scala
ivy"com.coinlore::coinlore-crypto-api-scala:1.0.0"
```

Published for Scala 2.13 and Scala 3 (built with the 3.3 LTS, so it works with any later Scala 3). Needs Java 11 or later.

## Quick start

```scala
import com.coinlore.cryptoapi.scaladsl._

val client = CoinLore()

// Get Bitcoin and Ethereum prices
val prices = client.price(Seq("bitcoin", "ethereum"))
println(prices.data("bitcoin").prices("USD")) // 47749.926315789

// Get historical Bitcoin prices: the last 30 daily candles
val candles = client.ohlcv(90, limit = Some(30))
println(candles.data.head.close)

// Get technical analysis
println(client.technicals(90).data.rating) // Some(sell)
```

No API key or configuration required.

Each method returns an `ApiResponse` with the API's `data` and `meta` (sync times, pagination and sources) as case classes. Coins can be named by slug or symbol in `price`, `search`, `compare` and `convert`. Other methods take CoinLore's coin ID (Bitcoin is `90`, Ethereum `80`), as a number or a string.

Prices, market caps, volumes, supplies and percentage changes arrive from the API as decimal strings and are read exactly as `BigDecimal`. Analytics such as returns, volatility and indicator values are `Double`. A field the API leaves out or sends as null is `None` or empty. Times are ISO 8601 strings in UTC, or Unix seconds where the API sends them.

## Features

- **Live cryptocurrency prices**: Bitcoin, Ethereum, Solana and thousands of altcoins, in USD, BTC and 10+ fiat currencies.
- **Historical market data**: daily OHLCV candles, price history and sparklines.
- **Technical analysis**: RSI, indicators and daily technical ratings.
- **Price predictions**: short-term and long-term model-based forecasts.
- **Exchange data**: trading pairs, volumes, liquidity ratings and market information.
- **Crypto market analytics**: market dominance, the Fear & Greed Index, sectors, performance comparisons and cryptocurrency screening.
- **Zero runtime dependencies**: the JDK's `HttpClient` and a built-in JSON parser.
- **Decimal precision**: prices as `BigDecimal`, exactly as the API sends them.
- **Scala 2.13 and 3**: case classes, `Option` for missing values, and lazy iterators for pagination.
- **Reliable requests**: automatic retries and typed exceptions.

## Endpoint coverage

| Category | Features |
| --- | --- |
| Cryptocurrency prices | Live quotes, market caps, trading volumes, prices in 10+ fiat currencies, conversion |
| Historical data | Daily OHLCV candles, intraday prices for the last 24 hours, sparklines |
| Technical analysis | RSI, MACD, moving averages and daily technical ratings |
| Price predictions | Short-term and long-term forecasts |
| Market analytics | Fear & Greed Index, market dominance, top gainers and losers |
| Research tools | Screener, coin comparisons, performance and volatility |
| Exchange data | Trading pairs, liquidity ratings, exchange information |
| Asset discovery | Search by name, symbol or contract address, sectors, asset directory |

## Use cases

- Trading bots and quantitative research
- Spark and data pipelines that load crypto market data
- Backends built with http4s, ZIO, Pekko or Play that serve crypto prices
- Cryptocurrency price alerts and market monitoring
- Discord and Telegram crypto bots
- AI agents and cryptocurrency research applications
- Cryptocurrency screeners and market research tools

## AI assistants (MCP)

Working with an AI assistant or agent instead of code? The free [CoinLore MCP server](https://www.coinlore.com/crypto-mcp-server) connects Claude, Cursor, VS Code and other Model Context Protocol clients to the same market data, with 27 read-only tools and no API key. Add this server URL to your client:

```
https://mcp.coinlore.com/mcp
```

See the [MCP server documentation](https://www.coinlore.com/crypto-mcp-server) for setup in each client.

## Examples

```scala
// Prices by slug, symbol or ID, in several currencies
client.price(Seq("bitcoin", "eth", 90), vs = Seq("usd", "eur"), include = Seq("change_24h"))

// Full quotes: price, market cap, volume, supply and 1h/24h/7d changes
client.ticker(Seq(90, 80)).data.foreach(q => println(s"${q.symbol.getOrElse("")} ${q.priceUsd.getOrElse("")}"))

// Find a coin by name or token contract address
client.search("solana")
client.search("0xdac17f958d2ee523a2206206994597c13d831ec7")

// Every coin's quote, 100 per request, fetched as the iterator is consumed
client.allTickers().filter(_.percentChange24h.exists(_ > 10)).take(20).toList

// Daily candles, newest first, and the last 24 hours of prices
client.ohlcv(90, limit = Some(30))
client.history(90, interval = Some("30m"))

// Chart-ready price series
val series = client.sparklines(Seq("bitcoin"), period = Some("7d")).series("bitcoin").prices

// Coin details, markets, technicals, forecast and liquidity
client.coinInfo(90)
client.markets(90)
client.technicals(90)   // daily rating: strong_buy ... strong_sell
client.forecast(90)     // model projections, not guaranteed prices
client.liquidity(90)    // rating and data quality

// Compare coins and convert amounts
client.compare(Seq(90, "ethereum"), days = Some(90))
client.convert("bitcoin", "EUR", amount = Some(BigDecimal("0.25")))

// Market overview
client.globalMarket()
client.fearAndGreed()
client.movers(sort = Some("24h"))

// Oversold large caps with a bullish rating
client
  .allScreenerCoins(ScreenerOptions(maxRsi = Some(30), minMarketCap = Some(1e9), rating = Some("bullish")))
  .map(row => (row.quote.symbol, row.rsi14))
  .toList
```

Calls block the calling thread. To run them concurrently, wrap them in a `Future` or your effect library's blocking operation:

```scala
import scala.concurrent.{ExecutionContext, Future, blocking}
implicit val ec: ExecutionContext = ExecutionContext.global

val global = Future(blocking(client.globalMarket()))
// cats-effect: IO.blocking(client.globalMarket())    ZIO: ZIO.attemptBlocking(client.globalMarket())
```

## Methods

| Method | Route |
| --- | --- |
| `price(ids, vs, include)` | `/api/v2/price/` |
| `search(query, includeMarket)` | `/api/v2/search/` |
| `assets()` | `/api/v2/assets/` |
| `ticker(ids, currency, currencies)` | `/api/v2/ticker/` |
| `tickers(start, limit, currency, currencies)`, `allTickers(...)` | `/api/v2/tickers/` |
| `coinInfo(coin)` | `/api/v2/coin/info/` |
| `ohlcv(coin, limit)` | `/api/v2/coin/ohlcv/` |
| `history(coin, interval, limit)` | `/api/v2/coin/history/` |
| `sparklines(ids, period)` | `/api/v2/sparklines/` |
| `markets(coin)` | `/api/v2/coin/markets/` |
| `technicals(coin)` | `/api/v2/coin/technicals/` |
| `forecast(coin)` | `/api/v2/coin/forecast/` |
| `liquidity(coin)` | `/api/v2/coin/liquidity/` |
| `performance(coin)` | `/api/v2/performance/` |
| `socialStats(coin)` | `/api/v2/coin/social_stats/` |
| `compare(ids, days)` | `/api/v2/compare/` |
| `currencies()` | `/api/v2/currencies/` |
| `convert(from, to, amount)` | `/api/v2/convert/` |
| `sectors()` | `/api/v2/sectors/` |
| `sector(sectorId, start, limit)`, `allSectorCoins(sectorId)` | `/api/v2/sector/` |
| `exchanges()` | `/api/v2/exchanges/` |
| `exchange(exchangeId)` | `/api/v2/exchange/` |
| `globalMarket()` | `/api/v2/global/` |
| `fearAndGreed()` | `/api/v2/fear-and-greed/` |
| `movers(sort)` | `/api/v2/movers/` |
| `screener(options)`, `allScreenerCoins(options)` | `/api/v2/screener/` |

`socialStats`, `compare` and `exchange` return their data as `Json`, the library's JSON value; read it with `json("key")` and `asString`, `asBigDecimal`, `asArray` and friends. `get(path, params*)` calls any v2 route, including ones added after this release. `getCsv(path, params*)` returns CSV text from routes that support it (`price`, `tickers`, `coin/ohlcv`, `coin/history`):

```scala
val info = client.get("coin/info", "id" -> 90)
val name = info("data")("name").asString
val csv = client.getCsv("coin/ohlcv", "coin" -> 90, "limit" -> 365)
```

## Errors

Every exception extends `CoinLoreException`, a `RuntimeException`.

```scala
try client.forecast(12345)
catch {
  case e: NotFoundException  => println(e.errorCode) // Some(coin_not_found) or Some(forecast_not_available)
  case e: CoinLoreException => println(s"Request failed: ${e.getMessage}")
}
```

| Exception | When |
| --- | --- |
| `InvalidParameterException` | HTTP 400, a missing or invalid parameter |
| `NotFoundException` | HTTP 404: unknown coin, exchange or sector, or no data such as `technicals_not_available` |
| `RateLimitException` | HTTP 429 |
| `DataUnavailableException` | HTTP 503, data temporarily unavailable |
| `ServerException` | Other HTTP 5xx |
| `ApiException` | Base of the above; has `statusCode`, `errorCode`, `apiMessage` and `body` |
| `ConnectionException` | The API could not be reached or did not answer in time; `isTimeout` tells which |
| `CoinLoreException` | Base of every exception here |

Use `scala.util.Try(client.globalMarket())` to get a `Try` instead. Network errors and HTTP 429, 502, 503 and 504 responses are retried twice with backoff, following `Retry-After` when sent. Other errors are thrown at once.

## Data freshness and fair use

Prices are refreshed every few minutes, not tick by tick, and responses can be cached briefly on the way to you. Quote responses include `meta.syncedAt`, the time of the price snapshot they come from. Daily data such as OHLCV candles, technical ratings and forecasts update once a day.

The public API has no monthly request quotas. Fair-use and rate limits may apply: keep to around one request per second, cache results you reuse, and avoid polling the same route more often than the data changes. Requests that hit a rate limit throw `RateLimitException` after the automatic retries.

## Options

```scala
import scala.concurrent.duration._

val client = CoinLore(
  CoinLoreOptions(
    baseUrl = "https://api.coinlore.net", // the default
    timeout = 10.seconds,                 // per attempt
    maxRetries = 2,                       // 0 disables retries
    userAgent = Some("my-app/1.0")
  )
)
```

Requests go to the official API host, `https://api.coinlore.net`. Change `baseUrl` only to route requests through your own proxy or mirror.

`transport` replaces the JDK HTTP client with your own `Transport`, for example to use sttp or your framework's client.

## Development

```bash
sbt +test                                   # Scala 3 and 2.13
COINLORE_LIVE=1 sbt "+testOnly *LiveSuite"  # calls the real API
sbt +publishLocal
```

## License

MIT
