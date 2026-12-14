
package com.tradepilot.dto;

public record PaperOrderRequest(
        String symbol,
        String signal,
        double entry,
        double stopLoss,
        double target1,
        double target2,
        double positionQuantity,
        boolean executionEnabled
) {
}
