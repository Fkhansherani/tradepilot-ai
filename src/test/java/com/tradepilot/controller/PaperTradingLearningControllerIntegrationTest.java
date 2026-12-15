package com.tradepilot.controller;

import com.tradepilot.service.PaperTradingLearningService;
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

@WebMvcTest(PaperTradingLearningController.class)
class PaperTradingLearningControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PaperTradingLearningService learningService;

    @Test
    void shouldReturnHistoricalLearningAnalysis() throws Exception {

        Map<String, Object> learningData = Map.of(
                "totalTrades", 20,
                "winningTrades", 12,
                "losingTrades", 8,
                "winRatePercent", 60.0,
                "learningStatus", "IMPROVING"
        );

        when(learningService.evaluateHistoricalPerformance())
                .thenReturn(learningData);

        mockMvc.perform(get("/api/v1/paper-trading/learning"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTrades").value(20))
                .andExpect(jsonPath("$.winningTrades").value(12))
                .andExpect(jsonPath("$.losingTrades").value(8))
                .andExpect(jsonPath("$.winRatePercent").value(60.0))
                .andExpect(jsonPath("$.learningStatus").value("IMPROVING"));

        verify(learningService).evaluateHistoricalPerformance();
    }
}