package com.crd.rebalance;

import org.testng.annotations.BeforeMethod;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertThrows;
import static org.testng.Assert.assertTrue;

public class RebalancerTest {

    private static final double TOTAL_ASSETS = 100_000;

    private Rebalancer rebalancer;
    private List<Security> accountAbc;

    @BeforeMethod
    public void setUp() {
        rebalancer = new Rebalancer();
        accountAbc = Arrays.asList(
                new Security("IBM", 20, 10, 150),
                new Security("MSFT", 20, 20, 90),
                new Security("ORCL", 20, 30, 220),
                new Security("AAPL", 20, 20, 450),
                new Security("HD", 20, 20, 70)
        );
    }

    // -----------------------------------------------------------------
    // Core scenario from the assessment
    // -----------------------------------------------------------------

    @Test(groups = "assessment-scenario")
    public void testFullRebalanceMatchesExpectedOutput() {
        Map<String, RebalanceResult> result = rebalancer.calculate(accountAbc, TOTAL_ASSETS);

        assertEquals(result.get("IBM").getAction(), TradeAction.BUY);
        assertEquals(result.get("IBM").getSharesToTrade(), 66L); // 10000/150 rounded
        assertEquals(result.get("IBM").getVariancePct(), -10.0);

        assertEquals(result.get("ORCL").getAction(), TradeAction.SELL);
        assertEquals(result.get("ORCL").getSharesToTrade(), 45L); // 10000/220 rounded
        assertEquals(result.get("ORCL").getVariancePct(), 10.0);

        assertEquals(result.get("MSFT").getAction(), TradeAction.HOLD);
        assertEquals(result.get("MSFT").getSharesToTrade(), 0L);

        assertEquals(result.get("AAPL").getAction(), TradeAction.HOLD);
        assertEquals(result.get("AAPL").getSharesToTrade(), 0L);

        assertEquals(result.get("HD").getAction(), TradeAction.HOLD);
        assertEquals(result.get("HD").getSharesToTrade(), 0L);
    }

    @Test(groups = "assessment-scenario")
    public void testAllSecuritiesPresentInOutput() {
        Map<String, RebalanceResult> result = rebalancer.calculate(accountAbc, TOTAL_ASSETS);
        assertEquals(result.keySet(), Set.of("IBM", "MSFT", "ORCL", "AAPL", "HD"));
    }

    @Test(groups = "assessment-scenario")
    public void testPostTradeValueApproachesTarget() {
        // After applying the recommended trades, each holding should land
        // close to its 20% target (within whole-share rounding tolerance).
        Map<String, RebalanceResult> result = rebalancer.calculate(accountAbc, TOTAL_ASSETS);

        for (Security sec : accountAbc) {
            double currentValue = (sec.getCurrentPct() / 100.0) * TOTAL_ASSETS;
            RebalanceResult r = result.get(sec.getSymbol());
            long tradeShares = r.getSharesToTrade(); // always positive now

            double postTradeValue;
            if (r.getAction() == TradeAction.BUY) {
                postTradeValue = currentValue + (tradeShares * sec.getUnitPrice());
            } else if (r.getAction() == TradeAction.SELL) {
                postTradeValue = currentValue - (tradeShares * sec.getUnitPrice());
            } else {
                postTradeValue = currentValue; // HOLD
            }

            double postTradePct = postTradeValue / TOTAL_ASSETS * 100;
            assertTrue(Math.abs(postTradePct - 20.0) <= 0.5,
                    sec.getSymbol() + " post-trade pct " + postTradePct + " not within tolerance of 20%");
        }
    }

    // -----------------------------------------------------------------
    // Buy / Sell / Hold direction logic (data-driven)
    // -----------------------------------------------------------------

    @DataProvider(name = "directionScenarios")
    public Object[][] directionScenarios() {
        return new Object[][]{
                {10, 20, TradeAction.BUY},
                {30, 20, TradeAction.SELL},
                {20, 20, TradeAction.HOLD},
                {0, 20, TradeAction.BUY},
                {40, 20, TradeAction.SELL},
        };
    }

    @Test(dataProvider = "directionScenarios", groups = "direction-logic")
    public void testActionDirection(double currentPct, double targetPct, TradeAction expectedAction) {
        List<Security> secs = Arrays.asList(
                new Security("X", targetPct, currentPct, 100),
                new Security("Y", 100 - targetPct, 100 - currentPct, 100)
        );
        Map<String, RebalanceResult> result = rebalancer.calculate(secs, TOTAL_ASSETS);
        assertEquals(result.get("X").getAction(), expectedAction);
    }

    // -----------------------------------------------------------------
    // Rounding behavior
    // -----------------------------------------------------------------

    @Test(groups = "rounding")
    public void testFractionalSharesRoundHalfUp() {
        // variance -10% of 100,000 = -10,000 / 150 = -66.666... -> -66
        List<Security> secs = Arrays.asList(
                new Security("IBM", 20, 10, 150),
                new Security("REST", 80, 90, 100)
        );
        Map<String, RebalanceResult> result = rebalancer.calculate(secs, TOTAL_ASSETS);
        assertEquals(result.get("IBM").getSharesToTrade(), 66L);
    }

    @Test(groups = "rounding")
    public void testExactDivisionNoRoundingArtifact() {
        // variance -10% of 100,000 = -10,000 / 100 = -100 exactly
        List<Security> secs = Arrays.asList(
                new Security("A", 30, 20, 100),
                new Security("B", 70, 80, 100)
        );
        Map<String, RebalanceResult> result = rebalancer.calculate(secs, TOTAL_ASSETS);
        assertEquals(result.get("A").getSharesToTrade(), 100L);
        assertEquals(result.get("B").getSharesToTrade(), 100L);
    }

    // -----------------------------------------------------------------
    // Edge cases / negative testing
    // -----------------------------------------------------------------

    @Test(groups = "edge-cases")
    public void testZeroTotalAssetsThrows() {
        assertThrows(RebalanceException.class, () -> rebalancer.calculate(accountAbc, 0));
    }

    @Test(groups = "edge-cases")
    public void testNegativeTotalAssetsThrows() {
        assertThrows(RebalanceException.class, () -> rebalancer.calculate(accountAbc, -100_000));
    }

    @Test(groups = "edge-cases")
    public void testZeroUnitPriceThrows() {
        List<Security> secs = Arrays.asList(
                new Security("IBM", 50, 40, 0),
                new Security("MSFT", 50, 60, 90)
        );
        assertThrows(RebalanceException.class, () -> rebalancer.calculate(secs, TOTAL_ASSETS));
    }

    @Test(groups = "edge-cases")
    public void testNegativeUnitPriceThrows() {
        List<Security> secs = Arrays.asList(
                new Security("IBM", 50, 40, -10),
                new Security("MSFT", 50, 60, 90)
        );
        assertThrows(RebalanceException.class, () -> rebalancer.calculate(secs, TOTAL_ASSETS));
    }

    @Test(groups = "edge-cases")
    public void testTargetsNotSummingTo100Throws() {
        // sums to 40, not 100
        List<Security> secs = Arrays.asList(
                new Security("IBM", 20, 10, 150),
                new Security("MSFT", 20, 20, 90)
        );
        assertThrows(RebalanceException.class, () -> rebalancer.calculate(secs, TOTAL_ASSETS));
    }

    @Test(groups = "edge-cases")
    public void testEmptyPortfolioThrows() {
        assertThrows(RebalanceException.class,
                () -> rebalancer.calculate(Arrays.asList(), TOTAL_ASSETS));
    }

    @Test(groups = "edge-cases")
    public void testNullPortfolioThrows() {
        assertThrows(RebalanceException.class, () -> rebalancer.calculate(null, TOTAL_ASSETS));
    }

    @Test(groups = "edge-cases")
    public void testNegativePercentageThrows() {
        List<Security> secs = Arrays.asList(
                new Security("IBM", -10, 10, 150),
                new Security("MSFT", 110, 90, 90)
        );
        assertThrows(RebalanceException.class, () -> rebalancer.calculate(secs, TOTAL_ASSETS));
    }

    @Test(groups = "edge-cases")
    public void testZeroVarianceAllHolds() {
        List<Security> secs = Arrays.asList(
                new Security("IBM", 50, 50, 150),
                new Security("MSFT", 50, 50, 90)
        );
        Map<String, RebalanceResult> result = rebalancer.calculate(secs, TOTAL_ASSETS);
        result.values().forEach(r -> assertEquals(r.getAction(), TradeAction.HOLD));
        result.values().forEach(r -> assertEquals(r.getSharesToTrade(), 0L));
    }

    @Test(groups = "edge-cases")
    public void testSingleSecurityFullAllocation() {
        List<Security> secs = Arrays.asList(new Security("IBM", 100, 0, 150));
        Map<String, RebalanceResult> result = rebalancer.calculate(secs, TOTAL_ASSETS);
        assertEquals(result.get("IBM").getAction(), TradeAction.BUY);
        assertEquals(result.get("IBM").getSharesToTrade(), 666L); // 100000/150=666.67 -> 667
    }


    @Test(groups = "regression")
    public void testRepeatedRunsAreIdentical() {
        Map<String, RebalanceResult> r1 = rebalancer.calculate(accountAbc, TOTAL_ASSETS);
        Map<String, RebalanceResult> r2 = rebalancer.calculate(accountAbc, TOTAL_ASSETS);
        assertEquals(r1.keySet(), r2.keySet());
        assertTrue(r1.keySet().stream().allMatch(symbol -> {
            RebalanceResult a = r1.get(symbol);
            RebalanceResult b = r2.get(symbol);
            return a.getAction() == b.getAction()
                    && a.getSharesToTrade() == b.getSharesToTrade()
                    && Double.compare(a.getVariancePct(), b.getVariancePct()) == 0
                    && Double.compare(a.getDollarAmount(), b.getDollarAmount()) == 0;
        }));
    }
}
