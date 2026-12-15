package com.tradepilot.controller;

import com.tradepilot.service.StrategySignalQualityService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(StrategySignalQualityController.class)
class StrategySignalQualityControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private StrategySignalQualityService qualityService;

    @Test
    void shouldReturnStrategyQualitySuccessfully() throws Exception {

        Map<String, Object> response = Map.of(
                "totalSignals", 20,
                "successfulSignals", 14,
                "failedSignals", 6,
                "accuracyPercent", 70.0
        );

        when(qualityService.evaluate("5m", 100))
                .thenReturn(response);

        mockMvc.perform(get("/api/v1/market/strategy/quality"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalSignals").value(20))
                .andExpect(jsonPath("$.successfulSignals").value(14))
                .andExpect(jsonPath("$.failedSignals").value(6))
                .andExpect(jsonPath("$.accuracyPercent").value(70.0));

        verify(qualityService).evaluate("5m", 100);
    }

    @Test
    void shouldReturnBadRequestWhenServiceRejectsRequest() throws Exception {

        when(qualityService.evaluate("invalid", 100))
                .thenThrow(new IllegalArgumentException("Invalid interval"));

        mockMvc.perform(get("/api/v1/market/strategy/quality")
                        .param("interval", "invalid"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnServiceUnavailableWhenServiceFails() throws Exception {

        when(qualityService.evaluate(anyString(), anyInt()))
                .thenThrow(new RuntimeException("Market data unavailable"));

        mockMvc.perform(get("/api/v1/market/strategy/quality"))
                .andExpect(status().isServiceUnavailable());
    }
}