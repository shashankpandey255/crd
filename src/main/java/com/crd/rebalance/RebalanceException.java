package com.crd.rebalance;

/**
 * Raised for invalid or ill-formed rebalance inputs (e.g. zero total assets,
 * non-positive unit prices, target percentages that don't sum to 100).
 */
public class RebalanceException extends RuntimeException {

    public RebalanceException(String message) {
        super(message);
    }
}
