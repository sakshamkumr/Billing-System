package com.saksham.Billing.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RazorpaySignatureVerifierTest {

    private static final String SECRET = "test_secret";
    private static final String ORDER = "order_ABC123";
    private static final String PAYMENT = "pay_XYZ789";
    // HMAC-SHA256("order_ABC123|pay_XYZ789", "test_secret"), computed independently of the Java code
    private static final String VALID = "85cbc6036124891c4d0280fbb7cd83804f87a66f2eb485a89af574086f592cbc";

    @Test
    void acceptsTheCorrectSignature() {
        assertTrue(RazorpaySignatureVerifier.isValid(ORDER, PAYMENT, VALID, SECRET));
    }

    @Test
    void acceptsUpperCaseHexAndSurroundingSpaces() {
        assertTrue(RazorpaySignatureVerifier.isValid(ORDER, PAYMENT, "  " + VALID.toUpperCase() + " ", SECRET));
    }

    @Test
    void rejectsAForgedSignature() {
        assertFalse(RazorpaySignatureVerifier.isValid(ORDER, PAYMENT, "deadbeef", SECRET));
    }

    @Test
    void rejectsASignatureWithOneCharacterChanged() {
        String tampered = (VALID.charAt(0) == 'a' ? "b" : "a") + VALID.substring(1);
        assertFalse(RazorpaySignatureVerifier.isValid(ORDER, PAYMENT, tampered, SECRET));
    }

    @Test
    void rejectsAValidSignatureUsedWithADifferentPayment() {
        assertFalse(RazorpaySignatureVerifier.isValid(ORDER, "pay_OTHER", VALID, SECRET));
    }

    @Test
    void rejectsAValidSignatureUsedWithADifferentOrder() {
        assertFalse(RazorpaySignatureVerifier.isValid("order_OTHER", PAYMENT, VALID, SECRET));
    }

    @Test
    void rejectsTheWrongSecret() {
        assertFalse(RazorpaySignatureVerifier.isValid(ORDER, PAYMENT, VALID, "another_secret"));
    }

    @Test
    void rejectsMissingValues() {
        assertFalse(RazorpaySignatureVerifier.isValid(null, PAYMENT, VALID, SECRET));
        assertFalse(RazorpaySignatureVerifier.isValid(ORDER, null, VALID, SECRET));
        assertFalse(RazorpaySignatureVerifier.isValid(ORDER, PAYMENT, null, SECRET));
        assertFalse(RazorpaySignatureVerifier.isValid(ORDER, PAYMENT, VALID, null));
        assertFalse(RazorpaySignatureVerifier.isValid("", PAYMENT, VALID, SECRET));
        assertFalse(RazorpaySignatureVerifier.isValid(ORDER, PAYMENT, "  ", SECRET));
    }
}
