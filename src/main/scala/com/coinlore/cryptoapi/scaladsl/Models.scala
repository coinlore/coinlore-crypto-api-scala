package com.coinlore.cryptoapi.scaladsl

// Shapes of the API v2 responses, checked against the live API. Prices, volumes, supplies and percentage changes are
// decimal strings in the API and exact BigDecimal values here. A field the API leaves out or sends as null is None
// or empty.

import scala.collection.immutable.VectorMap

import com.coinlore.cryptoapi.scaladsl.Read._

/** A v2 API response: the route's data and its metadata, such as sync times and pagination. */
final case class ApiResponse[+D, +M](data: D, meta: M)

/** A token contract address on a chain. */
final case class Contract(
    /** The chain, such as ethereum. */
    chain: Option[String] = None,
    /** The contract address. */
    address: Option[String] = None
)

object Contract {
  private[scaladsl] def fromJson(j: Json): Contract = Contract(
    chain = j.str("chain"),
    address = j.str("address")
  )
}

/** A group of coins, such as decentralized-exchange, with its totals. */
final case class Sector(
    /** Sector ID. */
    id: String = "",
    /** Display name. */
    name: Option[String] = None,
    /** Member count. */
    coins: Int = 0,
    /** Total market cap in USD. */
    marketCap: Option[Double] = None,
    /** Total 24-hour volume in USD. */
    volume24h: Option[Double] = None,
    /** 24-hour change in percent. */
    change24h: Option[Double] = None
)

object Sector {
  private[scaladsl] def fromJson(j: Json): Sector = Sector(
    id = j.id("id"),
    name = j.str("name"),
    coins = j.int0("coins"),
    marketCap = j.dbl("market_cap"),
    volume24h = j.dbl("volume_24h"),
    change24h = j.dbl("change_24h")
  )
}

/** A coin's market data, as returned by ticker, tickers, sector and movers. */
final case class Quote(
    /** CoinLore's coin ID, such as "90" for Bitcoin. */
    id: String = "",
    /** Ticker symbol, such as BTC. */
    symbol: Option[String] = None,
    /** Display name. */
    name: Option[String] = None,
    /** URL slug, such as bitcoin. */
    nameId: Option[String] = None,
    /** Rank by market cap. */
    rank: Option[Int] = None,
    /** Price in USD. */
    priceUsd: Option[BigDecimal] = None,
    /** Price in BTC. */
    priceBtc: Option[BigDecimal] = None,
    /** Price change over 1 hour, in percent. */
    percentChange1h: Option[BigDecimal] = None,
    /** Price change over 24 hours, in percent. */
    percentChange24h: Option[BigDecimal] = None,
    /** Price change over 7 days, in percent. */
    percentChange7d: Option[BigDecimal] = None,
    /** Market cap in USD. */
    marketCapUsd: Option[BigDecimal] = None,
    /** 24-hour trading volume in USD. */
    volume24hUsd: Option[BigDecimal] = None,
    /** Circulating supply. */
    circulatingSupply: Option[BigDecimal] = None,
    /** Total supply. */
    totalSupply: Option[BigDecimal] = None,
    /** Maximum supply; None when unlimited or unknown. */
    maxSupply: Option[BigDecimal] = None,
    /** Price in the requested currency. */
    price: Option[BigDecimal] = None,
    /** Market cap in the requested currency. */
    marketCap: Option[BigDecimal] = None,
    /** 24-hour volume in the requested currency. */
    volume24h: Option[BigDecimal] = None,
    /** Prices in the requested currencies, keyed by uppercase code. */
    prices: Option[VectorMap[String, BigDecimal]] = None
)

object Quote {
  private[scaladsl] def fromJson(j: Json): Quote = Quote(
    id = j.id("id"),
    symbol = j.str("symbol"),
    name = j.str("name"),
    nameId = j.str("nameid"),
    rank = j.int("rank"),
    priceUsd = j.dec("price_usd"),
    priceBtc = j.dec("price_btc"),
    percentChange1h = j.dec("percent_change_1h"),
    percentChange24h = j.dec("percent_change_24h"),
    percentChange7d = j.dec("percent_change_7d"),
    marketCapUsd = j.dec("market_cap_usd"),
    volume24hUsd = j.dec("volume_24h_usd"),
    circulatingSupply = j.dec("circulating_supply"),
    totalSupply = j.dec("total_supply"),
    maxSupply = j.dec("max_supply"),
    price = j.dec("price"),
    marketCap = j.dec("market_cap"),
    volume24h = j.dec("volume_24h"),
    prices = j.optDecMap("prices")
  )
}

/** A coin matching the screener filters: its quote and technical fields. */
final case class ScreenerRow(
    /** The coin's quote. */
    quote: Quote,
    /** 24-hour volume change in percent. */
    volumeChange24h: Option[BigDecimal] = None,
    /** The coin's sector IDs. */
    sectorIds: Vector[String] = Vector.empty,
    /** Daily RSI(14). */
    rsi14: Option[Double] = None,
    /** Daily technical rating. */
    rating: Option[String] = None,
    /** Unix time of the technical data. */
    technicalUpdatedAt: Option[Long] = None
)

object ScreenerRow {
  private[scaladsl] def fromJson(j: Json): ScreenerRow = ScreenerRow(
    quote = Quote.fromJson(j),
    volumeChange24h = j.dec("volume_change_24h"),
    sectorIds = j.strs("sector_ids"),
    rsi14 = j.dbl("rsi_14"),
    rating = j.str("rating"),
    technicalUpdatedAt = j.long("technical_updated_at")
  )
}

/** Metadata of quote lists. Pagination fields are set by paged routes. */
final case class QuoteMeta(
    /** Time of the price snapshot, ISO 8601. */
    syncedAt: Option[String] = None,
    /** Offset of this page. */
    start: Option[Int] = None,
    /** Page size. */
    limit: Option[Int] = None,
    /** Total number of results. */
    total: Option[Int] = None,
    /** Start of the next page; None at the end. */
    nextStart: Option[Int] = None,
    /** The requested currency. */
    currency: Option[String] = None,
    /** The requested currency's rate per USD. */
    ratePerUsd: Option[BigDecimal] = None,
    /** The sector, for sector pages. */
    sector: Option[Sector] = None,
    /** Sort field, for the screener. */
    sort: Option[String] = None,
    /** Sort order, for the screener. */
    order: Option[String] = None
)

object QuoteMeta {
  private[scaladsl] def fromJson(j: Json): QuoteMeta = QuoteMeta(
    syncedAt = j.str("synced_at"),
    start = j.int("start"),
    limit = j.int("limit"),
    total = j.int("total"),
    nextStart = j.int("next_start"),
    currency = j.str("currency"),
    ratePerUsd = j.dec("rate_per_usd"),
    sector = j.obj("sector")(Sector.fromJson),
    sort = j.str("sort"),
    order = j.str("order")
  )
}

/** One coin's prices, keyed by uppercase currency code. */
final case class PriceEntry(
    /** CoinLore's coin ID. */
    id: String = "",
    /** Ticker symbol. */
    symbol: Option[String] = None,
    /** Display name. */
    name: Option[String] = None,
    /** URL slug. */
    nameId: Option[String] = None,
    /** Prices keyed by uppercase currency code, such as USD. */
    prices: VectorMap[String, BigDecimal] = VectorMap.empty,
    /** Market caps, when include has market_cap. */
    marketCap: Option[VectorMap[String, BigDecimal]] = None,
    /** 24-hour volumes, when include has volume_24h. */
    volume24h: Option[VectorMap[String, BigDecimal]] = None,
    /** 24-hour change in percent, when include has change_24h. */
    percentChange24h: Option[BigDecimal] = None
)

object PriceEntry {
  private[scaladsl] def fromJson(j: Json): PriceEntry = PriceEntry(
    id = j.id("id"),
    symbol = j.str("symbol"),
    name = j.str("name"),
    nameId = j.str("nameid"),
    prices = j.decMap("prices"),
    marketCap = j.optDecMap("market_cap"),
    volume24h = j.optDecMap("volume_24h"),
    percentChange24h = j.dec("percent_change_24h")
  )
}

/** Metadata of price. notFound lists identifiers that matched no coin. */
final case class PriceMeta(
    /** Time of the price snapshot. */
    syncedAt: Option[String] = None,
    /** The currencies returned. */
    vs: Vector[String] = Vector.empty,
    /** Identifiers that matched no coin. */
    notFound: Vector[String] = Vector.empty
)

object PriceMeta {
  private[scaladsl] def fromJson(j: Json): PriceMeta = PriceMeta(
    syncedAt = j.str("synced_at"),
    vs = j.strs("vs"),
    notFound = j.strs("not_found")
  )
}

/** A coin found by search. */
final case class SearchResult(
    /** CoinLore's coin ID. */
    id: String = "",
    /** Ticker symbol. */
    symbol: Option[String] = None,
    /** Display name. */
    name: Option[String] = None,
    /** URL slug. */
    nameId: Option[String] = None,
    /** Rank by market cap. */
    rank: Option[Int] = None,
    /** Logo URL. */
    logo: Option[String] = None,
    /** coin or token. */
    assetType: Option[String] = None,
    /** Price in USD, with includeMarket. */
    priceUsd: Option[BigDecimal] = None,
    /** 24-hour change in percent, with includeMarket. */
    percentChange24h: Option[BigDecimal] = None,
    /** Unix time of the price, with includeMarket. */
    updatedAt: Option[Long] = None,
    /** Contract addresses, when found by address. */
    contracts: Vector[Contract] = Vector.empty
)

object SearchResult {
  private[scaladsl] def fromJson(j: Json): SearchResult = SearchResult(
    id = j.id("id"),
    symbol = j.str("symbol"),
    name = j.str("name"),
    nameId = j.str("nameid"),
    rank = j.int("rank"),
    logo = j.str("logo"),
    assetType = j.str("type"),
    priceUsd = j.dec("price_usd"),
    percentChange24h = j.dec("percent_change_24h"),
    updatedAt = j.long("updated_at"),
    contracts = j.list("contracts")(Contract.fromJson)
  )
}

/** An entry of the asset directory. */
final case class Asset(
    /** CoinLore's coin ID. */
    id: String = "",
    /** Ticker symbol. */
    symbol: Option[String] = None,
    /** Display name. */
    name: Option[String] = None,
    /** URL slug. */
    nameId: Option[String] = None,
    /** Rank by market cap. */
    rank: Option[Int] = None
)

object Asset {
  private[scaladsl] def fromJson(j: Json): Asset = Asset(
    id = j.id("id"),
    symbol = j.str("symbol"),
    name = j.str("name"),
    nameId = j.str("nameid"),
    rank = j.int("rank")
  )
}

/** A coin's details. */
final case class CoinInfo(
    /** CoinLore's coin ID. */
    id: String = "",
    /** Ticker symbol. */
    symbol: Option[String] = None,
    /** Display name. */
    name: Option[String] = None,
    /** URL slug. */
    nameId: Option[String] = None,
    /** Rank by market cap. */
    rank: Option[Int] = None,
    /** Logo URL. */
    logo: Option[String] = None,
    /** Official website. */
    website: Option[String] = None,
    /** Twitter / X account. */
    twitter: Option[String] = None,
    /** Block explorer. */
    explorer: Option[String] = None,
    /** Token contracts. */
    contracts: Vector[Contract] = Vector.empty,
    /** All-time high in USD. */
    ath: Option[BigDecimal] = None,
    /** Date of the all-time high. */
    athDate: Option[String] = None,
    /** Circulating supply. */
    circulatingSupply: Option[BigDecimal] = None,
    /** Total supply. */
    totalSupply: Option[BigDecimal] = None,
    /** Maximum supply. */
    maxSupply: Option[BigDecimal] = None,
    /** Launch date, when known. */
    startDate: Option[String] = None,
    /** Platform chain for tokens, when known. */
    platform: Option[String] = None,
    /** The coin's sector IDs. */
    sectorIds: Vector[String] = Vector.empty,
    /** First recorded price in USD. */
    firstPrice: Option[BigDecimal] = None,
    /** Date of the first recorded price. */
    firstPriceDate: Option[String] = None
)

object CoinInfo {
  private[scaladsl] def fromJson(j: Json): CoinInfo = CoinInfo(
    id = j.id("id"),
    symbol = j.str("symbol"),
    name = j.str("name"),
    nameId = j.str("nameid"),
    rank = j.int("rank"),
    logo = j.str("logo"),
    website = j.str("website"),
    twitter = j.str("twitter"),
    explorer = j.str("explorer"),
    contracts = j.list("contracts")(Contract.fromJson),
    ath = j.dec("ath"),
    athDate = j.str("ath_date"),
    circulatingSupply = j.dec("circulating_supply"),
    totalSupply = j.dec("total_supply"),
    maxSupply = j.dec("max_supply"),
    startDate = j.str("startdate"),
    platform = j.str("platform"),
    sectorIds = j.strs("sector_ids"),
    firstPrice = j.dec("first_price"),
    firstPriceDate = j.str("first_price_date")
  )
}

/** A daily USD OHLCV candle. */
final case class Candle(
    /** The day, ISO 8601 UTC. */
    time: Option[String] = None,
    /** Opening price. */
    open: Option[BigDecimal] = None,
    /** Highest price. */
    high: Option[BigDecimal] = None,
    /** Lowest price. */
    low: Option[BigDecimal] = None,
    /** Closing price. */
    close: Option[BigDecimal] = None,
    /** Volume in USD. */
    volume: Option[BigDecimal] = None
)

object Candle {
  private[scaladsl] def fromJson(j: Json): Candle = Candle(
    time = j.str("time"),
    open = j.dec("open"),
    high = j.dec("high"),
    low = j.dec("low"),
    close = j.dec("close"),
    volume = j.dec("volume")
  )
}

/** A USD price at a time. */
final case class PricePoint(
    /** The time, ISO 8601 UTC. */
    time: Option[String] = None,
    /** Price in USD. */
    price: Option[BigDecimal] = None
)

object PricePoint {
  private[scaladsl] def fromJson(j: Json): PricePoint = PricePoint(
    time = j.str("time"),
    price = j.dec("price")
  )
}

/** A USD price series, one point per interval from Sparklines.startAt. A None entry is a gap. */
final case class Sparkline(
    /** CoinLore's coin ID. */
    id: String = "",
    /** Prices, one per interval. */
    prices: Vector[Option[Double]] = Vector.empty
)

object Sparkline {
  private[scaladsl] def fromJson(j: Json): Sparkline = Sparkline(
    id = j.id("id"),
    prices = j.dbls("prices")
  )
}

/** The sparklines response: series keyed by each identifier as given. */
final case class Sparklines(
    /** The period, such as 7d. */
    period: Option[String] = None,
    /** Seconds between points. */
    intervalSeconds: Int = 0,
    /** Unix time of the first point. */
    startAt: Long = 0L,
    /** Always usd. */
    currency: Option[String] = None,
    /** Series keyed by each identifier as given. */
    series: VectorMap[String, Sparkline] = VectorMap.empty
)

object Sparklines {
  private[scaladsl] def fromJson(j: Json): Sparklines = Sparklines(
    period = j.str("period"),
    intervalSeconds = j.int0("interval_seconds"),
    startAt = j.long0("start_at"),
    currency = j.str("currency"),
    series = j.objMap("data")(Sparkline.fromJson)
  )
}

/** A trading pair of a coin. */
final case class Market(
    /** Exchange name. */
    name: Option[String] = None,
    /** Base symbol. */
    base: Option[String] = None,
    /** Quote symbol. */
    quote: Option[String] = None,
    /** Price in the quote currency. */
    price: Option[BigDecimal] = None,
    /** Price in USD. */
    priceUsd: Option[BigDecimal] = None,
    /** Volume in the base currency. */
    volume: Option[BigDecimal] = None,
    /** Volume in USD. */
    volumeUsd: Option[BigDecimal] = None,
    /** Last update. */
    time: Option[String] = None
)

object Market {
  private[scaladsl] def fromJson(j: Json): Market = Market(
    name = j.str("name"),
    base = j.str("base"),
    quote = j.str("quote"),
    price = j.dec("price"),
    priceUsd = j.dec("price_usd"),
    volume = j.dec("volume"),
    volumeUsd = j.dec("volume_usd"),
    time = j.str("time")
  )
}

/** Counts of bullish, neutral and bearish signals. */
final case class Signals(
    /** Bullish signals. */
    bullish: Int = 0,
    /** Neutral signals. */
    neutral: Int = 0,
    /** Bearish signals. */
    bearish: Int = 0
)

object Signals {
  private[scaladsl] def fromJson(j: Json): Signals = Signals(
    bullish = j.int0("bullish"),
    neutral = j.int0("neutral"),
    bearish = j.int0("bearish")
  )
}

/** A coin's daily technical rating: strong_buy, buy, neutral, sell or strong_sell. */
final case class Technicals(
    /** CoinLore's coin ID. */
    id: String = "",
    /** The interval, such as 1d. */
    interval: Option[String] = None,
    /** strong_buy, buy, neutral, sell or strong_sell. */
    rating: Option[String] = None,
    /** Signal counts. */
    signals: Signals = Signals(),
    /** Indicators such as rsi_14, macd, sma_50, sma_200, ema_20 and adx_14. */
    indicators: VectorMap[String, Option[Double]] = VectorMap.empty,
    /** Unix time of the rating. */
    updatedAt: Option[Long] = None
)

object Technicals {
  private[scaladsl] def fromJson(j: Json): Technicals = Technicals(
    id = j.id("id"),
    interval = j.str("interval"),
    rating = j.str("rating"),
    signals = Signals.fromJson(j("signals")),
    indicators = j.dblMap("indicators"),
    updatedAt = j.long("updated_at")
  )
}

/** A low-high price range. */
final case class PriceRange(
    /** Low end. */
    low: Option[BigDecimal] = None,
    /** High end. */
    high: Option[BigDecimal] = None
)

object PriceRange {
  private[scaladsl] def fromJson(j: Json): PriceRange = PriceRange(
    low = j.dec("low"),
    high = j.dec("high")
  )
}

/** Tomorrow and 7-day projections. */
final case class ShortTermForecast(
    /** Projected price tomorrow. */
    tomorrow: Option[BigDecimal] = None,
    /** Projected price in 7 days. */
    days7: Option[BigDecimal] = None,
    /** Projected 7-day range. */
    range7d: Option[PriceRange] = None
)

object ShortTermForecast {
  private[scaladsl] def fromJson(j: Json): ShortTermForecast = ShortTermForecast(
    tomorrow = j.dec("tomorrow"),
    days7 = j.dec("7d"),
    range7d = j.obj("7d_range")(PriceRange.fromJson)
  )
}

/** CoinLore's model price projections. They are model output, not guaranteed prices. */
final case class Forecast(
    /** CoinLore's coin ID. */
    coinId: Option[String] = None,
    /** Ticker symbol. */
    symbol: Option[String] = None,
    /** Always USD. */
    currency: Option[String] = None,
    /** Tomorrow and 7-day projections. */
    shortTerm: Option[ShortTermForecast] = None,
    /** Projections keyed by year, such as "2030". */
    longTerm: VectorMap[String, BigDecimal] = VectorMap.empty
)

object Forecast {
  private[scaladsl] def fromJson(j: Json): Forecast = Forecast(
    coinId = j.str("coin_id"),
    symbol = j.str("symbol"),
    currency = j.str("currency"),
    shortTerm = j.obj("short_term")(ShortTermForecast.fromJson),
    longTerm = j.decMap("long_term")
  )
}

/** Metadata of forecast. */
final case class ForecastMeta(
    /** The model version. */
    modelVersion: Option[String] = None,
    /** When the forecast was made. */
    generatedAt: Option[String] = None,
    /** The forecast disclaimer. */
    disclaimer: Option[String] = None,
    /** The forecast page on coinlore.com. */
    sourceUrl: Option[String] = None
)

object ForecastMeta {
  private[scaladsl] def fromJson(j: Json): ForecastMeta = ForecastMeta(
    modelVersion = j.str("model_version"),
    generatedAt = j.str("generated_at"),
    disclaimer = j.str("disclaimer"),
    sourceUrl = j.str("source_url")
  )
}

/** Liquidity rating and market counts. */
final case class LiquidityRating(
    /** high, medium, low, very_low or none. */
    rating: Option[String] = None,
    /** Exchanges with recent trades. */
    activeExchanges: Int = 0,
    /** Pairs with recent trades. */
    activePairs: Int = 0
)

object LiquidityRating {
  private[scaladsl] def fromJson(j: Json): LiquidityRating = LiquidityRating(
    rating = j.str("rating"),
    activeExchanges = j.int0("active_exchanges"),
    activePairs = j.int0("active_pairs")
  )
}

/** Freshness of a coin's market data. */
final case class DataQuality(
    /** normal, warning, stale or no_data. */
    status: Option[String] = None,
    /** Whether the data is stale. */
    isStale: Boolean = false
)

object DataQuality {
  private[scaladsl] def fromJson(j: Json): DataQuality = DataQuality(
    status = j.str("status"),
    isStale = j.bool("is_stale")
  )
}

/** A coin's liquidity rating and data quality. */
final case class Liquidity(
    /** CoinLore's coin ID. */
    coinId: Option[String] = None,
    /** Ticker symbol. */
    symbol: Option[String] = None,
    /** Rating and counts. */
    rating: Option[LiquidityRating] = None,
    /** Data freshness. */
    dataQuality: Option[DataQuality] = None
)

object Liquidity {
  private[scaladsl] def fromJson(j: Json): Liquidity = Liquidity(
    coinId = j.str("coin_id"),
    symbol = j.str("symbol"),
    rating = j.obj("liquidity")(LiquidityRating.fromJson),
    dataQuality = j.obj("data_quality")(DataQuality.fromJson)
  )
}

/** Metadata of liquidity. */
final case class LiquidityMeta(
    /** When the data was computed. */
    dataAsOf: Option[String] = None,
    /** The coin page on coinlore.com. */
    sourceUrl: Option[String] = None
)

object LiquidityMeta {
  private[scaladsl] def fromJson(j: Json): LiquidityMeta = LiquidityMeta(
    dataAsOf = j.str("data_as_of"),
    sourceUrl = j.str("source_url")
  )
}

/** A coin's returns and risk measures, in percent. */
final case class Performance(
    /** CoinLore's coin ID. */
    id: String = "",
    /** Returns keyed by 7d, 30d, 90d, 1y and ytd. */
    returns: VectorMap[String, Option[Double]] = VectorMap.empty,
    /** Distance below the all-time high. */
    athDrawdownPct: Option[Double] = None,
    /** Annualized 30-day volatility. */
    volatility30dAnnualizedPct: Option[Double] = None,
    /** Time of the price used. */
    priceSyncedAt: Option[String] = None,
    /** Last daily close used. */
    closesThrough: Option[String] = None
)

object Performance {
  private[scaladsl] def fromJson(j: Json): Performance = Performance(
    id = j.id("id"),
    returns = j.dblMap("returns"),
    athDrawdownPct = j.dbl("ath_drawdown_pct"),
    volatility30dAnnualizedPct = j.dbl("volatility_30d_annualized_pct"),
    priceSyncedAt = j.str("price_synced_at"),
    closesThrough = j.str("closes_through")
  )
}

/** The result of convert. */
final case class Conversion(
    /** The source coin. */
    from: Json = Json.Null,
    /** The target coin or currency. */
    to: Json = Json.Null,
    /** The amount converted. */
    amount: Option[BigDecimal] = None,
    /** The result. */
    convertedAmount: Option[BigDecimal] = None,
    /** Units of to per unit of from. */
    rate: Option[BigDecimal] = None
)

object Conversion {
  private[scaladsl] def fromJson(j: Json): Conversion = Conversion(
    from = j.json("from"),
    to = j.json("to"),
    amount = j.dec("amount"),
    convertedAmount = j.dec("converted_amount"),
    rate = j.dec("rate")
  )
}

/** A supported currency and its rate per USD. */
final case class Currency(
    /** Currency code, such as EUR. */
    code: String = "",
    /** Units per USD. */
    ratePerUsd: Option[BigDecimal] = None
)

object Currency {
  private[scaladsl] def fromJson(j: Json): Currency = Currency(
    code = j.id("code"),
    ratePerUsd = j.dec("rate_per_usd")
  )
}

/** An entry of the exchange directory. */
final case class Exchange(
    /** Exchange ID. */
    id: String = "",
    /** Display name. */
    name: Option[String] = None,
    /** URL slug. */
    nameId: Option[String] = None,
    /** 24-hour volume in USD. */
    volumeUsd: Option[BigDecimal] = None,
    /** Pairs with recent trades. */
    activePairs: Int = 0,
    /** Website. */
    url: Option[String] = None,
    /** Country. */
    country: Option[String] = None
)

object Exchange {
  private[scaladsl] def fromJson(j: Json): Exchange = Exchange(
    id = j.id("id"),
    name = j.str("name"),
    nameId = j.str("name_id"),
    volumeUsd = j.dec("volume_usd"),
    activePairs = j.int0("active_pairs"),
    url = j.str("url"),
    country = j.str("country")
  )
}

/** Total market cap and volume, dominance and 24-hour changes. */
final case class GlobalMarket(
    /** Number of coins. */
    coinsCount: Int = 0,
    /** Number of active markets. */
    activeMarkets: Int = 0,
    /** Total market cap in USD. */
    totalMcap: Option[BigDecimal] = None,
    /** Total 24-hour volume in USD. */
    totalVolume: Option[BigDecimal] = None,
    /** Bitcoin dominance in percent. */
    btcDominance: Option[BigDecimal] = None,
    /** Ethereum dominance in percent. */
    ethDominance: Option[BigDecimal] = None,
    /** 24-hour market cap change in percent. */
    mcapChange: Option[BigDecimal] = None,
    /** 24-hour volume change in percent. */
    volumeChange: Option[BigDecimal] = None,
    /** Average 24-hour price change in percent. */
    avgChangePercent: Option[BigDecimal] = None,
    /** All-time high of total volume. */
    volumeAth: Option[BigDecimal] = None,
    /** All-time high of total market cap. */
    mcapAth: Option[BigDecimal] = None
)

object GlobalMarket {
  private[scaladsl] def fromJson(j: Json): GlobalMarket = GlobalMarket(
    coinsCount = j.int0("coins_count"),
    activeMarkets = j.int0("active_markets"),
    totalMcap = j.dec("total_mcap"),
    totalVolume = j.dec("total_volume"),
    btcDominance = j.dec("btc_d"),
    ethDominance = j.dec("eth_d"),
    mcapChange = j.dec("mcap_change"),
    volumeChange = j.dec("volume_change"),
    avgChangePercent = j.dec("avg_change_percent"),
    volumeAth = j.dec("volume_ath"),
    mcapAth = j.dec("mcap_ath")
  )
}

/** The Crypto Fear & Greed Index, 0 to 100. */
final case class FearAndGreed(
    /** 0 (extreme fear) to 100 (extreme greed). */
    value: Int = 0,
    /** Such as Fear or Greed. */
    classification: Option[String] = None,
    /** When the index was observed. */
    observedAt: Option[String] = None
)

object FearAndGreed {
  private[scaladsl] def fromJson(j: Json): FearAndGreed = FearAndGreed(
    value = j.int0("value"),
    classification = j.str("classification"),
    observedAt = j.str("observed_at")
  )
}

/** The biggest winners and losers. */
final case class Movers(
    /** Biggest gainers. */
    winners: Vector[Quote] = Vector.empty,
    /** Biggest losers. */
    losers: Vector[Quote] = Vector.empty
)

object Movers {
  private[scaladsl] def fromJson(j: Json): Movers = Movers(
    winners = j.list("winners")(Quote.fromJson),
    losers = j.list("losers")(Quote.fromJson)
  )
}
