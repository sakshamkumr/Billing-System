package com.saksham.Billing.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OrderPricingTest {

    private static final BigDecimal ONE_PERCENT = new BigDecimal("0.01");

    private static OrderPricing.Line line(String price, int quantity) {
        return new OrderPricing.Line(new BigDecimal(price), quantity);
    }

    @Test
    void computesSubtotalTaxAndTotalForOneLine() {
        OrderPricing.Totals t = OrderPricing.compute(List.of(line("100.00", 2)), ONE_PERCENT);
        assertEquals(new BigDecimal("200.00"), t.subtotal());
        assertEquals(new BigDecimal("2.00"), t.tax());
        assertEquals(new BigDecimal("202.00"), t.grandTotal());
    }

    @Test
    void addsUpSeveralLines() {
        // 799*1 + 999*2 + 400*3 = 3997
        OrderPricing.Totals t = OrderPricing.compute(
                List.of(line("799", 1), line("999", 2), line("400", 3)), ONE_PERCENT);
        assertEquals(new BigDecimal("3997.00"), t.subtotal());
        assertEquals(new BigDecimal("39.97"), t.tax());
        assertEquals(new BigDecimal("4036.97"), t.grandTotal());
    }

    @Test
    void roundsTaxToTwoDecimals() {
        // 10.10 * 3 = 30.30 ; tax 0.303 -> 0.30
        OrderPricing.Totals t = OrderPricing.compute(List.of(line("10.10", 3)), ONE_PERCENT);
        assertEquals(new BigDecimal("30.30"), t.subtotal());
        assertEquals(new BigDecimal("0.30"), t.tax());
        assertEquals(new BigDecimal("30.60"), t.grandTotal());
    }

    @Test
    void roundsHalfUp() {
        // subtotal 0.50 ; tax 0.005 -> 0.01 (half up)
        OrderPricing.Totals t = OrderPricing.compute(List.of(line("0.50", 1)), ONE_PERCENT);
        assertEquals(new BigDecimal("0.01"), t.tax());
        assertEquals(new BigDecimal("0.51"), t.grandTotal());
    }

    @Test
    void anEmptyCartCostsNothing() {
        OrderPricing.Totals t = OrderPricing.compute(List.of(), ONE_PERCENT);
        assertEquals(new BigDecimal("0.00"), t.grandTotal());
    }

    @Test
    void worksWithAnotherTaxRate() {
        OrderPricing.Totals t = OrderPricing.compute(List.of(line("100", 1)), new BigDecimal("0.18"));
        assertEquals(new BigDecimal("18.00"), t.tax());
        assertEquals(new BigDecimal("118.00"), t.grandTotal());
    }

    @Test
    void convertsRupeesToWholePaiseWithoutFloatingPointError() {
        assertEquals(20200L, OrderPricing.toPaise(new BigDecimal("202.00")));
        assertEquals(10099L, OrderPricing.toPaise(new BigDecimal("100.99")));   // double 100.99 * 100 = 10098.999999999998
        assertEquals(1L, OrderPricing.toPaise(new BigDecimal("0.01")));
        assertEquals(0L, OrderPricing.toPaise(BigDecimal.ZERO));
    }

    @Test
    void rejectsBadInput() {
        assertThrows(IllegalArgumentException.class,
                () -> OrderPricing.compute(List.of(line("-5", 1)), ONE_PERCENT));
        assertThrows(IllegalArgumentException.class,
                () -> OrderPricing.compute(List.of(line("5", 0)), ONE_PERCENT));
        assertThrows(IllegalArgumentException.class,
                () -> OrderPricing.compute(List.of(line("5", 1)), new BigDecimal("-0.01")));
        assertThrows(IllegalArgumentException.class,
                () -> OrderPricing.compute(List.of(new OrderPricing.Line(null, 1)), ONE_PERCENT));
    }
}
