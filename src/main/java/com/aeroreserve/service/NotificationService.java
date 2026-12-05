package com.aeroreserve.service;

import com.aeroreserve.config.AppConfig;
import com.aeroreserve.model.Booking;
import com.aeroreserve.model.Passenger;
import com.aeroreserve.utils.AppException;
import com.aeroreserve.utils.Formats;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.stream.Collectors;

/**
 * Simulated e-mail/SMS delivery for the academic project. Messages are written to the
 * {@code outbox/} folder instead of being sent over the network, so the workflow is fully
 * demonstrable offline and no personal data leaves the machine.
 */
public class NotificationService {

    public Path sendBookingConfirmation(Booking booking) {
        try {
            Path email = AppConfig.outboxDirectory().resolve(booking.getPnr() + "-email.html");
            Path sms = AppConfig.outboxDirectory().resolve(booking.getPnr() + "-sms.txt");
            Files.writeString(email, buildEmail(booking), StandardCharsets.UTF_8);
            Files.writeString(sms, buildSms(booking), StandardCharsets.UTF_8);
            return email;
        } catch (IOException e) {
            throw new AppException("Unable to write the simulated notification: " + e.getMessage(), e);
        }
    }

    public Path sendCancellationNotice(Booking booking) {
        try {
            Path email = AppConfig.outboxDirectory()
                    .resolve(booking.getPnr() + "-cancellation.html");
            String html = """
                    <html><body style="font-family:Segoe UI,Arial,sans-serif;color:#0f172a">
                    <h2 style="color:#0b3c7a">Cancellation confirmed</h2>
                    <p>Dear %s,</p>
                    <p>Your booking <strong>%s</strong> for %s has been cancelled.</p>
                    <p>Refund amount: <strong>%s</strong></p>
                    <p>This is a simulated notification from the AeroReserve academic project.</p>
                    </body></html>
                    """.formatted(html(booking.getCustomerName()), booking.getPnr(), html(booking.getRoute()),
                    Formats.money(booking.getRefundAmount()));
            Files.writeString(email, html, StandardCharsets.UTF_8);
            return email;
        } catch (IOException e) {
            throw new AppException("Unable to write the simulated cancellation notice: " + e.getMessage(), e);
        }
    }

    private String buildEmail(Booking booking) {
        String passengerRows = booking.getPassengers().stream()
                .map(passenger -> "<tr><td>%s</td><td>%d</td><td>%s</td><td>%s</td></tr>"
                        .formatted(html(passenger.getFullName()), passenger.getAge(),
                                html(passenger.getSeatNumber() == null ? "-" : passenger.getSeatNumber()),
                                html(passenger.getSeatClass() == null ? "-" : passenger.getSeatClass().getLabel())))
                .collect(Collectors.joining());
        String addOnRows = booking.getAddOns().isEmpty() ? "<tr><td colspan='2'>No add-ons selected</td></tr>"
                : booking.getAddOns().stream()
                .map(addOn -> "<tr><td>%s (x%d)</td><td>%s</td></tr>"
                        .formatted(html(addOn.getAddOnName()), addOn.getQuantity(),
                                Formats.money(addOn.getAmount())))
                .collect(Collectors.joining());
        return """
                <!doctype html>
                <html><body style="margin:0;background:#eef4fb;font-family:Segoe UI,Arial,sans-serif;color:#0f172a">
                <div style="max-width:620px;margin:24px auto;background:#ffffff;border-radius:16px;overflow:hidden;border:1px solid #dbe6f3">
                  <div style="background:#0b3c7a;padding:28px 32px;color:#ffffff">
                    <div style="font-size:24px;font-weight:700">AeroReserve</div>
                    <div style="font-size:12px;opacity:.8;margin-top:4px">Booking confirmed - electronic ticket</div>
                  </div>
                  <div style="padding:28px 32px">
                    <p>Dear %s,</p>
                    <p>Thank you for flying with AeroReserve. Your booking is confirmed.</p>
                    <div style="background:#e7f1fc;border-radius:12px;padding:18px;margin:20px 0">
                      <div style="font-size:11px;color:#64748b;letter-spacing:1px">PNR</div>
                      <div style="font-size:28px;font-weight:700;color:#0b3c7a;letter-spacing:3px">%s</div>
                    </div>
                    <table style="width:100%%;border-collapse:collapse;font-size:14px">
                      <tr><td style="color:#64748b;padding:6px 0">Flight</td><td align="right"><strong>%s - %s</strong></td></tr>
                      <tr><td style="color:#64748b;padding:6px 0">Route</td><td align="right">%s</td></tr>
                      <tr><td style="color:#64748b;padding:6px 0">Departure</td><td align="right">%s</td></tr>
                      <tr><td style="color:#64748b;padding:6px 0">Seats</td><td align="right">%s</td></tr>
                      <tr><td style="color:#64748b;padding:6px 0">Amount paid</td><td align="right"><strong>%s</strong></td></tr>
                    </table>
                    <h3 style="color:#0b3c7a;margin-top:26px">Passengers</h3>
                    <table style="width:100%%;border-collapse:collapse;font-size:13px">
                      <tr style="background:#f1f5f9"><th align="left">Name</th><th align="left">Age</th><th align="left">Seat</th><th align="left">Cabin</th></tr>
                      %s
                    </table>
                    <h3 style="color:#0b3c7a;margin-top:24px">Additional services</h3>
                    <table style="width:100%%;border-collapse:collapse;font-size:13px">%s</table>
                    <p style="font-size:12px;color:#64748b;margin-top:24px">
                      A PDF e-ticket is available in the AeroReserve application. Please carry a valid photo ID.
                    </p>
                  </div>
                  <div style="background:#f8fafc;padding:18px 32px;font-size:11px;color:#64748b">
                    Simulated notification from the AeroReserve academic project. No real email was sent.
                  </div>
                </div>
                </body></html>
                """.formatted(
                html(booking.getCustomerName()),
                booking.getPnr(),
                html(booking.getFlightNumber()),
                html(booking.getFlight().getAirline()),
                html(booking.getRoute()),
                html(Formats.dateTime(booking.getDepartureTime())),
                html(booking.getSeatNumbers()),
                Formats.money(booking.getTotalAmount()),
                passengerRows,
                addOnRows);
    }

    private String buildSms(Booking booking) {
        return """
                AeroReserve: Booking %s confirmed for %s on %s. %d passenger(s), seat(s) %s. Total %s.
                This is a simulated SMS for the AeroReserve academic project.
                """.formatted(
                booking.getPnr(),
                booking.getRoute(),
                DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm").format(booking.getDepartureTime()),
                booking.getPassengerCount(),
                booking.getPassengers().stream().map(Passenger::getSeatNumber)
                        .filter(java.util.Objects::nonNull).collect(Collectors.joining(", ")),
                Formats.money(booking.getTotalAmount()));
    }

    private String html(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
