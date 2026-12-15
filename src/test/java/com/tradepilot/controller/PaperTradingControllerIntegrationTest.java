
package com.tradepilot.controller;

import com.tradepilot.service.PaperTradingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PaperTradingController.class)
class PaperTradingControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PaperTradingService paperTradingService;

    @Test
    void shouldCreatePaperOrderSuccessfully() throws Exception {

        when(paperTradingService.createOrder(any()))
                .thenReturn(Map.of(
                        "orderId", 101,
                        "symbol", "BTCUSDT",
                        "status", "OPEN",
                        "side", "LONG"
                ));

        String requestBody = """
                {
                    "symbol": "BTCUSDT",
                    "signal": "LONG",
                    "entry": 90000.0,
                    "stopLoss": 89000.0,
                    "target1": 91000.0,
                    "target2": 92000.0,
                    "positionQuantity": 0.01,
                    "executionEnabled": false
                }
                """;

        mockMvc.perform(post("/api/v1/paper-trading/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderId").value(101))
                .andExpect(jsonPath("$.symbol").value("BTCUSDT"))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.side").value("LONG"));

        verify(paperTradingService).createOrder(any());
    }

    @Test
    void shouldReturnOpenPositions() throws Exception {

        when(paperTradingService.getOpenPositions())
                .thenReturn(List.of(
                        Map.of(
                                "orderId", 101,
                                "symbol", "BTCUSDT",
                                "side", "LONG",
                                "quantity", 0.01
                        )
                ));

        mockMvc.perform(get("/api/v1/paper-trading/positions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].orderId").value(101))
                .andExpect(jsonPath("$[0].symbol").value("BTCUSDT"))
                .andExpect(jsonPath("$[0].side").value("LONG"));

        verify(paperTradingService).getOpenPositions();
    }

    @Test
    void shouldReturnTradeHistory() throws Exception {

        when(paperTradingService.getTradeHistory())
                .thenReturn(List.of(
                        Map.of(
                                "orderId", 101,
                                "symbol", "BTCUSDT",
                                "status", "CLOSED",
                                "pnl", 25.50
                        )
                ));

        mockMvc.perform(get("/api/v1/paper-trading/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].orderId").value(101))
                .andExpect(jsonPath("$[0].symbol").value("BTCUSDT"))
                .andExpect(jsonPath("$[0].status").value("CLOSED"))
                .andExpect(jsonPath("$[0].pnl").value(25.50));

        verify(paperTradingService).getTradeHistory();
    }

    @Test
    void shouldMonitorPositionSuccessfully() throws Exception {

        when(paperTradingService.monitorPosition(101L, 90500.0))
                .thenReturn(Map.of(
                        "orderId", 101,
                        "symbol", "BTCUSDT",
                        "currentPrice", 90500.0,
                        "status", "OPEN"
                ));

        mockMvc.perform(post(
                        "/api/v1/paper-trading/positions/101/monitor")
                        .param("currentPrice", "90500.0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(101))
                .andExpect(jsonPath("$.symbol").value("BTCUSDT"))
                .andExpect(jsonPath("$.currentPrice").value(90500.0))
                .andExpect(jsonPath("$.status").value("OPEN"));

        verify(paperTradingService).monitorPosition(101L, 90500.0);
    }
}
