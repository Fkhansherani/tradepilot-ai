
package com.tradepilot.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class PositionMonitorService {

    private static final Logger log =
            LoggerFactory.getLogger(PositionMonitorService.class);

    private final PaperTradingService paperTradingService;
    private final MarketDataService marketDataService;

    public PositionMonitorService(
            PaperTradingService paperTradingService,
            MarketDataService marketDataService) {

        this.paperTradingService = paperTradingService;
        this.marketDataService = marketDataService;
    }

    @Scheduled(
            fixedDelayString = "${tradepilot.monitor.fixed-delay-ms:5000}"
    )
    public void monitorOpenPositions() {

        List<Map<String, Object>> positions =
                paperTradingService.getOpenPositions();

        if (positions.isEmpty()) {
            return;
        }

        Map<String, Double> priceCache = new HashMap<>();

        for (Map<String, Object> position : positions) {

            try {
                long orderId = Long.parseLong(
                        position.get("orderId").toString()
                );

                String symbol = position.get("symbol")
                        .toString()
                        .toUpperCase();

                double currentPrice = priceCache.computeIfAbsent(
                        symbol,
                        this::fetchCurrentPrice
                );

                Map<String, Object> result =
                        paperTradingService.monitorPosition(
                                orderId,
                                currentPrice
                        );

                log.info(
                        "Position monitor: orderId={}, symbol={}, price={}, status={}",
                        orderId,
                        symbol,
                        currentPrice,
                        result.get("status")
                );

            } catch (Exception exception) {

                log.error(
                        "Unable to monitor paper position {}: {}",
                        position.get("orderId"),
                        exception.getMessage()
                );
            }
        }
    }

    private double fetchCurrentPrice(String symbol) {

        Map<String, String> priceResponse =
                marketDataService.getPrice(symbol);

        double price = Double.parseDouble(
                priceResponse.get("price")
        );

        if (!Double.isFinite(price) || price <= 0) {
            throw new IllegalArgumentException(
                    "Invalid market price received for " + symbol
            );
        }

        return price;
    }
}
