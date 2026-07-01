package com.crd.rebalance;


/**
 * Output of the rebalance calculation for a single security.
 */
public class RebalanceResult {

    private final String symbol;
    private final double variancePct;
    private final double dollarAmount;
    private final long sharesToTrade;
    private final TradeAction action;

    public RebalanceResult(String symbol, double variancePct, double dollarAmount,
                            long sharesToTrade, TradeAction action) {
        this.symbol = symbol;
        this.variancePct = variancePct;
        this.dollarAmount = dollarAmount;
        this.sharesToTrade = sharesToTrade;
        this.action = action;
    }

    public String getSymbol() {
        return symbol;
    }

    public double getVariancePct() {
        return variancePct;
    }

    public double getDollarAmount() {
        return dollarAmount;
    }

    public long getSharesToTrade() {
        return sharesToTrade;
    }

    public TradeAction getAction() {
        return action;
    }

}
