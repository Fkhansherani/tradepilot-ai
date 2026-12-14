
package com.tradepilot.service;

import com.tradepilot.dto.BacktestRequest;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
public class BacktestService {

    private static final int WARMUP_CANDLES = 50;
    private static final double TP1_EXIT_FRACTION = 0.50;
    private static final double QUANTITY_EPSILON = 0.0000000001;

    private static final ZoneId ANALYTICS_ZONE =
            ZoneId.of("Asia/Kolkata");

    private static final DateTimeFormatter MONTH_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM")
                    .withZone(ANALYTICS_ZONE);

    private final MarketDataService marketDataService;

    public BacktestService(MarketDataService marketDataService) {
        this.marketDataService = marketDataService;
    }

    public Map<String, Object> runBacktest(BacktestRequest request) {

        validateRequest(request);

        String symbol = request.getSymbol().toUpperCase();

        List<List<Object>> candles =
                marketDataService.getHistoricalCandles(
                        symbol,
                        request.getInterval(),
                        request.getLimit()
                );

        if (candles == null || candles.size() <= WARMUP_CANDLES) {
            throw new IllegalArgumentException(
                    "Backtesting requires more than 50 closed candles"
            );
        }

        double equity = request.getInitialCapital();

        DrawdownTracker drawdownTracker =
                new DrawdownTracker(request.getInitialCapital());

        List<Map<String, Object>> trades = new ArrayList<>();

        Position position = null;

        int signalsGenerated = 0;
        int skippedSignals = 0;

        for (int i = WARMUP_CANDLES; i < candles.size(); i++) {

            List<Object> candle = candles.get(i);

            long candleTime = timestamp(candle);

            double open = value(candle, 1);
            double high = value(candle, 2);
            double low = value(candle, 3);
            double close = value(candle, 4);

            if (position != null) {

                PositionResult result = processPosition(
                        position, open, high, low, close, request
                );

                equity += result.realizedPnl;

                if (result.closed) {
                    position.exitTime = candleTime;
                    trades.add(buildTradeResult(position, equity));
                    position = null;
                }

                double markToMarketEquity =
                        equity + calculateUnrealizedPnl(
                                position, close, request
                        );

                drawdownTracker.update(markToMarketEquity);
                continue;
            }

            List<List<Object>> history = candles.subList(0, i);
            Signal signal = calculateSignal(history);

            if ("NO_TRADE".equals(signal.direction)) {
                continue;
            }

            signalsGenerated++;

            double entry = applySlippage(
                    open, signal.direction, true,
                    request.getSlippagePercent()
            );

            double riskDistance = signal.atr * 1.5;

            if (!Double.isFinite(riskDistance)
                    || riskDistance <= 0
                    || !Double.isFinite(entry)
                    || entry <= 0) {
                skippedSignals++;
                continue;
            }

            double stopLoss;
            double target1;
            double target2;

            if ("LONG".equals(signal.direction)) {
                stopLoss = entry - riskDistance;
                target1 = entry + riskDistance;
                target2 = entry + (riskDistance * 2);
            } else {
                stopLoss = entry + riskDistance;
                target1 = entry - riskDistance;
                target2 = entry - (riskDistance * 2);
            }

            double plannedRiskAmount =
                    equity * request.getRiskPercent() / 100.0;

            double quantity = plannedRiskAmount / riskDistance;
            quantity = Math.min(quantity, equity / entry);

            if (!Double.isFinite(quantity) || quantity <= 0) {
                skippedSignals++;
                continue;
            }

            double actualRiskAmount = quantity * riskDistance;

            position = new Position(
                    symbol,
                    signal.direction,
                    entry,
                    stopLoss,
                    target1,
                    target2,
                    quantity,
                    actualRiskAmount
            );

            position.entryTime = candleTime;

            PositionResult entryCandleResult = processPosition(
                    position, entry, high, low, close, request
            );

            equity += entryCandleResult.realizedPnl;

            if (entryCandleResult.closed) {
                position.exitTime = candleTime;
                trades.add(buildTradeResult(position, equity));
                position = null;
            }

            double markToMarketEquity =
                    equity + calculateUnrealizedPnl(
                            position, close, request
                    );

            drawdownTracker.update(markToMarketEquity);
        }

        if (position != null) {

            List<Object> finalCandle = candles.get(candles.size() - 1);

            double finalClose = value(finalCandle, 4);
            long finalCandleTime = timestamp(finalCandle);

            double finalMarkToMarketEquity =
                    equity + calculateUnrealizedPnl(
                            position, finalClose, request
                    );

            drawdownTracker.update(finalMarkToMarketEquity);

            double slippedExit = applySlippage(
                    finalClose,
                    position.direction,
                    false,
                    request.getSlippagePercent()
            );

            double pnl = closeRemainingPosition(
                    position,
                    slippedExit,
                    request.getFeePercent()
            );

            equity += pnl;

            position.exitReason = "END_OF_DATA";
            position.realizedPnl += pnl;
            position.closed = true;
            position.exitTime = finalCandleTime;

            trades.add(buildTradeResult(position, equity));
            drawdownTracker.update(equity);
        }

        return buildResponse(
                request,
                candles,
                trades,
                equity,
                drawdownTracker.maximumDrawdown,
                drawdownTracker.maximumDrawdownPercent,
                signalsGenerated,
                skippedSignals
        );
    }

    private long timestamp(List<Object> candle) {
        return Long.parseLong(candle.get(0).toString());
    }

    private double calculateUnrealizedPnl(
            Position position,
            double closePrice,
            BacktestRequest request) {

        if (position == null
                || position.closed
                || position.remainingQuantity <= QUANTITY_EPSILON) {
            return 0;
        }

        double estimatedExitPrice = applySlippage(
                closePrice,
                position.direction,
                false,
                request.getSlippagePercent()
        );

        double quantity = position.remainingQuantity;

        double grossUnrealizedPnl =
                position.direction.equals("LONG")
                        ? (estimatedExitPrice - position.entry) * quantity
                        : (position.entry - estimatedExitPrice) * quantity;

        double remainingEntryFee =
                position.entry * quantity
                        * request.getFeePercent() / 100.0;

        double estimatedExitFee =
                estimatedExitPrice * quantity
                        * request.getFeePercent() / 100.0;

        return grossUnrealizedPnl
                - remainingEntryFee
                - estimatedExitFee;
    }

    private Signal calculateSignal(List<List<Object>> candles) {

        List<Double> closes = new ArrayList<>();
        List<Double> highs = new ArrayList<>();
        List<Double> lows = new ArrayList<>();

        for (List<Object> candle : candles) {
            closes.add(value(candle, 4));
            highs.add(value(candle, 2));
            lows.add(value(candle, 3));
        }

        if (closes.size() < WARMUP_CANDLES) {
            return Signal.noTrade();
        }

        double ema9 = last(ema(closes, 9));
        double ema21 = last(ema(closes, 21));
        double ema50 = last(ema(closes, 50));

        double rsi = calculateRsi(closes, 14);

        List<Double> ema12 = ema(closes, 12);
        List<Double> ema26 = ema(closes, 26);

        List<Double> macdValues = new ArrayList<>();

        for (int i = 0; i < closes.size(); i++) {
            macdValues.add(ema12.get(i) - ema26.get(i));
        }

        double macd = last(macdValues);
        double macdSignal = last(ema(macdValues, 9));
        double histogram = macd - macdSignal;

        String trend;

        if (ema9 > ema21 && ema21 > ema50) {
            trend = "BULLISH";
        } else if (ema9 < ema21 && ema21 < ema50) {
            trend = "BEARISH";
        } else {
            trend = "SIDEWAYS";
        }

        int scannerScore = 0;

        if ("BULLISH".equals(trend)) {
            scannerScore += 2;
        } else if ("BEARISH".equals(trend)) {
            scannerScore -= 2;
        }

        if (rsi > 50) {
            scannerScore++;
        } else if (rsi < 50) {
            scannerScore--;
        }

        if (histogram > 0) {
            scannerScore++;
        } else if (histogram < 0) {
            scannerScore--;
        }

        String marketBias;

        if (scannerScore >= 2) {
            marketBias = "BULLISH_BIAS";
        } else if (scannerScore <= -2) {
            marketBias = "BEARISH_BIAS";
        } else {
            marketBias = "NEUTRAL";
        }

        Regime regime = calculateRegime(highs, lows, closes);

        int score = 0;

        if ("BULLISH".equals(trend)) {
            score += 2;
        } else if ("BEARISH".equals(trend)) {
            score -= 2;
        }

        if ("BULLISH_BIAS".equals(marketBias)) {
            score += 2;
        } else if ("BEARISH_BIAS".equals(marketBias)) {
            score -= 2;
        }

        if (rsi > 50) {
            score++;
        } else if (rsi < 50) {
            score--;
        }

        if (histogram > 0) {
            score++;
        } else if (histogram < 0) {
            score--;
        }

        boolean longConditions =
                score >= 4
                && "BULLISH".equals(trend)
                && histogram > 0
                && rsi > 40
                && rsi < 70;

        boolean shortConditions =
                score <= -4
                && "BEARISH".equals(trend)
                && histogram < 0
                && rsi > 30
                && rsi < 60;

        boolean trending = regime.adx >= 25;
        boolean highVolatility = regime.volatilityRatio >= 1.5;

        if (!trending || highVolatility) {
            return Signal.noTrade();
        }

        if (longConditions) {
            return new Signal("LONG", regime.atr);
        }

        if (shortConditions) {
            return new Signal("SHORT", regime.atr);
        }

        return Signal.noTrade();
    }

    private Regime calculateRegime(
            List<Double> highs,
            List<Double> lows,
            List<Double> closes) {

        int size = closes.size();

        double[] tr = new double[size];
        double[] plusDM = new double[size];
        double[] minusDM = new double[size];

        for (int i = 1; i < size; i++) {

            tr[i] = Math.max(
                    highs.get(i) - lows.get(i),
                    Math.max(
                            Math.abs(highs.get(i) - closes.get(i - 1)),
                            Math.abs(lows.get(i) - closes.get(i - 1))
                    )
            );

            double upward = highs.get(i) - highs.get(i - 1);
            double downward = lows.get(i - 1) - lows.get(i);

            plusDM[i] =
                    upward > downward && upward > 0 ? upward : 0;

            minusDM[i] =
                    downward > upward && downward > 0 ? downward : 0;
        }

        int period = 14;

        double smoothedTR = 0;
        double smoothedPlus = 0;
        double smoothedMinus = 0;

        for (int i = 1; i <= period; i++) {
            smoothedTR += tr[i];
            smoothedPlus += plusDM[i];
            smoothedMinus += minusDM[i];
        }

        List<Double> dx = new ArrayList<>();
        addDx(dx, smoothedTR, smoothedPlus, smoothedMinus);

        for (int i = period + 1; i < size; i++) {

            smoothedTR =
                    smoothedTR - smoothedTR / period + tr[i];

            smoothedPlus =
                    smoothedPlus - smoothedPlus / period + plusDM[i];

            smoothedMinus =
                    smoothedMinus - smoothedMinus / period + minusDM[i];

            addDx(dx, smoothedTR, smoothedPlus, smoothedMinus);
        }

        if (dx.size() < period) {
            return new Regime(0, 0, 0);
        }

        double adx = 0;

        for (int i = 0; i < period; i++) {
            adx += dx.get(i);
        }

        adx /= period;

        for (int i = period; i < dx.size(); i++) {
            adx = ((adx * (period - 1)) + dx.get(i)) / period;
        }

        double atr = smoothedTR / period;

        int start = Math.max(1, size - 30);

        double totalPercent = 0;
        int count = 0;

        for (int i = start; i < size; i++) {
            if (closes.get(i) > 0) {
                totalPercent += (tr[i] / closes.get(i)) * 100;
                count++;
            }
        }

        double averagePercent =
                count == 0 ? 0 : totalPercent / count;

        double atrPercent =
                closes.get(size - 1) == 0
                        ? 0
                        : atr / closes.get(size - 1) * 100;

        double volatilityRatio =
                averagePercent == 0
                        ? 0
                        : atrPercent / averagePercent;

        return new Regime(adx, atr, volatilityRatio);
    }

    private void addDx(
            List<Double> dx,
            double tr,
            double plus,
            double minus) {

        if (tr == 0) {
            dx.add(0.0);
            return;
        }

        double plusDI = plus / tr * 100;
        double minusDI = minus / tr * 100;

        double denominator = plusDI + minusDI;

        dx.add(
                denominator == 0
                        ? 0
                        : Math.abs(plusDI - minusDI)
                        / denominator * 100
        );
    }

    private PositionResult processPosition(
            Position position,
            double open,
            double high,
            double low,
            double close,
            BacktestRequest request) {

        double pnl = 0;

        if (position.direction.equals("LONG")
                && open <= position.stopLoss) {

            pnl += exitAll(
                    position, open,
                    request.getFeePercent(),
                    request.getSlippagePercent()
            );

            position.exitReason = "STOP_LOSS";
            position.realizedPnl += pnl;

            return new PositionResult(pnl, true);
        }

        if (position.direction.equals("SHORT")
                && open >= position.stopLoss) {

            pnl += exitAll(
                    position, open,
                    request.getFeePercent(),
                    request.getSlippagePercent()
            );

            position.exitReason = "STOP_LOSS";
            position.realizedPnl += pnl;

            return new PositionResult(pnl, true);
        }

        boolean stopHit =
                position.direction.equals("LONG")
                        ? low <= position.stopLoss
                        : high >= position.stopLoss;

        if (stopHit) {

            pnl += exitAll(
                    position, position.stopLoss,
                    request.getFeePercent(),
                    request.getSlippagePercent()
            );

            position.exitReason = "STOP_LOSS";
            position.realizedPnl += pnl;

            return new PositionResult(pnl, true);
        }

        if (!position.tp1Hit) {

            boolean target1Hit =
                    position.direction.equals("LONG")
                            ? high >= position.target1
                            : low <= position.target1;

            if (target1Hit) {

                double quantity =
                        position.remainingQuantity * TP1_EXIT_FRACTION;

                pnl += exitQuantity(
                        position,
                        quantity,
                        position.target1,
                        request.getFeePercent(),
                        request.getSlippagePercent()
                );

                position.remainingQuantity -= quantity;
                position.tp1Hit = true;
            }
        }

        if (position.tp1Hit
                && position.remainingQuantity > QUANTITY_EPSILON) {

            boolean target2Hit =
                    position.direction.equals("LONG")
                            ? high >= position.target2
                            : low <= position.target2;

            if (target2Hit) {

                pnl += exitAll(
                        position,
                        position.target2,
                        request.getFeePercent(),
                        request.getSlippagePercent()
                );

                position.exitReason = "TARGET_2";
            }
        }

        if (position.remainingQuantity <= QUANTITY_EPSILON) {
            position.remainingQuantity = 0;
            position.closed = true;
        }

        position.realizedPnl += pnl;

        return new PositionResult(pnl, position.closed);
    }

    private double exitAll(
            Position position,
            double price,
            double feePercent,
            double slippagePercent) {

        double pnl = exitQuantity(
                position,
                position.remainingQuantity,
                price,
                feePercent,
                slippagePercent
        );

        position.remainingQuantity = 0;
        position.closed = true;

        return pnl;
    }

    private double closeRemainingPosition(
            Position position,
            double slippedExitPrice,
            double feePercent) {

        double quantity = position.remainingQuantity;

        if (quantity <= 0) {
            return 0;
        }

        double gross = position.direction.equals("LONG")
                ? (slippedExitPrice - position.entry) * quantity
                : (position.entry - slippedExitPrice) * quantity;

        double exitFee =
                slippedExitPrice * quantity * feePercent / 100.0;

        double entryFee =
                position.entry * quantity * feePercent / 100.0;

        registerExit(position, quantity, slippedExitPrice);
        position.remainingQuantity = 0;

        return gross - exitFee - entryFee;
    }

    private double exitQuantity(
            Position position,
            double quantity,
            double price,
            double feePercent,
            double slippagePercent) {

        if (quantity <= 0) {
            return 0;
        }

        double exitPrice = applySlippage(
                price, position.direction, false, slippagePercent
        );

        double gross = position.direction.equals("LONG")
                ? (exitPrice - position.entry) * quantity
                : (position.entry - exitPrice) * quantity;

        double entryFee =
                position.entry * quantity * feePercent / 100.0;

        double exitFee =
                exitPrice * quantity * feePercent / 100.0;

        registerExit(position, quantity, exitPrice);

        return gross - entryFee - exitFee;
    }

    private void registerExit(
            Position position,
            double quantity,
            double exitPrice) {

        position.totalExitedQuantity += quantity;
        position.totalExitValue += quantity * exitPrice;

        if (position.totalExitedQuantity > 0) {
            position.exitPrice =
                    position.totalExitValue / position.totalExitedQuantity;
        }
    }

    private double applySlippage(
            double price,
            String direction,
            boolean entry,
            double slippagePercent) {

        double slippage = slippagePercent / 100.0;

        if (entry) {
            return direction.equals("LONG")
                    ? price * (1 + slippage)
                    : price * (1 - slippage);
        }

        return direction.equals("LONG")
                ? price * (1 - slippage)
                : price * (1 + slippage);
    }

    private Map<String, Object> buildTradeResult(
            Position position,
            double equity) {

        Map<String, Object> trade = new LinkedHashMap<>();

        trade.put("symbol", position.symbol);
        trade.put("side", position.direction);
        trade.put("entryPrice", round(position.entry));
        trade.put("averageExitPrice", round(position.exitPrice));
        trade.put("stopLoss", round(position.stopLoss));
        trade.put("target1", round(position.target1));
        trade.put("target2", round(position.target2));

        trade.put("initialQuantity", roundQuantity(position.initialQuantity));
        trade.put("remainingQuantity", roundQuantity(position.remainingQuantity));

        trade.put("riskAmount", round(position.riskAmount));
        trade.put("tp1Hit", position.tp1Hit);
        trade.put("exitReason", position.exitReason);
        trade.put("realizedPnl", round(position.realizedPnl));
        trade.put("equityAfterTrade", round(equity));

        trade.put("entryTime", position.entryTime);
        trade.put("exitTime", position.exitTime);

        return trade;
    }

    private Map<String, Object> buildPerformanceAnalytics(
            List<Map<String, Object>> trades,
            double initialCapital) {

        int wins = 0;
        int losses = 0;

        int currentWinStreak = 0;
        int currentLossStreak = 0;
        int maximumWinStreak = 0;
        int maximumLossStreak = 0;

        double totalProfit = 0;
        double totalLoss = 0;
        double largestWin = 0;
        double largestLoss = 0;
        double totalRiskRewardMultiple = 0;
        int validRiskTrades = 0;

        List<Double> equityCurve = new ArrayList<>();
        equityCurve.add(round(initialCapital));

        for (Map<String, Object> trade : trades) {

            double pnl = number(trade.get("realizedPnl"));
            double risk = number(trade.get("riskAmount"));
            double equityAfterTrade =
                    number(trade.get("equityAfterTrade"));

            equityCurve.add(round(equityAfterTrade));

            if (pnl > 0) {

                wins++;
                totalProfit += pnl;
                largestWin = Math.max(largestWin, pnl);

                currentWinStreak++;
                currentLossStreak = 0;

                maximumWinStreak = Math.max(
                        maximumWinStreak,
                        currentWinStreak
                );

            } else if (pnl < 0) {

                losses++;
                totalLoss += Math.abs(pnl);
                largestLoss = Math.min(largestLoss, pnl);

                currentLossStreak++;
                currentWinStreak = 0;

                maximumLossStreak = Math.max(
                        maximumLossStreak,
                        currentLossStreak
                );

            } else {
                currentWinStreak = 0;
                currentLossStreak = 0;
            }

            if (risk > 0) {
                totalRiskRewardMultiple += pnl / risk;
                validRiskTrades++;
            }
        }

        int totalTrades = trades.size();

        double averageWin = wins == 0 ? 0 : totalProfit / wins;
        double averageLoss = losses == 0 ? 0 : totalLoss / losses;

        double averageRiskReward =
                averageLoss == 0
                        ? 0
                        : averageWin / averageLoss;

        double expectancy =
                totalTrades == 0
                        ? 0
                        : (totalProfit - totalLoss) / totalTrades;

        double expectancyR =
                validRiskTrades == 0
                        ? 0
                        : totalRiskRewardMultiple / validRiskTrades;

        Map<String, Object> analytics = new LinkedHashMap<>();

        analytics.put("averageWinningTrade", round(averageWin));
        analytics.put("averageLosingTrade", round(averageLoss));

        analytics.put(
                "largestWinningTrade",
                wins == 0 ? null : round(largestWin)
        );

        analytics.put(
                "largestLosingTrade",
                losses == 0 ? null : round(largestLoss)
        );

        analytics.put("averageRiskRewardRatio", round(averageRiskReward));
        analytics.put("maximumConsecutiveWins", maximumWinStreak);
        analytics.put("maximumConsecutiveLosses", maximumLossStreak);
        analytics.put("expectancyPerTrade", round(expectancy));
        analytics.put("expectancyInR", round(expectancyR));
        analytics.put("equityCurveBasis", "CLOSED_TRADE_EQUITY");
        analytics.put("equityCurve", equityCurve);

        analytics.put(
                "monthlyPerformanceTimezone",
                ANALYTICS_ZONE.getId()
        );

        analytics.put(
                "monthlyPerformance",
                buildMonthlyPerformance(trades)
        );

        analytics.put(
                "longPerformance",
                buildDirectionalPerformance(trades, "LONG")
        );

        analytics.put(
                "shortPerformance",
                buildDirectionalPerformance(trades, "SHORT")
        );

        return analytics;
    }

    private List<Map<String, Object>> buildMonthlyPerformance(
            List<Map<String, Object>> trades) {

        Map<String, List<Map<String, Object>>> monthlyGroups =
                new TreeMap<>();

        for (Map<String, Object> trade : trades) {

            Object exitTimeValue = trade.get("exitTime");

            if (exitTimeValue == null) {
                continue;
            }

            long exitTime;

            try {
                exitTime = Long.parseLong(exitTimeValue.toString());
            } catch (NumberFormatException exception) {
                continue;
            }

            if (exitTime <= 0) {
                continue;
            }

            String month = MONTH_FORMATTER.format(
                    Instant.ofEpochMilli(exitTime)
            );

            monthlyGroups
                    .computeIfAbsent(month, key -> new ArrayList<>())
                    .add(trade);
        }

        List<Map<String, Object>> monthlyResults = new ArrayList<>();

        for (Map.Entry<String, List<Map<String, Object>>> entry
                : monthlyGroups.entrySet()) {

            Map<String, Object> result = new LinkedHashMap<>();

            Map<String, Object> stats =
                    calculateTradeStats(entry.getValue());

            result.put("month", entry.getKey());
            result.putAll(stats);

            monthlyResults.add(result);
        }

        return monthlyResults;
    }

    private Map<String, Object> buildDirectionalPerformance(
            List<Map<String, Object>> trades,
            String direction) {

        List<Map<String, Object>> matchingTrades = new ArrayList<>();

        for (Map<String, Object> trade : trades) {

            Object side = trade.get("side");

            if (side != null
                    && direction.equalsIgnoreCase(side.toString())) {
                matchingTrades.add(trade);
            }
        }

        Map<String, Object> result =
                calculateTradeStats(matchingTrades);

        result.put("side", direction);

        return result;
    }

    private Map<String, Object> calculateTradeStats(
            List<Map<String, Object>> trades) {

        int totalTrades = trades.size();
        int wins = 0;
        int losses = 0;

        double grossProfit = 0;
        double grossLoss = 0;

        for (Map<String, Object> trade : trades) {

            double pnl = number(trade.get("realizedPnl"));

            if (pnl > 0) {
                wins++;
                grossProfit += pnl;
            } else if (pnl < 0) {
                losses++;
                grossLoss += Math.abs(pnl);
            }
        }

        double winRate = totalTrades == 0
                ? 0
                : (double) wins / totalTrades * 100.0;

        Double profitFactor = grossLoss == 0
                ? null
                : grossProfit / grossLoss;

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("totalTrades", totalTrades);
        result.put("winningTrades", wins);
        result.put("losingTrades", losses);
        result.put("winRatePercent", round(winRate));
        result.put("grossProfit", round(grossProfit));
        result.put("grossLoss", round(grossLoss));
        result.put("netPnl", round(grossProfit - grossLoss));
        result.put(
                "profitFactor",
                profitFactor == null ? null : round(profitFactor)
        );

        return result;
    }

    private double number(Object value) {
        if (value == null) {
            return 0;
        }
        return Double.parseDouble(value.toString());
    }

    private Map<String, Object> buildResponse(
            BacktestRequest request,
            List<List<Object>> candles,
            List<Map<String, Object>> trades,
            double finalEquity,
            double maximumDrawdown,
            double maximumDrawdownPercent,
            int signalsGenerated,
            int skippedSignals) {

        int wins = 0;
        int losses = 0;

        double grossProfit = 0;
        double grossLoss = 0;

        for (Map<String, Object> trade : trades) {

            double pnl = number(trade.get("realizedPnl"));

            if (pnl > 0) {
                wins++;
                grossProfit += pnl;
            } else if (pnl < 0) {
                losses++;
                grossLoss += Math.abs(pnl);
            }
        }

        int totalTrades = trades.size();

        double winRate = totalTrades == 0
                ? 0
                : (double) wins / totalTrades * 100;

        Double profitFactor = grossLoss == 0
                ? null
                : grossProfit / grossLoss;

        double netPnl = finalEquity - request.getInitialCapital();
        double netReturn = netPnl / request.getInitialCapital() * 100.0;

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("agent", "TRADEPILOT_BACKTESTING_AGENT");
        response.put("mode", "BACKTEST_ONLY");
        response.put("executionEnabled", false);

        response.put("symbol", request.getSymbol().toUpperCase());
        response.put("interval", request.getInterval());
        response.put("candlesUsed", candles.size());
        response.put("warmupCandles", WARMUP_CANDLES);

        response.put("initialCapital", round(request.getInitialCapital()));
        response.put("finalEquity", round(finalEquity));
        response.put("netPnl", round(netPnl));
        response.put("netReturnPercent", round(netReturn));

        response.put("totalTrades", totalTrades);
        response.put("signalsGenerated", signalsGenerated);
        response.put("skippedSignals", skippedSignals);
        response.put("winningTrades", wins);
        response.put("losingTrades", losses);
        response.put("winRatePercent", round(winRate));

        response.put("grossProfit", round(grossProfit));
        response.put("grossLoss", round(grossLoss));
        response.put("profitFactor", profitFactor);

        response.put("maximumDrawdown", round(maximumDrawdown));
        response.put("maximumDrawdownPercent",
                round(maximumDrawdownPercent));

        response.put("maximumDrawdownBasis", "MARK_TO_MARKET_EQUITY");
        response.put("drawdownIncludesUnrealizedPnl", true);

        response.put(
                "performanceAnalytics",
                buildPerformanceAnalytics(
                        trades,
                        request.getInitialCapital()
                )
        );

        response.put("feePercentPerSide", request.getFeePercent());
        response.put("slippagePercentPerExecution",
                request.getSlippagePercent());
        response.put("riskPercentPerTrade", request.getRiskPercent());

        response.put("tp1ExitFractionPercent", 50);
        response.put("tp2ExitFractionPercent", 50);

        response.put(
                "assumptions",
                List.of(
                        "Entry at next candle open after signal candle closes",
                        "TP1 closes 50 percent of the initial position",
                        "TP2 closes the remaining position",
                        "Stop loss is prioritized when SL and target occur in same candle",
                        "Fees and slippage are applied to simulated fills",
                        "No leverage or funding fees",
                        "One position at a time",
                        "Maximum drawdown uses mark-to-market equity including unrealized P&L",
                        "Open-position unrealized P&L includes estimated exit slippage and remaining entry and exit fees",
                        "Performance equity curve records equity after each completed trade",
                        "Monthly performance uses trade exit month in Asia/Kolkata timezone",
                        "Long and Short performance are calculated separately",
                        "Historical simulation does not guarantee future profitability"
                )
        );

        response.put("trades", trades);

        return response;
    }

    private void validateRequest(BacktestRequest request) {

        if (request == null) {
            throw new IllegalArgumentException(
                    "Backtest request is required"
            );
        }

        if (request.getSymbol() == null
                || !List.of("BTCUSDT", "ETHUSDT").contains(
                        request.getSymbol().toUpperCase())) {

            throw new IllegalArgumentException(
                    "Supported symbols: BTCUSDT, ETHUSDT"
            );
        }

        if (request.getInterval() == null
                || !List.of("1m", "5m", "15m", "1h").contains(
                        request.getInterval())) {

            throw new IllegalArgumentException(
                    "Supported intervals: 1m, 5m, 15m, 1h"
            );
        }

        if (request.getLimit() < 100 || request.getLimit() > 500) {
            throw new IllegalArgumentException(
                    "Backtest limit must be between 100 and 500"
            );
        }

        if (!Double.isFinite(request.getInitialCapital())
                || request.getInitialCapital() <= 0) {

            throw new IllegalArgumentException(
                    "Initial capital must be positive"
            );
        }

        if (!Double.isFinite(request.getRiskPercent())
                || request.getRiskPercent() <= 0
                || request.getRiskPercent() > 2) {

            throw new IllegalArgumentException(
                    "Risk percent must be greater than 0 and at most 2"
            );
        }

        if (!Double.isFinite(request.getFeePercent())
                || request.getFeePercent() < 0
                || request.getFeePercent() > 1) {

            throw new IllegalArgumentException(
                    "Fee percent must be between 0 and 1"
            );
        }

        if (!Double.isFinite(request.getSlippagePercent())
                || request.getSlippagePercent() < 0
                || request.getSlippagePercent() > 1) {

            throw new IllegalArgumentException(
                    "Slippage percent must be between 0 and 1"
            );
        }
    }

    private double calculateRsi(List<Double> prices, int period) {

        double averageGain = 0;
        double averageLoss = 0;

        for (int i = 1; i <= period; i++) {

            double change = prices.get(i) - prices.get(i - 1);

            if (change > 0) {
                averageGain += change;
            } else {
                averageLoss += Math.abs(change);
            }
        }

        averageGain /= period;
        averageLoss /= period;

        for (int i = period + 1; i < prices.size(); i++) {

            double change = prices.get(i) - prices.get(i - 1);

            averageGain =
                    (averageGain * (period - 1) + Math.max(change, 0))
                            / period;

            averageLoss =
                    (averageLoss * (period - 1) + Math.max(-change, 0))
                            / period;
        }

        if (averageLoss == 0) {
            return averageGain == 0 ? 50 : 100;
        }

        double rs = averageGain / averageLoss;
        return 100 - (100 / (1 + rs));
    }

    private List<Double> ema(List<Double> values, int period) {

        List<Double> result = new ArrayList<>();

        double multiplier = 2.0 / (period + 1);
        double previous = values.get(0);

        result.add(previous);

        for (int i = 1; i < values.size(); i++) {

            double current =
                    (values.get(i) - previous) * multiplier + previous;

            result.add(current);
            previous = current;
        }

        return result;
    }

    private double last(List<Double> values) {
        return values.get(values.size() - 1);
    }

    private double value(List<Object> candle, int index) {
        return Double.parseDouble(candle.get(index).toString());
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private double roundQuantity(double value) {
        return Math.round(value * 100_000_000.0) / 100_000_000.0;
    }

    private static class DrawdownTracker {

        private double peakEquity;
        private double maximumDrawdown;
        private double maximumDrawdownPercent;

        private DrawdownTracker(double initialEquity) {
            this.peakEquity = initialEquity;
            this.maximumDrawdown = 0;
            this.maximumDrawdownPercent = 0;
        }

        private void update(double currentEquity) {

            if (!Double.isFinite(currentEquity)) {
                return;
            }

            peakEquity = Math.max(peakEquity, currentEquity);

            double drawdown = Math.max(0, peakEquity - currentEquity);
            maximumDrawdown = Math.max(maximumDrawdown, drawdown);

            double drawdownPercent = peakEquity <= 0
                    ? 0
                    : drawdown / peakEquity * 100.0;

            maximumDrawdownPercent = Math.max(
                    maximumDrawdownPercent,
                    drawdownPercent
            );
        }
    }

    private static class Signal {

        private final String direction;
        private final double atr;

        private Signal(String direction, double atr) {
            this.direction = direction;
            this.atr = atr;
        }

        private static Signal noTrade() {
            return new Signal("NO_TRADE", 0);
        }
    }

    private static class Regime {

        private final double adx;
        private final double atr;
        private final double volatilityRatio;

        private Regime(double adx, double atr, double volatilityRatio) {
            this.adx = adx;
            this.atr = atr;
            this.volatilityRatio = volatilityRatio;
        }
    }

    private static class Position {

        private final String symbol;
        private final String direction;
        private final double entry;
        private final double stopLoss;
        private final double target1;
        private final double target2;
        private final double initialQuantity;
        private final double riskAmount;

        private double remainingQuantity;
        private double realizedPnl;
        private double exitPrice;
        private double totalExitedQuantity;
        private double totalExitValue;

        private long entryTime;
        private long exitTime;

        private String exitReason = "OPEN";
        private boolean tp1Hit;
        private boolean closed;

        private Position(
                String symbol,
                String direction,
                double entry,
                double stopLoss,
                double target1,
                double target2,
                double quantity,
                double riskAmount) {

            this.symbol = symbol;
            this.direction = direction;
            this.entry = entry;
            this.stopLoss = stopLoss;
            this.target1 = target1;
            this.target2 = target2;
            this.initialQuantity = quantity;
            this.remainingQuantity = quantity;
            this.riskAmount = riskAmount;
        }
    }

    private static class PositionResult {

        private final double realizedPnl;
        private final boolean closed;

        private PositionResult(double realizedPnl, boolean closed) {
            this.realizedPnl = realizedPnl;
            this.closed = closed;
        }
    }
}
