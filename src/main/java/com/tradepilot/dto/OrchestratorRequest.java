
package com.tradepilot.dto;

import java.util.List;

public record OrchestratorRequest(
        double accountBalance,
        double riskPercent,
        double dailyRealizedLoss,
        List<PortfolioRiskRequest.Position> openPositions,
        String interval,
        Integer limit
) {
}
