
package com.tradepilot.controller;

import com.tradepilot.service.BacktestService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BacktestController.class)
class BacktestControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private BacktestService backtestService;

    @Test
    void shouldRunBacktestAndReturnResult() throws Exception {

        when(backtestService.runBacktest(any()))
                .thenReturn(Map.of(
                        "symbol", "BTCUSDT",
                        "totalTrades", 5,
                        "netPnl", 125.50,
                        "status", "SUCCESS"
                ));

        String requestBody = """
                {
                    "symbol": "BTCUSDT",
                    "interval": "5m",
                    "limit": 500,
                    "initialCapital": 1000.0,
                    "riskPercent": 1.0,
                    "feePercent": 0.04,
                    "slippagePercent": 0.02
                }
                """;

        mockMvc.perform(post("/api/v1/backtesting/run")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.symbol").value("BTCUSDT"))
                .andExpect(jsonPath("$.totalTrades").value(5))
                .andExpect(jsonPath("$.netPnl").value(125.50))
                .andExpect(jsonPath("$.status").value("SUCCESS"));

        verify(backtestService).runBacktest(any());
    }
}
