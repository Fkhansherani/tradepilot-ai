package com.tradepilot.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tradepilot.dto.OrchestratorRequest;
import com.tradepilot.dto.PortfolioRiskRequest;
import com.tradepilot.service.TradePilotOrchestratorService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TradePilotOrchestratorController.class)
class TradePilotOrchestratorControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private TradePilotOrchestratorService orchestratorService;

    @Test
    void shouldAnalyzeSuccessfully() throws Exception {

        OrchestratorRequest request = new OrchestratorRequest(
                10000.0,
                1.0,
                100.0,
                List.of(
                        new PortfolioRiskRequest.Position(
                                "BTCUSDT",
                                "LONG",
                                90000.0,
                                89000.0,
                                0.1
                        )
                ),
                "5m",
                100
        );

        Map<String, Object> response = Map.of(
                "status", "SUCCESS",
                "symbol", "BTCUSDT",
                "recommendation", "HOLD"
        );

        when(orchestratorService.analyze(request))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/orchestrator/analyze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.symbol").value("BTCUSDT"))
                .andExpect(jsonPath("$.recommendation").value("HOLD"));

        verify(orchestratorService).analyze(request);
    }

    @Test
    void shouldReturnBadRequestWhenRequestIsInvalid() throws Exception {

        OrchestratorRequest request = new OrchestratorRequest(
                0.0,
                1.0,
                0.0,
                List.of(),
                "5m",
                100
        );

        when(orchestratorService.analyze(request))
                .thenThrow(new IllegalArgumentException(
                        "Account balance must be positive"
                ));

        mockMvc.perform(post("/api/v1/orchestrator/analyze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message")
                        .value("Account balance must be positive"));

        verify(orchestratorService).analyze(request);
    }
}