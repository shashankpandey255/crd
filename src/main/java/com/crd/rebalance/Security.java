package com.crd.rebalance;

/**
 * Represents a single security holding within an account being rebalanced.
 */
public class Security {

    private final String name;
    private final double targetPct;
    private final double currentPct;
    private final double unitPrice;

    public Security(String symbol, double targetPct, double currentPct, double unitPrice) {
        this.name = symbol;
        this.targetPct = targetPct;
        this.currentPct = currentPct;
        this.unitPrice = unitPrice;
    }

    public String getSymbol() {
        return name;
    }

    public double getTargetPct() {
        return targetPct;
    }

    public double getCurrentPct() {
        return currentPct;
    }

    public double getUnitPrice() {
        return unitPrice;
    }
}
