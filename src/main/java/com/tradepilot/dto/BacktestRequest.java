
package com.tradepilot.dto;

public class BacktestRequest {

    private String symbol = "BTCUSDT";
    private String interval = "5m";
    private int limit = 500;

    private double initialCapital = 1000.0;
    private double riskPercent = 1.0;

    // Fee and slippage are percentages, not decimal fractions.
    private double feePercent = 0.04;
    private double slippagePercent = 0.02;

    public BacktestRequest() {
    }

    public String getSymbol() {
        return symbol;
    }

    public void setSymbol(String symbol) {
        this.symbol = symbol;
    }

    public String getInterval() {
        return interval;
    }

    public void setInterval(String interval) {
        this.interval = interval;
    }

    public int getLimit() {
        return limit;
    }

    public void setLimit(int limit) {
        this.limit = limit;
    }

    public double getInitialCapital() {
        return initialCapital;
    }

    public void setInitialCapital(double initialCapital) {
        this.initialCapital = initialCapital;
    }

    public double getRiskPercent() {
        return riskPercent;
    }

    public void setRiskPercent(double riskPercent) {
        this.riskPercent = riskPercent;
    }

    public double getFeePercent() {
        return feePercent;
    }

    public void setFeePercent(double feePercent) {
        this.feePercent = feePercent;
    }

    public double getSlippagePercent() {
        return slippagePercent;
    }

    public void setSlippagePercent(double slippagePercent) {
        this.slippagePercent = slippagePercent;
    }
}
