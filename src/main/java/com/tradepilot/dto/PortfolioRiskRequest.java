
package com.tradepilot.dto;

import java.util.List;

public record PortfolioRiskRequest(
        double accountBalance,
        double dailyRealizedLoss,
        List<Position> openPositions,
        Position proposedPosition
) {
    public record Position(
            String symbol,
            String side,
            double entry,
            double stopLoss,
            double quantity
    ) {
    }
}
