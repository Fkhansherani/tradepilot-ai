# TradePilot AI — paper-trading starter

A Spring Boot 3.5 / Java 21 starter for a multi-agent trading platform. This repository intentionally runs **PAPER ONLY**. It does not contain live order placement or exchange credentials.

## Safety status
- `tradepilot.mode=PAPER`
- `tradepilot.live-trading-enabled=false`
- `LiveExecutionPort` always throws.
- The included strategy is a teaching prototype (EMA20/EMA50 + RSI14 + average candle range), not a validated profitable strategy.
- The paper adapter currently records simulated order intents; it does not yet simulate realistic partial fills, spread, fees, funding, borrow costs or stop/target execution. Do not use its results as evidence of profitability.

## Run locally
Requirements: Java 21+, Maven 3.9+, PostgreSQL 17.

```bash
createdb tradepilot
mvn spring-boot:run
```

Or start the database with Docker:

```bash
docker compose up -d postgres
mvn spring-boot:run
```

Health: `GET http://localhost:8080/actuator/health`
Mode: `GET http://localhost:8080/api/v1/mode`

## API
`POST /api/v1/analyze` accepts:

```json
{
  "symbol": "BTCUSDT",
  "assetClass": "CRYPTO_FUTURES",
  "style": "INTRADAY",
  "accountEquity": 10000,
  "candles": [
    {"time":"2026-12-12T10:00:00Z","open":90000,"high":90200,"low":89900,"close":90100,"volume":120}
  ]
}
```

Supply at least 60 sequential, closed candles for the current prototype. Values are illustrative. The service returns a signal, deterministic risk decision and (if approved) a paper order. `GET /api/v1/paper/orders` lists in-memory paper intents; this starter does not persist orders yet.

## Agent architecture to implement next
1. Market Data Agent: Binance USD-M and Bitget futures public market streams; validate sequence, timestamp and staleness.
2. Regime Agent: trend / range / high-volatility classification.
3. Strategy Agents: separate scalp, intraday and swing strategies; do not blend time horizons into one indicator rule.
4. Signal Validator: multi-timeframe confirmation, spread/liquidity and event filters.
5. Risk Governor: portfolio limits, daily drawdown, correlated exposure, kill switch and venue-specific constraints. It must be deterministic and independent of the LLM.
6. Execution Agent: paper adapter first; later separate Binance, Bitget and stock-broker adapters.
7. Position Monitor: reconcile broker positions and protective orders from private user streams.
8. Learning Agent: offline evaluation only; no self-modification of live risk limits or strategies.

## Venue/API integration plan
- Binance USD-M Futures: official REST market data and private order endpoints; public WebSocket market streams; private user-data stream for fills/positions. Use exchangeInfo filters, tick size, step size, min notional, reduce-only and position mode correctly.
- Bitget Futures: public market WebSocket; signed private REST order endpoints; private order/position streams. Confirm account mode, product type, position mode, size units and attached TP/SL semantics against current docs.
- US equities: use a separate broker with paper trading, e.g. Alpaca paper API if account and country eligibility permit. Binance/Bitget are not the normal US-equity broker connection.

Never share API secrets with the model. Use separate keys per venue, disable withdrawals, restrict IPs, and grant trade permissions only after paper validation. Keep live adapter in a separate deployable service with a manual kill switch.

## Required before any live trading
- Persistent ledger and idempotency keys.
- Realistic paper fills with bid/ask, fees, slippage, funding and market hours.
- Historical walk-forward tests and out-of-sample evaluation.
- Several weeks of paper forward testing across regimes.
- Broker/exchange reconciliation, protective order verification and recovery tests.
- Country, account and product eligibility checks.
- Explicit human enablement of live mode; never auto-enable from model output.

This is a starter scaffold, not a complete or production-ready trading system and not financial advice.
