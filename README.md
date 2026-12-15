
# TradePilot AI

**A Java Spring Boot backend for algorithmic trading research, backtesting, paper trading, market analysis, and portfolio risk management.**

[![Java](https://img.shields.io/badge/Java-21-orange)](https://www.oracle.com/java/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5.7-brightgreen)](https://spring.io/projects/spring-boot)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-blue)](https://www.postgresql.org/)
[![Maven](https://img.shields.io/badge/Maven-3.9%2B-red)](https://maven.apache.org/)

TradePilot AI is a modular backend project designed to explore trading workflows through market data analysis, technical indicators, strategy evaluation, historical backtesting, paper trading, and risk analytics.

The application exposes REST APIs through Spring Boot and uses PostgreSQL for database support.

**Repository:** https://github.com/Fkhansherani/tradepilot-ai

---

## Table of Contents

- Overview
- Features
- Technology Stack
- Architecture
- API Reference
- Backtesting
- Risk and Performance Analytics
- Installation and Setup
- Running Tests
- Safety and Limitations
- Future Improvements

## Overview

TradePilot AI brings several trading-related backend modules into one application.

The system is organized around these major areas:

1. Market data and technical analysis
2. Market regime and strategy evaluation
3. Historical backtesting
4. Paper trading and position monitoring
5. Portfolio risk assessment
6. Trading analysis orchestration
7. Performance and learning analytics

The project is intended for research, development, and simulated trading workflows. It is not a production-ready automated trading platform.

## Features

### Market Analysis

- Market price and historical candle endpoints
- Technical indicator analysis
- Market scanner
- Market regime analysis
- Symbol validation
- Strategy analysis and risk information
- Strategy signal quality evaluation

### Backtesting Engine

- Historical candle-based backtesting
- Long and short trade processing
- Configurable initial capital
- Risk percentage configuration
- Trading fee and slippage configuration
- Stop-loss and take-profit processing
- Gap-through stop-loss handling
- Mark-to-market unrealized P&L
- Maximum drawdown tracking
- Monthly performance analysis
- Long and short performance breakdown
- Win/loss statistics and expectancy analytics
- Equity curve generation

### Paper Trading

- Paper order creation
- Position retrieval
- Position monitoring
- Trading history
- Paper trading analytics
- Learning and performance analysis

### Risk Management

- Risk assessment APIs
- Portfolio risk analysis
- Position-level risk calculations
- Drawdown monitoring
- Trading performance metrics

### System Monitoring

- Application status endpoint
- Trading mode information
- Spring Boot Actuator health endpoint

## Technology Stack

| Technology | Purpose |
|---|---|
| Java 21 | Backend programming |
| Spring Boot 3.5.7 | Application framework |
| Spring Web | REST APIs |
| Spring WebFlux | Reactive HTTP client |
| Spring Data JPA | Database integration |
| PostgreSQL 17 | Relational database |
| Maven | Build and dependency management |
| Docker Compose | Local database and application setup |
| JUnit 5 | Automated testing |
| Mockito | Unit testing and mocking |
| Spring Boot Actuator | Application monitoring |

## Architecture

The application follows a modular Spring Boot architecture.

```text
TradePilot AI
│
├── API / Controllers
│   ├── TradingController
│   ├── BacktestController
│   ├── MarketDataController
│   ├── PaperTradingController
│   ├── PaperTradingAnalyticsController
│   ├── PaperTradingLearningController
│   ├── PortfolioRiskController
│   ├── StrategySignalQualityController
│   ├── SystemController
│   └── TradePilotOrchestratorController
│
├── Services
│   ├── Backtesting
│   ├── Market Data
│   ├── Risk Management
│   ├── Paper Trading
│   ├── Analytics
│   └── Orchestration
│
├── DTOs
│
├── Database
│   └── PostgreSQL
│
└── Tests
    ├── Unit Tests
    └── Integration Tests
```

The controller layer exposes HTTP endpoints, while service classes handle application logic.

## API Reference

Base URL:

```text
http://localhost:8080
```

### Trading APIs

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/v1/analyze` | Analyze a trading request |
| GET | `/api/v1/paper/orders` | Retrieve paper orders |
| GET | `/api/v1/mode` | Retrieve trading mode |

### Backtesting APIs

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/v1/backtesting/run` | Execute historical backtest |

### Market APIs

| Method | Endpoint | Purpose |
|---|---|---|
| GET | `/api/v1/market/price/{symbol}` | Retrieve market price |
| GET | `/api/v1/market/candles/{symbol}` | Retrieve historical candles |
| GET | `/api/v1/market/indicators/{symbol}` | Retrieve technical indicators |
| GET | `/api/v1/market/scanner` | Run market scanner |
| GET | `/api/v1/market/regime` | Analyze market regime |
| GET | `/api/v1/market/validate/{symbol}` | Validate a trading symbol |
| GET | `/api/v1/market/strategy` | Retrieve strategy analysis |
| GET | `/api/v1/market/risk` | Retrieve risk analysis |
| GET | `/api/v1/market/strategy/quality` | Evaluate strategy signal quality |

### Paper Trading APIs

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/v1/paper-trading/orders` | Create a paper order |
| GET | `/api/v1/paper-trading/positions` | Retrieve positions |
| POST | `/api/v1/paper-trading/positions/{orderId}/monitor` | Monitor a position |
| GET | `/api/v1/paper-trading/history` | Retrieve trading history |
| GET | `/api/v1/paper-trading/analytics` | Retrieve performance analytics |
| GET | `/api/v1/paper-trading/learning` | Retrieve learning analytics |

### Portfolio Risk API

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/v1/portfolio/risk` | Assess portfolio risk |

### Orchestrator API

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/v1/orchestrator/analyze` | Run orchestrated trading analysis |

### System APIs

| Method | Endpoint | Purpose |
|---|---|---|
| GET | `/api/v1/system/status` | Retrieve system status |
| GET | `/actuator/health` | Application health check |

## Backtesting

The backtesting engine evaluates historical market candles and generates trade and performance statistics.

Supported request configuration includes:

- Trading symbol
- Candle interval
- Historical candle limit
- Initial capital
- Risk percentage
- Fee percentage
- Slippage percentage

Supported symbols:

- BTCUSDT
- ETHUSDT

Supported intervals:

- 1m
- 5m
- 15m
- 1h

Historical candle limit: 100 to 500.

Example request:

```json
{
  "symbol": "BTCUSDT",
  "interval": "5m",
  "limit": 100,
  "initialCapital": 1000,
  "riskPercent": 1,
  "feePercent": 0.1,
  "slippagePercent": 0.1
}
```

Example using PowerShell:

```powershell
$body = @{
    symbol = "BTCUSDT"
    interval = "5m"
    limit = 100
    initialCapital = 1000
    riskPercent = 1
    feePercent = 0.1
    slippagePercent = 0.1
} | ConvertTo-Json

Invoke-RestMethod `
    -Uri "http://localhost:8080/api/v1/backtesting/run" `
    -Method Post `
    -ContentType "application/json" `
    -Body $body
```

Backtesting output includes trade statistics, P&L, drawdown, monthly performance, directional performance, and equity curve information.

Historical backtest results do not guarantee future performance.

## Risk and Performance Analytics

The project includes analytics for:

- Total trades
- Winning and losing trades
- Win rate
- Gross profit and gross loss
- Net P&L
- Profit factor
- Average winning and losing trade
- Largest winning and losing trade
- Average risk/reward ratio
- Maximum consecutive wins and losses
- Expectancy per trade
- Expectancy in R
- Maximum drawdown
- Monthly performance
- Long versus short performance

Drawdown tracking includes unrealized P&L using mark-to-market equity.

## Installation and Setup

### Prerequisites

Install the following:

- JDK 21 or later
- Maven 3.9 or later
- Docker Desktop
- Git

### 1. Clone the repository

```bash
git clone https://github.com/Fkhansherani/tradepilot-ai.git
cd tradepilot-ai
```

### 2. Start PostgreSQL

```bash
docker compose up -d postgres
```

The default local database configuration is:

| Setting | Value |
|---|---|
| Database | `tradepilot` |
| Username | `tradepilot` |
| Password | `tradepilot_local_only` |
| Host port | `55433` |
| PostgreSQL port | `5432` |

These are development credentials only. Change them before using any shared or deployed environment.

### 3. Run the Spring Boot application

```bash
mvn spring-boot:run
```

The backend starts at:

```text
http://localhost:8080
```

### Alternative: Run with Docker Compose

To build and start both the application and PostgreSQL:

```bash
docker compose up --build -d
```

### 4. Verify the application

Health check:

```text
http://localhost:8080/actuator/health
```

System status:

```text
http://localhost:8080/api/v1/system/status
```

## API Documentation (Swagger / OpenAPI)

TradePilot AI provides interactive REST API documentation through Swagger UI.

When the application is running locally, access:

- **Swagger UI:** http://localhost:8080/swagger-ui/index.html
- **OpenAPI JSON:** http://localhost:8080/v3/api-docs

Swagger documents the available REST API endpoints, request parameters, request bodies, response structures, and supported schemas.

You can explore endpoints and send API requests directly from the Swagger UI using the **Try it out** feature.

The API documentation covers market analysis, market data, historical backtesting, paper trading, portfolio risk management, strategy quality, and orchestration.

## Running Tests

Execute the complete automated test suite:

```bash
mvn clean test
```

The complete test suite has been verified with:

- **94 tests**
- **0 failures**
- **0 errors**
- **0 skipped**

The tests cover:

- Backtesting and trade execution calculations
- Drawdown and mark-to-market P&L
- Gap-through stop-loss behavior
- Market regime analysis
- Paper trading and position monitoring
- Portfolio risk management
- Strategy signal quality
- Trading analysis orchestration
- REST API controller integration tests
- System status and trading mode endpoints

Controller integration tests use Spring MVC test support and mocked services to verify HTTP responses, request validation, and API behavior.

## Safety and Limitations

**TradePilot AI currently operates in PAPER mode.**

- Live trading is disabled.
- The system status reports `liveTradingEnabled: false`.
- This project should not be treated as a production-ready trading system.
- Strategy performance is not proof of future profitability.
- Paper trading does not necessarily reproduce all real exchange execution conditions.
- Exchange credentials and API secrets must never be committed to GitHub.
- Real trading requires additional execution safeguards, reconciliation, testing, and explicit human authorization.

Never use real capital based only on simulated results.

## Future Improvements

Potential development areas include:

- More realistic paper execution and partial fills
- Persistent trade and order ledger
- Additional strategy implementations
- Multi-timeframe signal validation
- Improved market data validation
- Walk-forward and out-of-sample strategy evaluation
- Exchange-specific paper adapters
- Portfolio exposure and correlation controls
- Monitoring, recovery, and execution reconciliation
- Frontend dashboard

## Author

**Mohammed Faisal Sherani**

GitHub: https://github.com/Fkhansherani

---

*TradePilot AI is an educational and research-oriented trading backend. It is not financial advice or a guarantee of trading returns.*
