
package com.tradepilot.service;

import com.tradepilot.entity.PaperTrade;
import com.tradepilot.repository.PaperTradeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class PaperTradingLearningService {

    private static final int MINIMUM_SAMPLE_SIZE = 20;

    private final PaperTradeRepository repository;

    public PaperTradingLearningService(PaperTradeRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> evaluateHistoricalPerformance() {

        List<PaperTrade> trades =
                repository.findByStatusOrderByIdAsc("CLOSED");

        Map<String, GroupStats> symbolSideGroups =
                new LinkedHashMap<>();

        Map<String, GroupStats> closeReasonGroups =
                new LinkedHashMap<>();

        int wins = 0;
        int losses = 0;
        int breakeven = 0;
        double totalPnl = 0.0;

        for (PaperTrade trade : trades) {

            double pnl = trade.getPnl() == null
                    ? 0.0
                    : trade.getPnl();

            totalPnl += pnl;

            if (pnl > 0) {
                wins++;
            } else if (pnl < 0) {
                losses++;
            } else {
                breakeven++;
            }

            String symbolSideKey =
                    trade.getSymbol() + "_" + trade.getSide();

            String closeReasonKey = trade.getCloseReason() == null
                    ? "UNKNOWN"
                    : trade.getCloseReason();

            symbolSideGroups
                    .computeIfAbsent(symbolSideKey, key -> new GroupStats())
                    .add(pnl);

            closeReasonGroups
                    .computeIfAbsent(closeReasonKey, key -> new GroupStats())
                    .add(pnl);
        }

        int totalTrades = trades.size();

        double winRate = totalTrades == 0
                ? 0.0
                : (wins * 100.0) / totalTrades;

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("agent", "TRADEPILOT_STRATEGY_LEARNING_AGENT");
        response.put("mode", "HISTORICAL_EVALUATION_ONLY");
        response.put("executionEnabled", false);
        response.put("strategyModificationEnabled", false);

        response.put("totalTradesEvaluated", totalTrades);
        response.put("winningTrades", wins);
        response.put("losingTrades", losses);
        response.put("breakevenTrades", breakeven);
        response.put("winRatePercent", round(winRate));
        response.put("totalRealizedPnl", round(totalPnl));

        response.put("minimumSampleSizeRequired", MINIMUM_SAMPLE_SIZE);

        response.put("evaluationStatus",
                totalTrades < MINIMUM_SAMPLE_SIZE
                        ? "INSUFFICIENT_DATA"
                        : "HISTORICAL_EVALUATION_COMPLETE");

        response.put("performanceBySymbolAndSide",
                convertGroups(symbolSideGroups));

        response.put("performanceByCloseReason",
                convertGroups(closeReasonGroups));

        response.put("recommendations",
                buildRecommendations(totalTrades, winRate, totalPnl));

        response.put("limitations", List.of(
                "Historical paper trades only",
                "Indicator snapshots are not currently stored",
                "No statistical significance or profitability guarantee",
                "No automatic strategy modification",
                "No live order execution"
        ));

        return response;
    }

    private Map<String, Object> convertGroups(
            Map<String, GroupStats> groups) {

        Map<String, Object> result = new LinkedHashMap<>();

        for (Map.Entry<String, GroupStats> entry : groups.entrySet()) {

            GroupStats stats = entry.getValue();

            Map<String, Object> details = new LinkedHashMap<>();

            details.put("totalTrades", stats.totalTrades);
            details.put("winningTrades", stats.winningTrades);
            details.put("losingTrades", stats.losingTrades);
            details.put("breakevenTrades", stats.breakevenTrades);

            double winRate = stats.totalTrades == 0
                    ? 0.0
                    : (stats.winningTrades * 100.0)
                    / stats.totalTrades;

            double averagePnl = stats.totalTrades == 0
                    ? 0.0
                    : stats.totalPnl / stats.totalTrades;

            details.put("winRatePercent", round(winRate));
            details.put("totalPnl", round(stats.totalPnl));
            details.put("averagePnl", round(averagePnl));

            details.put("sampleStatus",
                    stats.totalTrades < MINIMUM_SAMPLE_SIZE
                            ? "INSUFFICIENT_DATA"
                            : "SAMPLE_AVAILABLE");

            result.put(entry.getKey(), details);
        }

        return result;
    }

    private List<String> buildRecommendations(
            int totalTrades,
            double winRate,
            double totalPnl) {

        List<String> recommendations = new ArrayList<>();

        if (totalTrades < MINIMUM_SAMPLE_SIZE) {
            recommendations.add(
                    "Collect at least 20 closed paper trades before evaluating strategy performance."
            );
        } else {
            recommendations.add(
                    "Review performance across different market conditions before accepting a strategy."
            );
        }

        if (totalTrades > 0 && totalPnl < 0) {
            recommendations.add(
                    "Historical realized P&L is negative. Review risk controls and entry quality."
            );
        }

        if (totalTrades > 0 && winRate < 40.0) {
            recommendations.add(
                    "Historical win rate is below 40 percent. Investigate losing setups."
            );
        }

        if (totalTrades > 0 && totalPnl > 0 && winRate >= 50.0) {
            recommendations.add(
                    "Historical results are positive so far. Continue paper testing before drawing conclusions."
            );
        }

        if (totalTrades == 0) {
            recommendations.add(
                    "No closed trades are available. Keep collecting paper-trading results."
            );
        }

        recommendations.add(
                "These are review suggestions only. No strategy parameters were changed."
        );

        return recommendations;
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private static class GroupStats {

        private int totalTrades;
        private int winningTrades;
        private int losingTrades;
        private int breakevenTrades;
        private double totalPnl;

        private void add(double pnl) {

            totalTrades++;
            totalPnl += pnl;

            if (pnl > 0) {
                winningTrades++;
            } else if (pnl < 0) {
                losingTrades++;
            } else {
                breakevenTrades++;
            }
        }
    }
}
