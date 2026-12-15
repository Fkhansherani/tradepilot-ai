package com.tradepilot.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tradepilot.domain.TradingModels.*;
import com.tradepilot.service.TradingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TradingController.class)
class TradingControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private TradingService tradingService;

    @Test
    void shouldAnalyzeSuccessfully() throws Exception {

        Candle candle = new Candle(
                Instant.parse("2026-12-15T05:00:00Z"),
                new BigDecimal("90000"),
                new BigDecimal("90500"),
                new BigDecimal("89500"),
                new BigDecimal("90200"),
                new BigDecimal("100")
        );

        AnalysisRequest request = new AnalysisRequest(
                "BTCUSDT",
                AssetClass.CRYPTO_FUTURES,
                Style.INTRADAY,
                new BigDecimal("10000"),
                List.of(candle)
        );

        Map<String, Object> response = Map.of(
                "signal", Map.of(
                        "symbol", "BTCUSDT",
                        "side", "LONG"
                ),
                "risk", Map.of(
                        "approved", true,
                        "reason", "Risk acceptable"
                ),
                "paperOrder", "NOT_PLACED"
        );

        when(tradingService.analyzeAndPaperTrade(request))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/analyze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.signal.symbol").value("BTCUSDT"))
                .andExpect(jsonPath("$.signal.side").value("LONG"))
                .andExpect(jsonPath("$.risk.approved").value(true))
                .andExpect(jsonPath("$.paperOrder").value("NOT_PLACED"));

        verify(tradingService).analyzeAndPaperTrade(request);
    }

    @Test
    void shouldReturnBadRequestForInvalidAnalysisRequest() throws Exception {

        String invalidRequest = """
                {
                    "symbol": "",
                    "assetClass": "CRYPTO_FUTURES",
                    "style": "INTRADAY",
                    "accountEquity": 10000,
                    "candles": []
                }
                """;

        mockMvc.perform(post("/api/v1/analyze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequest))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnPaperOrders() throws Exception {

        PaperOrder order = new PaperOrder(
                "ORDER-101",
                "BTCUSDT",
                Side.LONG,
                new BigDecimal("0.01"),
                new BigDecimal("90000"),
                new BigDecimal("89000"),
                new BigDecimal("92000"),
                OrderStatus.ACCEPTED,
                "PAPER",
                Instant.parse("2026-12-15T05:00:00Z")
        );

        when(tradingService.orders())
                .thenReturn(Map.of("ORDER-101", order));

        mockMvc.perform(get("/api/v1/paper/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$['ORDER-101'].symbol").value("BTCUSDT"))
                .andExpect(jsonPath("$['ORDER-101'].side").value("LONG"))
                .andExpect(jsonPath("$['ORDER-101'].status").value("ACCEPTED"))
                .andExpect(jsonPath("$['ORDER-101'].mode").value("PAPER"));

        verify(tradingService).orders();
    }

    @Test
    void shouldReturnPaperTradingMode() throws Exception {

        mockMvc.perform(get("/api/v1/mode"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("PAPER"))
                .andExpect(jsonPath("$.liveTradingEnabled").value("false"));
    }
}