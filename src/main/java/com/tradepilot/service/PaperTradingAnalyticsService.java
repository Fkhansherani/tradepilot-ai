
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
public class PaperTradingAnalyticsService {

    private final PaperTradeRepository repository;

    public PaperTradingAnalyticsService(PaperTradeRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getPerformanceAnalytics() {

        List<PaperTrade> trades =
                repository.findByStatusOrderByIdAsc("CLOSED");

        int totalTrades = trades.size();
        int winningTrades = 0;
        int losingTrades = 0;
        int breakevenTrades = 0;

        double grossProfit = 0.0;
        double grossLoss = 0.0;
        double totalPnl = 0.0;

        double totalWinningPnl = 0.0;
        double totalLosingPnl = 0.0;

        double cumulativePnl = 0.0;
        double peakPnl = 0.0;
        double maxDrawdown = 0.0;

        List<Map<String, Object>> tradeDetails = new ArrayList<>();

        for (PaperTrade trade : trades) {

            double pnl = trade.getPnl() == null
                    ? 0.0
                    : trade.getPnl();

            totalPnl += pnl;
            cumulativePnl += pnl;

            if (pnl > 0) {
                winningTrades++;
                grossProfit += pnl;
                totalWinningPnl += pnl;

            } else if (pnl < 0) {
                losingTrades++;
                grossLoss += Math.abs(pnl);
                totalLosingPnl += pnl;

            } else {
                breakevenTrades++;
            }

            peakPnl = Math.max(peakPnl, cumulativePnl);

            double currentDrawdown = peakPnl - cumulativePnl;
            maxDrawdown = Math.max(maxDrawdown, currentDrawdown);

            Map<String, Object> detail = new LinkedHashMap<>();
            detail.put("orderId", trade.getId());
            detail.put("symbol", trade.getSymbol());
            detail.put("side", trade.getSide());
            detail.put("entry", trade.getEntry());
            detail.put("exit", trade.getExitPrice());
            detail.put("pnl", round(pnl));
            detail.put("closeReason", trade.getCloseReason());

            tradeDetails.add(detail);
        }

        double winRate = totalTrades == 0
                ? 0.0
                : (winningTrades * 100.0) / totalTrades;

        double averageProfit = winningTrades == 0
                ? 0.0
                : totalWinningPnl / winningTrades;

        double averageLoss = losingTrades == 0
                ? 0.0
                : totalLosingPnl / losingTrades;

        Double profitFactor = null;
        String profitFactorStatus;

        if (grossLoss > 0) {
            profitFactor = grossProfit / grossLoss;
            profitFactorStatus = "CALCULATED";

        } else if (grossProfit > 0) {
            profitFactorStatus = "NO_LOSSES";

        } else {
            profitFactorStatus = "NO_PROFIT_OR_LOSS";
        }

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("agent", "TRADEPILOT_PAPER_ANALYTICS_AGENT");
        response.put("mode", "ANALYSIS_ONLY");
        response.put("executionEnabled", false);

        response.put("totalTrades", totalTrades);
        response.put("winningTrades", winningTrades);
        response.put("losingTrades", losingTrades);
        response.put("breakevenTrades", breakevenTrades);

        response.put("winRatePercent", round(winRate));

        response.put("totalRealizedPnl", round(totalPnl));
        response.put("grossProfit", round(grossProfit));
        response.put("grossLoss", round(grossLoss));

        response.put("averageProfit", round(averageProfit));
        response.put("averageLoss", round(averageLoss));

        response.put("profitFactor", profitFactor == null
                ? null
                : round(profitFactor));

        response.put("profitFactorStatus", profitFactorStatus);

        response.put("maximumDrawdown", round(maxDrawdown));

        response.put("drawdownCalculation",
                "Maximum peak-to-trough decline in cumulative realized P&L");

        response.put("trades", tradeDetails);

        return response;
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
