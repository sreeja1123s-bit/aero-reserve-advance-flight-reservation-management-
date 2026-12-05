package com.aeroreserve.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Audit record of a simulated payment attempt. Failed attempts are retained so retries can be
 * demonstrated and audited.
 */
public class Payment {

    private long id;
    private long bookingId;
    private PaymentMethod method = PaymentMethod.CREDIT_CARD;
    private BigDecimal amount = BigDecimal.ZERO;
    private PaymentStatus status = PaymentStatus.PENDING;
    private String transactionRef;
    private String maskedDetail;
    private LocalDateTime paidAt;
    private LocalDateTime createdAt;

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public long getBookingId() {
        return bookingId;
    }

    public void setBookingId(long bookingId) {
        this.bookingId = bookingId;
    }

    public PaymentMethod getMethod() {
        return method;
    }

    public void setMethod(PaymentMethod method) {
        this.method = method == null ? PaymentMethod.CREDIT_CARD : method;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount == null ? BigDecimal.ZERO : amount;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public void setStatus(PaymentStatus status) {
        this.status = status == null ? PaymentStatus.PENDING : status;
    }

    public String getTransactionRef() {
        return transactionRef;
    }

    public void setTransactionRef(String transactionRef) {
        this.transactionRef = transactionRef;
    }

    public String getMaskedDetail() {
        return maskedDetail;
    }

    public void setMaskedDetail(String maskedDetail) {
        this.maskedDetail = maskedDetail;
    }

    public LocalDateTime getPaidAt() {
        return paidAt;
    }

    public void setPaidAt(LocalDateTime paidAt) {
        this.paidAt = paidAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getMethodLabel() {
        return method == null ? "-" : method.getLabel();
    }
}
