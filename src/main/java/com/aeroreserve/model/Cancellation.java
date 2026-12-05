package com.aeroreserve.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Cancellation/refund record. Kept separate from bookings to preserve an audit trail.
 */
public class Cancellation {

    private long id;
    private long bookingId;
    private CancellationStatus status = CancellationStatus.PROCESSED;
    private BigDecimal refundAmount = BigDecimal.ZERO;
    private BigDecimal cancellationFee = BigDecimal.ZERO;
    private String reason;
    private LocalDateTime requestedAt;
    private LocalDateTime processedAt;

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

    public CancellationStatus getStatus() {
        return status;
    }

    public void setStatus(CancellationStatus status) {
        this.status = status == null ? CancellationStatus.PROCESSED : status;
    }

    public BigDecimal getRefundAmount() {
        return refundAmount;
    }

    public void setRefundAmount(BigDecimal refundAmount) {
        this.refundAmount = refundAmount == null ? BigDecimal.ZERO : refundAmount;
    }

    public BigDecimal getCancellationFee() {
        return cancellationFee;
    }

    public void setCancellationFee(BigDecimal cancellationFee) {
        this.cancellationFee = cancellationFee == null ? BigDecimal.ZERO : cancellationFee;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public LocalDateTime getRequestedAt() {
        return requestedAt;
    }

    public void setRequestedAt(LocalDateTime requestedAt) {
        this.requestedAt = requestedAt;
    }

    public LocalDateTime getProcessedAt() {
        return processedAt;
    }

    public void setProcessedAt(LocalDateTime processedAt) {
        this.processedAt = processedAt;
    }
}
