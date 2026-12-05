package com.aeroreserve.service;

import com.aeroreserve.config.AppConfig;
import com.aeroreserve.model.Booking;
import com.aeroreserve.model.BookingAddOn;
import com.aeroreserve.model.Passenger;
import com.aeroreserve.utils.AppException;
import com.aeroreserve.utils.Formats;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Generates a professional A4 e-ticket PDF with journey, passenger, add-on and fare details.
 * Only confirmed bookings with a PNR can be issued.
 */
public class TicketService {

    private static final float PAGE_WIDTH = PDRectangle.A4.getWidth();
    private static final float PAGE_HEIGHT = PDRectangle.A4.getHeight();

    private static final float[] PRIMARY = {0.043f, 0.235f, 0.478f};
    private static final float[] PRIMARY_LIGHT = {0.902f, 0.941f, 0.988f};
    private static final float[] ACCENT = {0.0f, 0.639f, 0.847f};
    private static final float[] TEXT = {0.075f, 0.106f, 0.169f};
    private static final float[] MUTED = {0.392f, 0.455f, 0.545f};
    private static final float[] SUCCESS = {0.086f, 0.639f, 0.29f};

    private final PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    private final PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

    /**
     * Writes the PDF into the configured tickets directory and returns its path.
     */
    public Path generateTicket(Booking booking) {
        if (booking == null || booking.getPnr() == null || booking.getPnr().isBlank()) {
            throw new AppException("A ticket can only be generated for a confirmed booking.");
        }
        try {
            AppConfig.ensureRuntimeDirectories();
            Path path = AppConfig.ticketsDirectory()
                    .resolve("AeroReserve-" + booking.getPnr() + ".pdf");
            // Render to a temporary file first so an existing ticket is replaced atomically and a
            // failed render never leaves a truncated PDF behind.
            Path temporary = Files.createTempFile(AppConfig.ticketsDirectory(), "ticket-", ".pdf");
            try {
                try (PDDocument document = new PDDocument()) {
                    PDPage page = new PDPage(PDRectangle.A4);
                    document.addPage(page);
                    try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                        drawTicket(content, booking);
                    }
                    document.save(temporary.toFile());
                }
                try {
                    Files.move(temporary, path, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                            java.nio.file.StandardCopyOption.ATOMIC_MOVE);
                } catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
                    Files.move(temporary, path, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temporary);
            }
            return path;
        } catch (IOException e) {
            throw new AppException("Unable to generate the ticket PDF: " + e.getMessage(), e);
        }
    }

    /**
     * Opens a generated ticket using the desktop PDF viewer (where supported).
     */
    public boolean openTicket(Path path) {
        try {
            if (path == null || !Files.exists(path)) {
                return false;
            }
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(path.toFile());
                return true;
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    private void drawTicket(PDPageContentStream cs, Booking booking) throws IOException {
        drawHeader(cs, booking);
        float y = 678;
        y = drawJourney(cs, booking, y);
        y = drawPassengers(cs, booking, y - 12);
        y = drawAddOns(cs, booking, y - 12);
        y = drawFareSummary(cs, booking, y - 12);
        y = drawPayment(cs, booking, y - 14);
        drawFooter(cs, booking, y);
    }

    private void drawHeader(PDPageContentStream cs, Booking booking) throws IOException {
        fill(cs, PRIMARY, 0, PAGE_HEIGHT - 138, PAGE_WIDTH, 138);
        fill(cs, ACCENT, 0, PAGE_HEIGHT - 142, PAGE_WIDTH, 4);

        // Simple aircraft mark drawn with vector shapes.
        cs.setNonStrokingColor(1f, 1f, 1f);
        cs.moveTo(44, 786);
        cs.lineTo(66, 793);
        cs.lineTo(60, 780);
        cs.lineTo(70, 773);
        cs.lineTo(52, 776);
        cs.lineTo(44, 766);
        cs.closePath();
        cs.fill();

        text(cs, bold, 27, 82, 782, "AeroReserve");
        text(cs, regular, 9, 83, 764, "ADVANCED FLIGHT RESERVATION  |  ELECTRONIC TICKET");
        text(cs, regular, 9, 44, 738, "This is your official e-ticket. Present it at check-in.");

        fill(cs, 1f, 1f, 1f, 420, 744, 132, 68);
        text(cs, regular, 7, 432, 797, "BOOKING REFERENCE / PNR");
        text(cs, bold, 23, 432, 770, booking.getPnr());
        text(cs, bold, 8, 432, 753, booking.getStatusLabel().toUpperCase());
    }

    private float drawJourney(PDPageContentStream cs, Booking booking, float y) throws IOException {
        fill(cs, PRIMARY_LIGHT, 36, y - 118, PAGE_WIDTH - 72, 118);
        text(cs, bold, 9, 52, y - 18, "JOURNEY DETAILS");
        text(cs, bold, 8, PAGE_WIDTH - 174, y - 18, "FLIGHT");

        text(cs, bold, 31, 52, y - 55, booking.getFlight().getOriginCode());
        text(cs, regular, 10, 52, y - 72, safe(booking.getFlight().getOriginCity()));
        text(cs, regular, 10, 52, y - 86, safe(booking.getFlight().getOrigin().getCountry()));

        text(cs, bold, 22, 150, y - 55, "\u2192");
        text(cs, regular, 8, 142, y - 75, Formats.duration(booking.getFlight().getDurationMinutes()));
        text(cs, regular, 8, 142, y - 87, "NON-STOP");

        text(cs, bold, 31, 226, y - 55, booking.getFlight().getDestinationCode());
        text(cs, regular, 10, 226, y - 72, safe(booking.getFlight().getDestinationCity()));
        text(cs, regular, 10, 226, y - 86, safe(booking.getFlight().getDestination().getCountry()));

        text(cs, bold, 10, 345, y - 42, booking.getFlightNumber());
        text(cs, regular, 9, 345, y - 58, safe(booking.getFlight().getAirline()));
        text(cs, regular, 9, 345, y - 74, Formats.dateWithDay(booking.getDepartureTime()));
        text(cs, regular, 9, 345, y - 90,
                Formats.time(booking.getDepartureTime()) + "  -  "
                        + Formats.time(booking.getFlight().getArrivalTime())
                        + (booking.getFlight().arrivesNextDay() ? " (+1 day)" : ""));

        text(cs, bold, 8, 455, y - 42, "CABIN");
        text(cs, regular, 9, 455, y - 58, cabinSummary(booking));
        text(cs, bold, 8, 455, y - 78, "PASSENGERS");
        text(cs, regular, 9, 455, y - 94, String.valueOf(booking.getPassengerCount()));
        text(cs, bold, 8, 530, y - 42, "SEATS");
        text(cs, regular, 9, 530, y - 58, truncate(booking.getSeatNumbers(), 10));
        return y - 132;
    }

    private float drawPassengers(PDPageContentStream cs, Booking booking, float y) throws IOException {
        text(cs, bold, 10, 36, y, "PASSENGER DETAILS");
        y -= 18;
        fill(cs, PRIMARY, 36, y - 16, PAGE_WIDTH - 72, 16);
        text(cs, bold, 7.5f, 44, y - 11, "PASSENGER");
        text(cs, bold, 7.5f, 250, y - 11, "AGE / GENDER");
        text(cs, bold, 7.5f, 340, y - 11, "SEAT");
        text(cs, bold, 7.5f, 400, y - 11, "CABIN");
        textRight(cs, bold, 7.5f, PAGE_WIDTH - 44, y - 11, "FARE");
        y -= 16;

        List<Passenger> passengers = booking.getPassengers();
        for (int i = 0; i < passengers.size(); i++) {
            Passenger passenger = passengers.get(i);
            if (i % 2 == 0) {
                fill(cs, 0.973f, 0.98f, 0.992f, 36, y - 17, PAGE_WIDTH - 72, 17);
            }
            text(cs, bold, 8.5f, 44, y - 12, truncate(passenger.getFullName(), 32));
            text(cs, regular, 8.5f, 250, y - 12, passenger.getAge() + " / " + passenger.getGender().getLabel());
            text(cs, bold, 8.5f, 340, y - 12, passenger.getSeatNumber() == null ? "-" : passenger.getSeatNumber());
            text(cs, regular, 8.5f, 400, y - 12,
                    passenger.getSeatClass() == null ? "-" : passenger.getSeatClass().getLabel());
            textRight(cs, regular, 8.5f, PAGE_WIDTH - 44, y - 12,
                    Formats.moneyPlain(passenger.getTicketPrice()));
            y -= 17;
        }
        line(cs, 0.86f, 0.89f, 0.93f, 36, y - 4, PAGE_WIDTH - 36, y - 4);
        return y - 8;
    }

    private float drawAddOns(PDPageContentStream cs, Booking booking, float y) throws IOException {
        text(cs, bold, 10, 36, y, "ADDITIONAL SERVICES");
        y -= 18;
        if (booking.getAddOns().isEmpty()) {
            text(cs, regular, 8.5f, 44, y - 10, "No optional services selected.");
            return y - 22;
        }
        for (BookingAddOn addOn : booking.getAddOns()) {
            text(cs, regular, 8.5f, 44, y - 10,
                    truncate(addOn.getAddOnName(), 48) + "  x" + addOn.getQuantity());
            textRight(cs, regular, 8.5f, PAGE_WIDTH - 44, y - 10, Formats.moneyPlain(addOn.getAmount()));
            y -= 15;
        }
        return y - 6;
    }

    private float drawFareSummary(PDPageContentStream cs, Booking booking, float y) throws IOException {
        fill(cs, 0.965f, 0.973f, 0.984f, 300, y - 92, PAGE_WIDTH - 336, 96);
        text(cs, regular, 8.5f, 312, y - 17, "Base fare");
        textRight(cs, regular, 8.5f, PAGE_WIDTH - 48, y - 17, Formats.moneyPlain(booking.getBaseFare()));
        text(cs, regular, 8.5f, 312, y - 34, "Taxes, fees & surcharges");
        textRight(cs, regular, 8.5f, PAGE_WIDTH - 48, y - 34, Formats.moneyPlain(booking.getTaxes()));
        text(cs, regular, 8.5f, 312, y - 51, "Additional services");
        textRight(cs, regular, 8.5f, PAGE_WIDTH - 48, y - 51, Formats.moneyPlain(booking.getAddOnTotal()));
        line(cs, 0.8f, 0.84f, 0.89f, 312, y - 60, PAGE_WIDTH - 48, y - 60);
        text(cs, bold, 10, 312, y - 76, "TOTAL PAID");
        textRight(cs, bold, 12, PAGE_WIDTH - 48, y - 77, "INR " + Formats.moneyPlain(booking.getTotalAmount()));
        text(cs, regular, 7.5f, 36, y - 76, "Fare rules: refundable as per the cancellation policy.");
        return y - 100;
    }

    private float drawPayment(PDPageContentStream cs, Booking booking, float y) throws IOException {
        text(cs, bold, 9, 36, y, "PAYMENT & CONTACT");
        text(cs, regular, 8.5f, 36, y - 16,
                booking.getPayment() == null ? "Simulated payment"
                        : booking.getPayment().getMethodLabel() + "  |  "
                        + booking.getPayment().getMaskedDetail() + "  |  "
                        + booking.getPayment().getStatus().getLabel());
        text(cs, regular, 8.5f, 36, y - 31,
                "Contact: " + safe(booking.getContactEmail()) + "  |  " + safe(booking.getContactPhone()));
        if (booking.getPayment() != null && booking.getPayment().getTransactionRef() != null) {
            text(cs, regular, 7.5f, 36, y - 45,
                    "Transaction reference: " + booking.getPayment().getTransactionRef());
        }
        text(cs, regular, 8.5f, 36, y - 63,
                "Ticket issued: " + DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")
                        .format(java.time.LocalDateTime.now()));
        return y - 78;
    }

    private void drawFooter(PDPageContentStream cs, Booking booking, float y) throws IOException {
        float footerY = Math.max(y - 10, 92);
        line(cs, 0.86f, 0.89f, 0.93f, 36, footerY, PAGE_WIDTH - 36, footerY);
        text(cs, bold, 7.5f, 36, footerY - 14, "IMPORTANT");
        text(cs, regular, 7.5f, 36, footerY - 26,
                "Please arrive at the airport at least 2 hours before departure. Carry a valid photo ID.");
        text(cs, regular, 7.5f, 36, footerY - 37,
                "This e-ticket is a simulated document produced by the AeroReserve academic project.");
        text(cs, regular, 7.5f, 36, footerY - 48,
                "AeroReserve support: support@aeroreserve.local  |  +91 1800 000 000");

        // Decorative barcode derived from the PNR.
        drawBarcode(cs, booking.getPnr(), 36, footerY - 80, 132, 18);
        text(cs, regular, 6.5f, 36, footerY - 88, booking.getPnr());
        textRight(cs, regular, 7, PAGE_WIDTH - 36, footerY - 14, "AeroReserve \u2022 v" + AppConfig.version());
    }

    private void drawBarcode(PDPageContentStream cs, String pnr, float x, float y,
                             float width, float height) throws IOException {
        cs.setNonStrokingColor(0.1f, 0.13f, 0.18f);
        int hash = pnr.hashCode();
        float barX = x;
        int index = 0;
        while (barX < x + width) {
            int value = ((hash >> (index % 24)) & 0x7) + 1;
            float barWidth = 0.8f + (value % 3);
            if (index % 2 == 0) {
                cs.addRect(barX, y, barWidth, height);
            }
            barX += barWidth + 1.2f;
            index++;
            if (index % 7 == 0) {
                barX += 1.4f;
            }
        }
        cs.fill();
    }

    private String cabinSummary(Booking booking) {
        return booking.getPassengers().stream()
                .map(Passenger::getSeatClass)
                .filter(java.util.Objects::nonNull)
                .map(Enum::name)
                .distinct()
                .collect(java.util.stream.Collectors.joining(" / "));
    }

    private void text(PDPageContentStream cs, PDType1Font font, float size, float x, float y,
                      String value) throws IOException {
        cs.beginText();
        cs.setFont(font, size);
        cs.setNonStrokingColor(TEXT[0], TEXT[1], TEXT[2]);
        cs.newLineAtOffset(x, y);
        cs.showText(pdfSafe(value));
        cs.endText();
    }

    private void textRight(PDPageContentStream cs, PDType1Font font, float size, float rightX,
                           float y, String value) throws IOException {
        String safeValue = pdfSafe(value);
        float width = font.getStringWidth(safeValue) / 1000f * size;
        text(cs, font, size, rightX - width, y, safeValue);
    }

    private void fill(PDPageContentStream cs, float[] color, float x, float y,
                      float width, float height) throws IOException {
        cs.setNonStrokingColor(color[0], color[1], color[2]);
        cs.addRect(x, y, width, height);
        cs.fill();
    }

    private void fill(PDPageContentStream cs, float r, float g, float b, float x, float y,
                      float width, float height) throws IOException {
        cs.setNonStrokingColor(r, g, b);
        cs.addRect(x, y, width, height);
        cs.fill();
    }

    private void line(PDPageContentStream cs, float r, float g, float b,
                      float x1, float y1, float x2, float y2) throws IOException {
        cs.setStrokingColor(r, g, b);
        cs.setLineWidth(0.6f);
        cs.moveTo(x1, y1);
        cs.lineTo(x2, y2);
        cs.stroke();
    }

    private String truncate(String value, int max) {
        if (value == null) return "-";
        return value.length() <= max ? value : value.substring(0, max - 1) + ".";
    }

    /**
     * Helvetica only supports WinAnsi; replace typographic glyphs so PDF generation never fails.
     */
    private String pdfSafe(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("\u20B9", "INR ")
                .replace("\u2192", "->")
                .replace("\u2022", "-")
                .replace("\u2026", "...")
                .replace("\u2013", "-")
                .replace("\u2014", "-")
                .replace("\u2019", "'")
                .replaceAll("[^\\x20-\\x7E]", "?");
    }

    private String safe(String value) {
        return value == null ? "-" : value;
    }
}
