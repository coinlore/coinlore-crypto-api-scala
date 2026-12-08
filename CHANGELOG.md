# Changelog

## 1.0.0

First release, for the CoinLore API v2. Maven coordinates `com.coinlore::coinlore-crypto-api-scala:1.0.0`, for Scala 2.13 and 3.

- `CoinLore` client with a method for every v2 route, including forecasts, liquidity, technicals, screener, compare, sectors and fear and greed.
- Case classes for every response, with prices, volumes and supplies as exact `BigDecimal`.
- No dependencies beyond the Scala standard library: the JDK's `HttpClient` and a built-in JSON parser that keeps numbers exact.
- Typed exceptions for API error codes, retries for temporary failures, and lazy iterators for paginated routes.
