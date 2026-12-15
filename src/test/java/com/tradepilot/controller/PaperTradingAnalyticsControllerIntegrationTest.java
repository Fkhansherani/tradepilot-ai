package com.tradepilot.controller;

import com.tradepilot.service.PaperTradingAnalyticsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PaperTradingAnalyticsController.class)
class PaperTradingAnalyticsControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PaperTradingAnalyticsService analyticsService;

    @Test
    void shouldReturnPerformanceAnalytics() throws Exception {

        Map<String, Object> analytics = Map.of(
                "totalTrades", 10,
                "winningTrades", 6,
                "losingTrades", 4,
                "netPnl", 125.50,
                "winRatePercent", 60.0
        );

        when(analyticsService.getPerformanceAnalytics())
                .thenReturn(analytics);

        mockMvc.perform(get("/api/v1/paper-trading/analytics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTrades").value(10))
                .andExpect(jsonPath("$.winningTrades").value(6))
                .andExpect(jsonPath("$.losingTrades").value(4))
                .andExpect(jsonPath("$.netPnl").value(125.50))
                .andExpect(jsonPath("$.winRatePercent").value(60.0));

        verify(analyticsService).getPerformanceAnalytics();
    }
}