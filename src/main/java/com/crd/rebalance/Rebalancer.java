package com.crd.rebalance;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Portfolio Rebalancing calculator.
 *
 * Reference implementation of the "application" described in the technical
 * assessment, exercised by the TestNG suite in RebalancerTest.
 */
public class Rebalancer {

    private static final Logger LOG = LoggerFactory.getLogger(Rebalancer.class);
    private static final double EPSILON = 1e-9;

    public Map<String, RebalanceResult> calculate(List<Security> securities, double totalAssets) {
        if (totalAssets <= 0) {
            throw new RebalanceException("totalAssets must be a positive number");
        }
        if (securities == null || securities.isEmpty()) {
            throw new RebalanceException("no securities provided");
        }

        double targetSum = securities.stream().mapToDouble(Security::getTargetPct).sum();
        if (Math.abs(targetSum - 100.0) > EPSILON) {
            throw new RebalanceException("target percentages must sum to 100, got " + targetSum);
        }

        for (Security s : securities) {
            if (s.getUnitPrice() <= 0) {
                throw new RebalanceException(s.getSymbol() + ": unitPrice must be positive");
            }
            if (s.getTargetPct() < 0 || s.getCurrentPct() < 0) {
                throw new RebalanceException(s.getSymbol() + ": percentages cannot be negative");
            }
        }

        Map<String, RebalanceResult> results = new LinkedHashMap<>();
        for (Security s : securities) {
            double variancePct = s.getCurrentPct() - s.getTargetPct();

            double dollarAmount = (variancePct / 100.0) * totalAssets;
            double rawShares = (dollarAmount / s.getUnitPrice());

           int shares = rawShares >= 0
                    ? (int) Math.floor(rawShares)
                    : (int) Math.ceil(rawShares);

            TradeAction action;
            if (shares == 0) {
                action = TradeAction.HOLD;
            } else if (shares < 0) {
                action = TradeAction.BUY;
            } else {
                action = TradeAction.SELL;
            }

            RebalanceResult result = new RebalanceResult(
                    s.getSymbol(), variancePct, dollarAmount, shares, action);
            LOG.debug("{}: variance={}% $={} shares={} action={}",
                    result.getSymbol(), result.getVariancePct(), result.getDollarAmount(),
                    result.getSharesToTrade(), result.getAction());
            results.put(s.getSymbol(), result);
        }
        return results;
    }
}
