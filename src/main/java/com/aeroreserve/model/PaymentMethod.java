package com.aeroreserve.model;

public enum PaymentMethod {
    CREDIT_CARD("Credit Card", "\u25A0"),
    DEBIT_CARD("Debit Card", "\u25A3"),
    NET_BANKING("Net Banking", "\u2302"),
    UPI("UPI", "\u2318");

    private final String label;
    private final String glyph;

    PaymentMethod(String label, String glyph) {
        this.label = label;
        this.glyph = glyph;
    }

    public String getLabel() {
        return label;
    }

    public String getGlyph() {
        return glyph;
    }

    public boolean isCard() {
        return this == CREDIT_CARD || this == DEBIT_CARD;
    }

    @Override
    public String toString() {
        return label;
    }
}
