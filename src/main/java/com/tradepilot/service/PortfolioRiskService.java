
package com.tradepilot.service;

import com.tradepilot.dto.PortfolioRiskRequest;
import com.tradepilot.dto.PortfolioRiskRequest.Position;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class PortfolioRiskService {

    private static final int MAX_OPEN_POSITIONS = 3;
    private static final double MAX_PORTFOLIO_RISK_PERCENT = 3.0;
    private static final double MAX_DAILY_LOSS_PERCENT = 3.0;
    private static final double MAX_EXPOSURE_MULTIPLIER = 1.0;

    public Map<String, Object> evaluatePortfolio(
            PortfolioRiskRequest request) {

        if (request == null) {
            throw new IllegalArgumentException("Request is required");
        }

        double balance = request.accountBalance();
        double dailyLoss = request.dailyRealizedLoss();

        if (!Double.isFinite(balance) || balance <= 0) {
            throw new IllegalArgumentException(
                    "Account balance must be greater than zero"
            );
        }

        if (!Double.isFinite(dailyLoss) || dailyLoss < 0) {
            throw new IllegalArgumentException(
                    "Daily realized loss cannot be negative or invalid"
            );
        }

        List<Position> openPositions = request.openPositions() == null
                ? List.of()
                : request.openPositions();

        List<String> errors = new ArrayList<>();
        Set<String> symbols = new HashSet<>();

        double totalOpenRisk = 0.0;
        double totalExposure = 0.0;

        for (Position position : openPositions) {
            validatePosition(position);

            String symbol = normalizeSymbol(position.symbol());

            if (!symbols.add(symbol)) {
                errors.add("Duplicate open position: " + symbol);
            }

            totalOpenRisk += calculateRisk(position);
            totalExposure += calculateExposure(position);
        }

        Position proposed = request.proposedPosition();

        if (proposed != null) {
            validatePosition(proposed);

            String symbol = normalizeSymbol(proposed.symbol());

            if (!symbols.add(symbol)) {
                errors.add("Duplicate symbol is not allowed: " + symbol);
            }

            totalOpenRisk += calculateRisk(proposed);
            totalExposure += calculateExposure(proposed);
        }

        int totalPositions = openPositions.size()
                + (proposed == null ? 0 : 1);

        double portfolioRiskLimit =
                balance * MAX_PORTFOLIO_RISK_PERCENT / 100.0;

        double dailyLossLimit =
                balance * MAX_DAILY_LOSS_PERCENT / 100.0;

        double maximumExposure =
                balance * MAX_EXPOSURE_MULTIPLIER;

        if (totalPositions > MAX_OPEN_POSITIONS) {
            errors.add("Maximum open position limit exceeded");
        }

        if (totalOpenRisk > portfolioRiskLimit + 0.00000001) {
            errors.add("Total portfolio risk exceeds the 3% limit");
        }

        if (totalExposure > maximumExposure + 0.00000001) {
            errors.add("Total notional exposure exceeds account balance");
        }

        if (dailyLoss >= dailyLossLimit) {
            errors.add("Daily loss limit reached; new positions are blocked");
        } else if (dailyLoss + totalOpenRisk
                > dailyLossLimit + 0.00000001) {
            errors.add("Daily loss budget would be exceeded");
        }

        boolean approved = errors.isEmpty();

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("agent", "TRADEPILOT_PORTFOLIO_RISK_AGENT");
        response.put("accountBalance", round(balance));
        response.put("dailyRealizedLoss", round(dailyLoss));
        response.put("dailyLossLimit", round(dailyLossLimit));
        response.put("maximumOpenPositions", MAX_OPEN_POSITIONS);
        response.put("totalPositionsIncludingProposal", totalPositions);
        response.put("totalOpenRisk", round(totalOpenRisk));
        response.put("portfolioRiskLimit", round(portfolioRiskLimit));
        response.put("portfolioRiskPercent",
                round(totalOpenRisk / balance * 100.0));
        response.put("totalNotionalExposure", round(totalExposure));
        response.put("maximumNotionalExposure", round(maximumExposure));
        response.put("exposurePercent",
                round(totalExposure / balance * 100.0));
        response.put("proposedPositionPresent", proposed != null);

        response.put("decision",
                approved
                        ? (proposed == null
                            ? "NO_CANDIDATE"
                            : "PORTFOLIO_APPROVED")
                        : "PORTFOLIO_REJECTED");

        response.put("reason",
                approved
                        ? "Portfolio is within configured risk limits"
                        : "One or more portfolio risk limits were breached");

        response.put("errors", errors);
        response.put("mode", "PAPER_PORTFOLIO_RISK_ANALYSIS");
        response.put("executionEnabled", false);

        return response;
    }

    private void validatePosition(Position position) {

        if (position == null) {
            throw new IllegalArgumentException(
                    "Position cannot be null"
            );
        }

        if (position.symbol() == null || position.symbol().isBlank()) {
            throw new IllegalArgumentException("Position symbol is required");
        }

        if (!Double.isFinite(position.entry())
                || !Double.isFinite(position.stopLoss())
                || !Double.isFinite(position.quantity())
                || position.entry() <= 0
                || position.stopLoss() <= 0
                || position.quantity() <= 0) {
            throw new IllegalArgumentException(
                    "Position prices and quantity must be positive and finite"
            );
        }

        String side = position.side() == null
                ? ""
                : position.side().trim().toUpperCase();

        if ("LONG".equals(side)) {
            if (position.stopLoss() >= position.entry()) {
                throw new IllegalArgumentException(
                        "LONG stop-loss must be below entry"
                );
            }
        } else if ("SHORT".equals(side)) {
            if (position.stopLoss() <= position.entry()) {
                throw new IllegalArgumentException(
                        "SHORT stop-loss must be above entry"
                );
            }
        } else {
            throw new IllegalArgumentException(
                    "Position side must be LONG or SHORT"
            );
        }
    }

    private double calculateRisk(Position position) {
        return Math.abs(position.entry() - position.stopLoss())
                * position.quantity();
    }

    private double calculateExposure(Position position) {
        return position.entry() * position.quantity();
    }

    private String normalizeSymbol(String symbol) {
        return symbol.trim().toUpperCase();
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
