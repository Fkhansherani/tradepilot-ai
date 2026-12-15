
package com.tradepilot.controller;

import com.tradepilot.service.IndicatorsService;
import com.tradepilot.service.MarketDataService;
import com.tradepilot.service.MarketRegimeService;
import com.tradepilot.service.MarketScannerService;
import com.tradepilot.service.MarketDataValidationService;
import com.tradepilot.service.StrategyService;
import com.tradepilot.service.RiskManagementService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MarketDataController.class)
class MarketDataControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private MarketDataService marketDataService;

    @MockBean
    private IndicatorsService indicatorsService;

    @MockBean
    private MarketScannerService marketScannerService;

    @MockBean
    private MarketRegimeService marketRegimeService;

    @MockBean
    private MarketDataValidationService validationService;

    @MockBean
    private StrategyService strategyService;

    @MockBean
    private RiskManagementService riskManagementService;

    @Test
    void shouldReturnMarketPrice() throws Exception {

        when(marketDataService.getPrice("BTCUSDT"))
                .thenReturn(Map.of(
                        "symbol", "BTCUSDT",
                        "price", "90000.50"
                ));

        mockMvc.perform(get("/api/v1/market/price/btcusdt"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.symbol").value("BTCUSDT"))
                .andExpect(jsonPath("$.price").value("90000.50"));

        verify(marketDataService).getPrice("BTCUSDT");
    }

    @Test
    void shouldReturnBadRequestForInvalidPriceSymbol() throws Exception {

        when(marketDataService.getPrice("INVALID"))
                .thenThrow(new IllegalArgumentException(
                        "Unsupported symbol"
                ));

        mockMvc.perform(get("/api/v1/market/price/INVALID"))
                .andExpect(status().isBadRequest());

        verify(marketDataService).getPrice("INVALID");
    }

    @Test
    void shouldReturnMarketCandles() throws Exception {

        when(marketDataService.getCandles("BTCUSDT", "5m", 100))
                .thenReturn(List.of(
                        List.of(
                                1797159300000L,
                                90000.0,
                                90100.0,
                                89900.0,
                                90050.0,
                                12.5
                        )
                ));

        mockMvc.perform(get("/api/v1/market/candles/btcusdt")
                        .param("interval", "5m")
                        .param("limit", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0][1]").value(90000.0))
                .andExpect(jsonPath("$[0][4]").value(90050.0));

        verify(marketDataService).getCandles("BTCUSDT", "5m", 100);
    }

    @Test
    void shouldReturnBadRequestForInvalidCandleRequest() throws Exception {

        when(marketDataService.getCandles("INVALID", "5m", 100))
                .thenThrow(new IllegalArgumentException(
                        "Unsupported symbol"
                ));

        mockMvc.perform(get("/api/v1/market/candles/INVALID")
                        .param("interval", "5m")
                        .param("limit", "100"))
                .andExpect(status().isBadRequest());

        verify(marketDataService).getCandles("INVALID", "5m", 100);
    }
}
