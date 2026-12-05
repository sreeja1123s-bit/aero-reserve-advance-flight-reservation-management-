package com.aeroreserve.model;

import com.aeroreserve.utils.Validators;

/**
 * Simulated payment input. Real card numbers are never required.
 *
 * <p>Only the masked summary is persisted. Card number, CVV and UPI handles are discarded after
 * the simulation completes.</p>
 */
public record PaymentRequest(
        PaymentMethod method,
        String cardNumber,
        String cardHolder,
        String expiry,
        String cvv,
        String bankName,
        String netBankingUserId,
        String upiId) {

    public static PaymentRequest card(PaymentMethod method, String number, String holder,
                                      String expiry, String cvv) {
        return new PaymentRequest(method, number, holder, expiry, cvv, null, null, null);
    }

    public static PaymentRequest netBanking(String bankName, String userId) {
        return new PaymentRequest(PaymentMethod.NET_BANKING, null, null, null, null, bankName, userId, null);
    }

    public static PaymentRequest upi(String upiId) {
        return new PaymentRequest(PaymentMethod.UPI, null, null, null, null, null, null, upiId);
    }

    public String maskedDetail() {
        if (method == null) {
            return "Simulated payment";
        }
        return switch (method) {
            case CREDIT_CARD, DEBIT_CARD -> {
                String digits = cardNumber == null ? "" : cardNumber.replaceAll("\\s+", "");
                yield Validators.cardBrand(digits) + " \u2022\u2022\u2022\u2022 "
                        + Validators.lastFour(digits);
            }
            case NET_BANKING -> bankName + " / " + mask(netBankingUserId);
            case UPI -> maskUpi(upiId);
        };
    }

    private static String mask(String value) {
        if (value == null || value.length() <= 2) return "**";
        return value.charAt(0) + "***" + value.charAt(value.length() - 1);
    }

    private static String maskUpi(String value) {
        if (value == null || !value.contains("@")) return "**";
        String[] parts = value.split("@", 2);
        String name = parts[0];
        String visible = name.length() <= 2 ? name.substring(0, 1)
                : name.substring(0, 2);
        return visible + "***@" + parts[1];
    }
}
