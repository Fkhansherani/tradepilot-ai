
package com.tradepilot.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StrategySignalQualityServiceTest {

    @Mock
    private StrategyService strategyService;

    @Mock
    private IndicatorsService indicatorsService;

    @Mock
    private MarketRegimeService regimeService;

    @InjectMocks
    private StrategySignalQualityService qualityService;

    @Test
    void shouldReturnHighQualityForFullyAlignedLongSignal() {

        when(strategyService.analyzeStrategies("5m", 100))
                .thenReturn(Map.of(
                        "results", List.of(
                                Map.of(
                                        "symbol", "BTCUSDT",
                                        "signal", "LONG",
                                        "marketBias", "BULLISH_BIAS"
                                ),
                                Map.of(
                                        "symbol", "ETHUSDT",
                                        "signal", "NO_TRADE",
                                        "marketBias", "BULLISH_BIAS"
                                )
                        )
                ));

        when(regimeService.scanRegimes("5m", 100))
                .thenReturn(Map.of(
                        "results", List.of(
                                regime("BTCUSDT"),
                                regime("ETHUSDT")
                        )
                ));

        when(indicatorsService.getIndicators(
                "BTCUSDT", "5m", 100
        )).thenReturn(indicators());

        when(indicatorsService.getIndicators(
                "ETHUSDT", "5m", 100
        )).thenReturn(indicators());

        Map<String, Object> response =
                qualityService.evaluate("5m", 100);

        List<?> results = (List<?>) response.get("results");

        Map<?, ?> btc = (Map<?, ?>) results.get(0);

        assertEquals(100, btc.get("qualityScore"));
        assertEquals("HIGH", btc.get("qualityGrade"));
        assertEquals("HIGH_QUALITY", btc.get("signalQualityStatus"));
        assertEquals(false, btc.get("executionEnabled"));
    }

    @Test
    void shouldMarkNoTradeWithoutChangingStrategySignal() {

        when(strategyService.analyzeStrategies("5m", 100))
                .thenReturn(Map.of(
                        "results", List.of(
                                Map.of(
                                        "symbol", "BTCUSDT",
                                        "signal", "NO_TRADE",
                                        "marketBias", "BULLISH_BIAS"
                                ),
                                Map.of(
                                        "symbol", "ETHUSDT",
                                        "signal", "NO_TRADE",
                                        "marketBias", "BULLISH_BIAS"
                                )
                        )
                ));

        when(regimeService.scanRegimes("5m", 100))
                .thenReturn(Map.of(
                        "results", List.of(
                                regime("BTCUSDT"),
                                regime("ETHUSDT")
                        )
                ));

        when(indicatorsService.getIndicators(
                anyString(), anyString(), anyInt()
        )).thenReturn(indicators());

        Map<String, Object> response =
                qualityService.evaluate("5m", 100);

        List<?> results = (List<?>) response.get("results");

        Map<?, ?> btc = (Map<?, ?>) results.get(0);

        assertEquals("NO_TRADE", btc.get("strategySignal"));
        assertEquals(
                "NO_STRATEGY_SIGNAL",
                btc.get("signalQualityStatus")
        );
    }

    @Test
    void shouldRejectInvalidLimit() {

        assertThrows(
                IllegalArgumentException.class,
                () -> qualityService.evaluate("5m", 20)
        );

        verifyNoInteractions(strategyService);
        verifyNoInteractions(indicatorsService);
        verifyNoInteractions(regimeService);
    }

    private Map<String, Object> indicators() {
        return Map.of(
                "trend", "BULLISH",
                "ema9", 105.0,
                "ema21", 103.0,
                "ema50", 100.0,
                "rsi14", 55.0,
                "macdHistogram", 2.0
        );
    }

    private Map<String, Object> regime(String symbol) {
        return Map.of(
                "symbol", symbol,
                "adx14", 30.0,
                "plusDI14", 35.0,
                "minusDI14", 10.0,
                "marketRegime", "TRENDING",
                "volatility", "NORMAL"
        );
    }
}
