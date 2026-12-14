-- PostgreSQL target schema for the next persistence milestone.
-- Apply through Flyway/Liquibase after adding the corresponding JPA entities.
CREATE TABLE IF NOT EXISTS trading_accounts (
  id UUID PRIMARY KEY,
  owner_id UUID NOT NULL,
  venue VARCHAR(24) NOT NULL,
  account_label VARCHAR(80) NOT NULL,
  mode VARCHAR(12) NOT NULL CHECK (mode IN ('PAPER','LIVE')),
  base_currency VARCHAR(12) NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE IF NOT EXISTS market_candles (
  venue VARCHAR(24) NOT NULL,
  asset_class VARCHAR(24) NOT NULL,
  symbol VARCHAR(40) NOT NULL,
  timeframe VARCHAR(8) NOT NULL,
  open_time TIMESTAMPTZ NOT NULL,
  open NUMERIC(30,12) NOT NULL, high NUMERIC(30,12) NOT NULL,
  low NUMERIC(30,12) NOT NULL, close NUMERIC(30,12) NOT NULL,
  volume NUMERIC(36,12) NOT NULL,
  PRIMARY KEY (venue, symbol, timeframe, open_time)
);
CREATE TABLE IF NOT EXISTS trade_signals (
  id UUID PRIMARY KEY,
  account_id UUID REFERENCES trading_accounts(id),
  symbol VARCHAR(40) NOT NULL,
  asset_class VARCHAR(24) NOT NULL,
  style VARCHAR(16) NOT NULL,
  side VARCHAR(8) NOT NULL,
  entry NUMERIC(30,12), stop_loss NUMERIC(30,12), take_profit NUMERIC(30,12),
  confidence NUMERIC(8,6), rationale TEXT NOT NULL,
  strategy_version VARCHAR(40) NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE IF NOT EXISTS risk_decisions (
  id UUID PRIMARY KEY,
  signal_id UUID NOT NULL REFERENCES trade_signals(id),
  approved BOOLEAN NOT NULL,
  reason TEXT NOT NULL,
  quantity NUMERIC(36,12) NOT NULL,
  risk_amount NUMERIC(30,12) NOT NULL,
  notional NUMERIC(30,12) NOT NULL,
  risk_config_version VARCHAR(40) NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE IF NOT EXISTS orders (
  id UUID PRIMARY KEY,
  account_id UUID NOT NULL REFERENCES trading_accounts(id),
  signal_id UUID REFERENCES trade_signals(id),
  venue_order_id VARCHAR(100), client_order_id VARCHAR(100) NOT NULL UNIQUE,
  venue VARCHAR(24) NOT NULL, symbol VARCHAR(40) NOT NULL,
  side VARCHAR(8) NOT NULL, order_type VARCHAR(16) NOT NULL,
  quantity NUMERIC(36,12) NOT NULL, filled_quantity NUMERIC(36,12) NOT NULL DEFAULT 0,
  average_fill_price NUMERIC(30,12), status VARCHAR(24) NOT NULL,
  mode VARCHAR(12) NOT NULL CHECK (mode IN ('PAPER','LIVE')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE IF NOT EXISTS fills (
  id UUID PRIMARY KEY,
  order_id UUID NOT NULL REFERENCES orders(id),
  venue_fill_id VARCHAR(100), quantity NUMERIC(36,12) NOT NULL,
  price NUMERIC(30,12) NOT NULL, fee NUMERIC(30,12) NOT NULL DEFAULT 0,
  filled_at TIMESTAMPTZ NOT NULL
);
CREATE TABLE IF NOT EXISTS positions (
  id UUID PRIMARY KEY,
  account_id UUID NOT NULL REFERENCES trading_accounts(id),
  venue VARCHAR(24) NOT NULL, symbol VARCHAR(40) NOT NULL,
  side VARCHAR(8) NOT NULL, quantity NUMERIC(36,12) NOT NULL,
  average_entry NUMERIC(30,12) NOT NULL,
  stop_order_id VARCHAR(100), take_profit_order_id VARCHAR(100),
  realized_pnl NUMERIC(30,12) NOT NULL DEFAULT 0,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE(account_id, venue, symbol, side)
);
CREATE TABLE IF NOT EXISTS risk_events (
  id UUID PRIMARY KEY,
  account_id UUID NOT NULL REFERENCES trading_accounts(id),
  event_type VARCHAR(40) NOT NULL, severity VARCHAR(12) NOT NULL,
  details JSONB NOT NULL, created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE IF NOT EXISTS agent_runs (
  id UUID PRIMARY KEY,
  task_id UUID NOT NULL, agent_name VARCHAR(60) NOT NULL,
  model_name VARCHAR(80), prompt_version VARCHAR(40),
  status VARCHAR(24) NOT NULL, input_tokens BIGINT, output_tokens BIGINT,
  latency_ms BIGINT, error TEXT, started_at TIMESTAMPTZ NOT NULL,
  finished_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_candles_symbol_time ON market_candles(symbol, timeframe, open_time DESC);
CREATE INDEX IF NOT EXISTS idx_orders_account_status ON orders(account_id, status);
CREATE INDEX IF NOT EXISTS idx_signals_created ON trade_signals(created_at DESC);
CREATE INDEX IF NOT EXISTS idx_agent_runs_task ON agent_runs(task_id, started_at);
