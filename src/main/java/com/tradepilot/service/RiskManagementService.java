
package com.tradepilot.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class RiskManagementService {

    private static final double MAX_RISK_PERCENT = 2.0;
    private static final double MAX_NOTIONAL_MULTIPLIER = 1.0;
    private static final double MIN_TARGET2_RISK_REWARD = 1.5;

    private final StrategyService strategyService;

    public RiskManagementService(StrategyService strategyService) {
        this.strategyService = strategyService;
    }

    public Map<String, Object> evaluateRisk(
            double accountBalance,
            double riskPercent,
            String interval,
            int limit) {

        if (!Double.isFinite(accountBalance) || accountBalance <= 0) {
            throw new IllegalArgumentException(
                    "Account balance must be greater than zero"
            );
        }

        if (!Double.isFinite(riskPercent)
                || riskPercent <= 0
                || riskPercent > MAX_RISK_PERCENT) {
            throw new IllegalArgumentException(
                    "Risk percent must be greater than 0 and at most 2%"
            );
        }

        Map<String, Object> strategyResponse =
                strategyService.analyzeStrategies(interval, limit);

        Object rawResults = strategyResponse.get("results");

        if (!(rawResults instanceof List<?> strategyResults)) {
            throw new IllegalArgumentException(
                    "Strategy results are unavailable"
            );
        }

        List<Map<String, Object>> evaluations = new ArrayList<>();

        for (Object item : strategyResults) {
            if (item instanceof Map<?, ?> strategy) {
                evaluations.add(evaluateOne(
                        strategy, accountBalance, riskPercent
                ));
            }
        }

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("agent", "TRADEPILOT_RISK_MANAGEMENT_AGENT");
        response.put("interval", interval);
        response.put("accountBalance", round(accountBalance));
        response.put("accountCurrency", "USDT");
        response.put("riskPercent", riskPercent);
        response.put("maximumAllowedRiskPercent", MAX_RISK_PERCENT);
        response.put("maximumNotionalMultiplier",
                MAX_NOTIONAL_MULTIPLIER);
        response.put("symbolsEvaluated", evaluations.size());
        response.put("mode", "PAPER_RISK_ANALYSIS");
        response.put("executionEnabled", false);
        response.put("results", evaluations);

        return response;
    }

    private Map<String, Object> evaluateOne(
            Map<?, ?> strategy,
            double accountBalance,
            double riskPercent) {

        Map<String, Object> result = new LinkedHashMap<>();

        String symbol = value(strategy, "symbol");
        String signal = value(strategy, "signal");

        result.put("symbol", symbol);
        result.put("signal", signal);

        if (!"LONG".equals(signal) && !"SHORT".equals(signal)) {
            result.put("riskDecision", "NOT_APPLICABLE");
            result.put("reason", "Strategy did not generate a trade candidate");
            result.put("positionQuantity", 0);
            result.put("positionNotional", 0);
            result.put("estimatedLossAtStop", 0);
            result.put("executionEnabled", false);
            return result;
        }

        double entry = number(strategy, "entry");
        double stopLoss = number(strategy, "stopLoss");
        double target1 = number(strategy, "target1");
        double target2 = number(strategy, "target2");

        if (!validPriceStructure(
                signal, entry, stopLoss, target1, target2)) {

            return reject(
                    result,
                    "Invalid entry, stop-loss or target price structure"
            );
        }

        double stopDistance = Math.abs(entry - stopLoss);

        double riskAmount = accountBalance * riskPercent / 100.0;

        double rawQuantity = riskAmount / stopDistance;

        double maximumNotional =
                accountBalance * MAX_NOTIONAL_MULTIPLIER;

        double maximumQuantity = maximumNotional / entry;

        double quantity = Math.min(rawQuantity, maximumQuantity);

        double positionNotional = quantity * entry;
        double estimatedLoss = quantity * stopDistance;

        double actualRiskPercent =
                (estimatedLoss / accountBalance) * 100.0;

        double target1Reward = Math.abs(target1 - entry);
        double target2Reward = Math.abs(target2 - entry);

        double target1RR = target1Reward / stopDistance;
        double target2RR = target2Reward / stopDistance;

        if (!Double.isFinite(quantity)
                || quantity <= 0
                || !Double.isFinite(positionNotional)
                || !Double.isFinite(estimatedLoss)) {

            return reject(result, "Unable to calculate a valid position size");
        }

        if (target2RR < MIN_TARGET2_RISK_REWARD) {
            return reject(
                    result,
                    "Target 2 risk/reward is below the minimum requirement"
            );
        }

        if (estimatedLoss > riskAmount + 0.00000001) {
            return reject(
                    result,
                    "Calculated loss exceeds the permitted risk amount"
            );
        }

        result.put("riskDecision", "RISK_APPROVED");
        result.put("reason",
                "Position size is within the configured risk limits");

        result.put("entry", round(entry));
        result.put("stopLoss", round(stopLoss));
        result.put("target1", round(target1));
        result.put("target2", round(target2));

        result.put("riskAmount", round(riskAmount));
        result.put("maximumAllowedRisk", round(riskAmount));
        result.put("estimatedLossAtStop", round(estimatedLoss));
        result.put("actualRiskPercent", round(actualRiskPercent));

        result.put("positionQuantity", roundQuantity(quantity));
        result.put("positionNotional", round(positionNotional));
        result.put("target1RiskReward", round(target1RR));
        result.put("target2RiskReward", round(target2RR));

        result.put("leverage", 1);
        result.put("leverageAssumption", "NO_LEVERAGE");
        result.put("executionEnabled", false);

        return result;
    }

    private boolean validPriceStructure(
            String signal,
            double entry,
            double stopLoss,
            double target1,
            double target2) {

        if (!Double.isFinite(entry)
                || !Double.isFinite(stopLoss)
                || !Double.isFinite(target1)
                || !Double.isFinite(target2)
                || entry <= 0
                || stopLoss <= 0
                || target1 <= 0
                || target2 <= 0) {
            return false;
        }

        if ("LONG".equals(signal)) {
            return stopLoss < entry
                    && target1 > entry
                    && target2 > target1;
        }

        if ("SHORT".equals(signal)) {
            return stopLoss > entry
                    && target1 < entry
                    && target2 < target1;
        }

        return false;
    }

    private Map<String, Object> reject(
            Map<String, Object> result, String reason) {

        result.put("riskDecision", "RISK_REJECTED");
        result.put("reason", reason);
        result.put("positionQuantity", 0);
        result.put("positionNotional", 0);
        result.put("estimatedLossAtStop", 0);
        result.put("executionEnabled", false);

        return result;
    }

    private String value(Map<?, ?> data, String key) {
        Object value = data.get(key);

        return value == null ? "UNKNOWN" : value.toString();
    }

    private double number(Map<?, ?> data, String key) {
        Object value = data.get(key);

        if (value == null) {
            throw new IllegalArgumentException(
                    "Missing strategy field: " + key
            );
        }

        return Double.parseDouble(value.toString());
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private double roundQuantity(double value) {
        return Math.round(value * 100_000_000.0) / 100_000_000.0;
    }
}
