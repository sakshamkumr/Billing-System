package com.saksham.Billing.util;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Checks the signature Razorpay returns after a successful payment.
 * Razorpay signs "razorpayOrderId|razorpayPaymentId" with HMAC-SHA256 using your key SECRET,
 * so only someone who knows the secret (Razorpay and this server) can produce a valid signature.
 */
public final class RazorpaySignatureVerifier {

    private RazorpaySignatureVerifier() {
    }

    public static boolean isValid(String razorpayOrderId, String razorpayPaymentId,
                                  String signature, String secret) {
        if (isBlank(razorpayOrderId) || isBlank(razorpayPaymentId) || isBlank(signature) || isBlank(secret)) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal((razorpayOrderId + "|" + razorpayPaymentId).getBytes(StandardCharsets.UTF_8));
            String expected = HexFormat.of().formatHex(digest);
            String provided = signature.trim().toLowerCase(Locale.ROOT);
            // constant-time comparison, so response timing reveals nothing about the expected value
            return MessageDigest.isEqual(
                    expected.getBytes(StandardCharsets.US_ASCII),
                    provided.getBytes(StandardCharsets.US_ASCII));
        } catch (GeneralSecurityException e) {
            return false;
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
