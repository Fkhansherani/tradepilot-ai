
package com.tradepilot.service;

import com.tradepilot.dto.OrchestratorRequest;
import com.tradepilot.dto.PortfolioRiskRequest;
import com.tradepilot.dto.PortfolioRiskRequest.Position;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class TradePilotOrchestratorService {

    private static final List<String> SYMBOLS =
            List.of("BTCUSDT", "ETHUSDT");

    private final MarketDataValidationService validationService;
    private final MarketScannerService scannerService;
    private final MarketRegimeService regimeService;
    private final RiskManagementService riskManagementService;
    private final PortfolioRiskService portfolioRiskService;

    public TradePilotOrchestratorService(
            MarketDataValidationService validationService,
            MarketScannerService scannerService,
            MarketRegimeService regimeService,
            RiskManagementService riskManagementService,
            PortfolioRiskService portfolioRiskService) {

        this.validationService = validationService;
        this.scannerService = scannerService;
        this.regimeService = regimeService;
        this.riskManagementService = riskManagementService;
        this.portfolioRiskService = portfolioRiskService;
    }

    public Map<String, Object> analyze(OrchestratorRequest request) {

        validateRequest(request);

        String interval = request.interval() == null
                || request.interval().isBlank()
                ? "5m"
                : request.interval();

        int limit = request.limit() == null
                ? 100
                : request.limit();

        if (limit < 50 || limit > 500) {
            throw new IllegalArgumentException(
                    "Limit must be between 50 and 500"
            );
        }

        Map<String, Object> response = new LinkedHashMap<>();
        Map<String, Object> pipeline = new LinkedHashMap<>();

        response.put("agent", "TRADEPILOT_MASTER_ORCHESTRATOR");
        response.put("interval", interval);
        response.put("limit", limit);
        response.put("accountBalance", request.accountBalance());
        response.put("accountCurrency", "USDT");
        response.put("mode", "ANALYSIS_ONLY");
        response.put("executionEnabled", false);
        response.put("liveTradingEnabled", false);
        response.put("orderCreated", false);

        // STEP 1: Validate market data for all supported symbols.

        List<Map<String, Object>> validations = new ArrayList<>();
        boolean allDataValid = true;

        for (String symbol : SYMBOLS) {

            Map<String, Object> validation =
                    validationService.validateMarketData(
                            symbol, interval, limit
                    );

            validations.add(validation);

            if (!Boolean.TRUE.equals(validation.get("valid"))) {
                allDataValid = false;
            }
        }

        pipeline.put("marketDataValidation", validations);

        if (!allDataValid) {

            pipeline.put("scanner", "SKIPPED");
            pipeline.put("marketRegime", "SKIPPED");
            pipeline.put("strategy", "SKIPPED");
            pipeline.put("riskManagement", "SKIPPED");
            pipeline.put("portfolioRisk", "SKIPPED");

            response.put("pipeline", pipeline);
            response.put("status", "BLOCKED_INVALID_MARKET_DATA");
            response.put("decision", "NO_TRADE");

            return response;
        }

        // STEP 2: Market scanner.

        Map<String, Object> scanner =
                scannerService.scanMarket(interval, limit);

        pipeline.put("scanner", scanner);

        // STEP 3: Market regime analysis.

        Map<String, Object> regimes =
                regimeService.scanRegimes(interval, limit);

        pipeline.put("marketRegime", regimes);

        // STEP 4: Strategy and individual position risk analysis.

        Map<String, Object> riskAnalysis =
                riskManagementService.evaluateRisk(
                        request.accountBalance(),
                        request.riskPercent(),
                        interval,
                        limit
                );

        pipeline.put("riskManagement", riskAnalysis);

        // STEP 5: Portfolio risk evaluation for approved candidates.

        Object rawResults = riskAnalysis.get("results");

        if (!(rawResults instanceof List<?> riskResults)) {
            throw new IllegalArgumentException(
                    "Risk analysis results are unavailable"
            );
        }

        List<Map<String, Object>> portfolioEvaluations =
                new ArrayList<>();

        List<Position> openPositions =
                request.openPositions() == null
                        ? List.of()
                        : request.openPositions();

        for (Object item : riskResults) {

            if (!(item instanceof Map<?, ?> riskResult)) {
                continue;
            }

            Map<String, Object> candidate =
                    new LinkedHashMap<>();

            riskResult.forEach((key, value) ->
                    candidate.put(String.valueOf(key), value)
            );

            if (!"RISK_APPROVED".equals(
                    candidate.get("riskDecision"))) {

                candidate.put(
                        "portfolioDecision",
                        "NOT_EVALUATED"
                );

                candidate.put("orderCreated", false);
                portfolioEvaluations.add(candidate);
                continue;
            }

            String symbol = String.valueOf(candidate.get("symbol"));
            String side = String.valueOf(candidate.get("signal"));

            double entry = number(candidate, "entry");
            double stopLoss = number(candidate, "stopLoss");
            double quantity = number(candidate, "positionQuantity");

            Position proposedPosition = new Position(
                    symbol,
                    side,
                    entry,
                    stopLoss,
                    quantity
            );

            PortfolioRiskRequest portfolioRequest =
                    new PortfolioRiskRequest(
                            request.accountBalance(),
                            request.dailyRealizedLoss(),
                            openPositions,
                            proposedPosition
                    );

            Map<String, Object> portfolioResult =
                    portfolioRiskService.evaluatePortfolio(
                            portfolioRequest
                    );

            candidate.put(
                    "portfolioEvaluation",
                    portfolioResult
            );

            candidate.put(
                    "portfolioDecision",
                    portfolioResult.get("decision")
            );

            candidate.put("orderCreated", false);

            portfolioEvaluations.add(candidate);
        }

        pipeline.put("portfolioRisk", portfolioEvaluations);

        boolean hasPortfolioApproval =
                portfolioEvaluations.stream().anyMatch(
                        item -> "PORTFOLIO_APPROVED".equals(
                                item.get("portfolioDecision")
                        )
                );

        response.put("pipeline", pipeline);

        response.put(
                "status",
                "ANALYSIS_COMPLETED"
        );

        response.put(
                "decision",
                hasPortfolioApproval
                        ? "PAPER_CANDIDATE_APPROVED"
                        : "NO_APPROVED_CANDIDATE"
        );

        response.put(
                "message",
                hasPortfolioApproval
                        ? "A candidate passed individual and portfolio risk checks. No order was created."
                        : "No candidate passed all required checks."
        );

        return response;
    }

    private void validateRequest(OrchestratorRequest request) {

        if (request == null) {
            throw new IllegalArgumentException(
                    "Request is required"
            );
        }

        if (!Double.isFinite(request.accountBalance())
                || request.accountBalance() <= 0) {
            throw new IllegalArgumentException(
                    "Account balance must be greater than zero"
            );
        }

        if (!Double.isFinite(request.riskPercent())
                || request.riskPercent() <= 0
                || request.riskPercent() > 2.0) {
            throw new IllegalArgumentException(
                    "Risk percent must be greater than 0 and at most 2%"
            );
        }

        if (!Double.isFinite(request.dailyRealizedLoss())
                || request.dailyRealizedLoss() < 0) {
            throw new IllegalArgumentException(
                    "Daily realized loss cannot be negative or invalid"
            );
        }
    }

    private double number(Map<String, Object> data, String key) {

        Object value = data.get(key);

        if (value == null) {
            throw new IllegalArgumentException(
                    "Missing risk result field: " + key
            );
        }

        double number = Double.parseDouble(value.toString());

        if (!Double.isFinite(number)) {
            throw new IllegalArgumentException(
                    "Invalid numeric risk result: " + key
            );
        }

        return number;
    }
}
