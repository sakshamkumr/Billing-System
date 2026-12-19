package com.saksham.Billing.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Works out an order's money on the SERVER, from prices read from the database.
 * Uses BigDecimal (exact decimal arithmetic) and rounds to 2 decimals, half-up.
 */
public final class OrderPricing {

    private OrderPricing() {
    }

    public record Line(BigDecimal unitPrice, int quantity) {
    }

    public record Totals(BigDecimal subtotal, BigDecimal tax, BigDecimal grandTotal) {
    }

    /** @param taxRate a fraction, e.g. 0.01 for 1% */
    public static Totals compute(List<Line> lines, BigDecimal taxRate) {
        if (taxRate == null || taxRate.signum() < 0) {
            throw new IllegalArgumentException("Tax rate must not be negative");
        }
        BigDecimal subtotal = BigDecimal.ZERO;
        for (Line line : lines) {
            if (line.unitPrice() == null || line.unitPrice().signum() < 0) {
                throw new IllegalArgumentException("Price must not be negative");
            }
            if (line.quantity() < 1) {
                throw new IllegalArgumentException("Quantity must be at least 1");
            }
            subtotal = subtotal.add(line.unitPrice().multiply(BigDecimal.valueOf(line.quantity())));
        }
        subtotal = subtotal.setScale(2, RoundingMode.HALF_UP);
        BigDecimal tax = subtotal.multiply(taxRate).setScale(2, RoundingMode.HALF_UP);
        return new Totals(subtotal, tax, subtotal.add(tax));
    }

    /** Rupees to whole paise for Razorpay. Exact: no floating-point error such as 100.99 * 100 = 10098.999... */
    public static long toPaise(BigDecimal rupees) {
        return rupees.setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact();
    }
}
