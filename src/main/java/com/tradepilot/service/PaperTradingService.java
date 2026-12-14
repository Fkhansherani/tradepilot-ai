
package com.tradepilot.service;

import com.tradepilot.dto.PaperOrderRequest;
import com.tradepilot.dto.PortfolioRiskRequest;
import com.tradepilot.dto.PortfolioRiskRequest.Position;
import com.tradepilot.entity.PaperTrade;
import com.tradepilot.repository.PaperTradeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class PaperTradingService {

    private static final double VIRTUAL_ACCOUNT_BALANCE = 1000.0;

    private static final ZoneId ACCOUNT_TIME_ZONE =
            ZoneId.of("Asia/Kolkata");

    private final PaperTradeRepository repository;
    private final PortfolioRiskService portfolioRiskService;

    public PaperTradingService(
            PaperTradeRepository repository,
            PortfolioRiskService portfolioRiskService) {
        this.repository = repository;
        this.portfolioRiskService = portfolioRiskService;
    }

    @Transactional
    public synchronized Map<String, Object> createOrder(
            PaperOrderRequest request) {

        validateRequest(request);

        String symbol = request.symbol().trim().toUpperCase();
        String side = request.signal().trim().toUpperCase();

        List<PaperTrade> openTrades =
                repository.findByStatusOrderByIdAsc("OPEN");

        List<Position> openPositions = new ArrayList<>();

        for (PaperTrade trade : openTrades) {
            openPositions.add(new Position(
                    trade.getSymbol(),
                    trade.getSide(),
                    trade.getEntry(),
                    trade.getStopLoss(),
                    trade.getQuantity()
            ));
        }

        double dailyRealizedLoss = calculateTodayRealizedLoss();

        Position proposedPosition = new Position(
                symbol,
                side,
                request.entry(),
                request.stopLoss(),
                request.positionQuantity()
        );

        PortfolioRiskRequest riskRequest = new PortfolioRiskRequest(
                VIRTUAL_ACCOUNT_BALANCE,
                dailyRealizedLoss,
                openPositions,
                proposedPosition
        );

        Map<String, Object> riskEvaluation =
                portfolioRiskService.evaluatePortfolio(riskRequest);

        String decision = String.valueOf(
                riskEvaluation.get("decision")
        );

        if (!"PORTFOLIO_APPROVED".equals(decision)) {
            throw new IllegalArgumentException(
                    "Portfolio risk rejected paper order. Details: "
                            + riskEvaluation.get("errors")
            );
        }

        PaperTrade trade = new PaperTrade();

        trade.setSymbol(symbol);
        trade.setSide(side);
        trade.setEntry(request.entry());
        trade.setStopLoss(request.stopLoss());
        trade.setTarget1(request.target1());
        trade.setTarget2(request.target2());
        trade.setQuantity(request.positionQuantity());
        trade.setStatus("OPEN");
        trade.setMode("PAPER_TRADING");
        trade.setExecutionEnabled(false);
        trade.setCreatedAt(Instant.now());

        PaperTrade saved = repository.save(trade);

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("agent", "TRADEPILOT_PAPER_EXECUTION_AGENT");
        response.put("orderId", saved.getId());
        response.put("symbol", saved.getSymbol());
        response.put("side", saved.getSide());
        response.put("entry", saved.getEntry());
        response.put("stopLoss", saved.getStopLoss());
        response.put("target1", saved.getTarget1());
        response.put("target2", saved.getTarget2());
        response.put("quantity", saved.getQuantity());
        response.put("status", "PAPER_ORDER_OPEN");
        response.put("mode", saved.getMode());
        response.put("riskDecision", "PORTFOLIO_APPROVED");
        response.put("portfolioRiskEvaluation", riskEvaluation);
        response.put("virtualAccountBalance", VIRTUAL_ACCOUNT_BALANCE);
        response.put("executionEnabled", false);
        response.put("createdAt", saved.getCreatedAt().toString());

        return response;
    }

    private double calculateTodayRealizedLoss() {

        LocalDate today = LocalDate.now(ACCOUNT_TIME_ZONE);

        List<PaperTrade> closedTrades =
                repository.findByStatusOrderByIdAsc("CLOSED");

        double grossLoss = 0.0;

        for (PaperTrade trade : closedTrades) {

            if (trade.getClosedAt() == null
                    || trade.getPnl() == null) {
                continue;
            }

            LocalDate closedDate = trade.getClosedAt()
                    .atZone(ACCOUNT_TIME_ZONE)
                    .toLocalDate();

            if (today.equals(closedDate) && trade.getPnl() < 0) {
                grossLoss += Math.abs(trade.getPnl());
            }
        }

        return grossLoss;
    }

    @Transactional
    public synchronized Map<String, Object> monitorPosition(
            long orderId,
            double currentPrice) {

        if (!Double.isFinite(currentPrice) || currentPrice <= 0) {
            throw new IllegalArgumentException(
                    "Current price must be positive and finite"
            );
        }

        PaperTrade trade = repository.findById(orderId)
                .filter(item -> "OPEN".equals(item.getStatus()))
                .orElseThrow(() -> new IllegalArgumentException(
                        "Open paper position not found: " + orderId
                ));

        String closeReason = null;

        if ("LONG".equals(trade.getSide())) {

            if (currentPrice <= trade.getStopLoss()) {
                closeReason = "STOP_LOSS";
            } else if (currentPrice >= trade.getTarget2()) {
                closeReason = "TARGET_2";
            } else if (currentPrice >= trade.getTarget1()) {
                closeReason = "TARGET_1";
            }

        } else {

            if (currentPrice >= trade.getStopLoss()) {
                closeReason = "STOP_LOSS";
            } else if (currentPrice <= trade.getTarget2()) {
                closeReason = "TARGET_2";
            } else if (currentPrice <= trade.getTarget1()) {
                closeReason = "TARGET_1";
            }
        }

        if (closeReason == null) {
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("orderId", orderId);
            response.put("symbol", trade.getSymbol());
            response.put("status", "PAPER_ORDER_OPEN");
            response.put("currentPrice", currentPrice);
            response.put("unrealizedPnl", round(
                    calculatePnl(trade, currentPrice)
            ));
            response.put("executionEnabled", false);
            return response;
        }

        return closePosition(trade, currentPrice, closeReason);
    }

    private Map<String, Object> closePosition(
            PaperTrade trade,
            double exitPrice,
            String closeReason) {

        double pnl = calculatePnl(trade, exitPrice);

        trade.setExitPrice(exitPrice);
        trade.setPnl(round(pnl));
        trade.setCloseReason(closeReason);
        trade.setStatus("CLOSED");
        trade.setClosedAt(Instant.now());

        repository.save(trade);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("agent", "TRADEPILOT_PAPER_EXECUTION_AGENT");
        response.put("orderId", trade.getId());
        response.put("symbol", trade.getSymbol());
        response.put("status", "PAPER_ORDER_CLOSED");
        response.put("closeReason", closeReason);
        response.put("exitPrice", exitPrice);
        response.put("realizedPnl", round(pnl));
        response.put("executionEnabled", false);

        return response;
    }

    @Transactional(readOnly = true)
    public synchronized List<Map<String, Object>> getOpenPositions() {

        List<PaperTrade> trades =
                repository.findByStatusOrderByIdAsc("OPEN");

        List<Map<String, Object>> result = new ArrayList<>();

        for (PaperTrade trade : trades) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("orderId", trade.getId());
            item.put("symbol", trade.getSymbol());
            item.put("side", trade.getSide());
            item.put("entry", trade.getEntry());
            item.put("stopLoss", trade.getStopLoss());
            item.put("target1", trade.getTarget1());
            item.put("target2", trade.getTarget2());
            item.put("quantity", trade.getQuantity());
            item.put("status", "PAPER_ORDER_OPEN");

            result.add(item);
        }

        return result;
    }

    @Transactional(readOnly = true)
    public synchronized List<Map<String, Object>> getTradeHistory() {

        List<PaperTrade> trades =
                repository.findByStatusOrderByIdAsc("CLOSED");

        List<Map<String, Object>> result = new ArrayList<>();

        for (PaperTrade trade : trades) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("orderId", trade.getId());
            item.put("symbol", trade.getSymbol());
            item.put("side", trade.getSide());
            item.put("entry", trade.getEntry());
            item.put("exit", trade.getExitPrice());
            item.put("quantity", trade.getQuantity());
            item.put("pnl", trade.getPnl());
            item.put("closeReason", trade.getCloseReason());
            item.put("status", "PAPER_ORDER_CLOSED");
            item.put("closedAt",
                    trade.getClosedAt() == null
                            ? null
                            : trade.getClosedAt().toString());

            result.add(item);
        }

        return result;
    }

    private void validateRequest(PaperOrderRequest request) {

        if (request == null) {
            throw new IllegalArgumentException(
                    "Paper order request is required"
            );
        }

        if (request.symbol() == null || request.symbol().isBlank()) {
            throw new IllegalArgumentException("Symbol is required");
        }

        if (request.executionEnabled()) {
            throw new IllegalArgumentException(
                    "Live execution is disabled"
            );
        }

        String side = request.signal() == null
                ? ""
                : request.signal().trim().toUpperCase();

        if (!"LONG".equals(side) && !"SHORT".equals(side)) {
            throw new IllegalArgumentException(
                    "Signal must be LONG or SHORT"
            );
        }

        if (!Double.isFinite(request.entry())
                || !Double.isFinite(request.stopLoss())
                || !Double.isFinite(request.target1())
                || !Double.isFinite(request.target2())
                || !Double.isFinite(request.positionQuantity())
                || request.entry() <= 0
                || request.stopLoss() <= 0
                || request.target1() <= 0
                || request.target2() <= 0
                || request.positionQuantity() <= 0) {

            throw new IllegalArgumentException(
                    "Prices and quantity must be positive and finite"
            );
        }

        if ("LONG".equals(side)) {
            if (!(request.stopLoss() < request.entry()
                    && request.target1() > request.entry()
                    && request.target2() > request.target1())) {
                throw new IllegalArgumentException(
                        "Invalid LONG price structure"
                );
            }
        } else {
            if (!(request.stopLoss() > request.entry()
                    && request.target1() < request.entry()
                    && request.target2() < request.target1())) {
                throw new IllegalArgumentException(
                        "Invalid SHORT price structure"
                );
            }
        }
    }

    private double calculatePnl(
            PaperTrade trade,
            double currentPrice) {

        double difference = "LONG".equals(trade.getSide())
                ? currentPrice - trade.getEntry()
                : trade.getEntry() - currentPrice;

        return difference * trade.getQuantity();
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
