package com.aeroreserve.ui;

import com.aeroreserve.AppContext;
import com.aeroreserve.controller.BookingController;
import com.aeroreserve.model.Booking;
import com.aeroreserve.model.BookingAddOn;
import com.aeroreserve.model.BookingStatus;
import com.aeroreserve.model.Passenger;
import com.aeroreserve.model.RefundQuote;
import com.aeroreserve.ui.components.GradientPanel;
import com.aeroreserve.ui.components.PillLabel;
import com.aeroreserve.ui.components.RoundedPanel;
import com.aeroreserve.utils.AppException;
import com.aeroreserve.utils.Formats;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import javax.swing.border.EmptyBorder;
import javax.swing.text.html.HTMLEditorKit;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Window;
import java.nio.file.Path;
import java.util.stream.Collectors;

/**
 * Read-only booking detail view with e-ticket and cancellation actions.
 */
public class BookingDetailsDialog extends JDialog {

    private final AppContext context;
    private final Booking booking;
    private final boolean admin;
    private final Runnable onChanged;
    private final BookingController controller;

    public BookingDetailsDialog(Window owner, AppContext context, Booking booking,
                                boolean admin, Runnable onChanged) {
        super(owner, "Booking " + booking.getPnrDisplay(), ModalityType.APPLICATION_MODAL);
        this.context = context;
        this.booking = booking;
        this.admin = admin;
        this.onChanged = onChanged;
        this.controller = context.getBookingController();

        setSize(820, 760);
        setMinimumSize(new Dimension(720, 620));
        setLocationRelativeTo(owner);
        setLayout(new BorderLayout());
        getContentPane().setBackground(Theme.BG);

        add(buildHeader(), BorderLayout.NORTH);
        add(buildContent(), BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);
    }

    private JPanel buildHeader() {
        GradientPanel header = GradientPanel.hero(new BorderLayout());
        header.setBorder(new EmptyBorder(20, 24, 20, 24));

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        JLabel pnrCaption = Ui.label("BOOKING REFERENCE / PNR", Theme.bold(9.5f),
                new Color(0xB9D9F7));
        JLabel pnr = Ui.label(booking.getPnrDisplay(), Theme.bold(28), Color.WHITE);
        JLabel route = Ui.label(booking.getRoute() + "  \u00B7  " + booking.getFlightNumber(),
                Theme.regular(12.5f), new Color(0xD7E9FA));
        pnrCaption.setAlignmentX(Component.LEFT_ALIGNMENT);
        pnr.setAlignmentX(Component.LEFT_ALIGNMENT);
        route.setAlignmentX(Component.LEFT_ALIGNMENT);
        left.add(pnrCaption);
        left.add(Box.createRigidArea(new Dimension(0, 4)));
        left.add(pnr);
        left.add(Box.createRigidArea(new Dimension(0, 4)));
        left.add(route);
        header.add(left, BorderLayout.WEST);

        Color[] colors = Ui.bookingStatusColors(booking.getStatus());
        PillLabel status = new PillLabel(booking.getStatusLabel(), colors[0], colors[1]);
        status.setFont(Theme.bold(11));
        JPanel right = new JPanel();
        right.setOpaque(false);
        right.setLayout(new BoxLayout(right, BoxLayout.Y_AXIS));
        status.setAlignmentX(Component.RIGHT_ALIGNMENT);
        JLabel customer = Ui.label(booking.getCustomerName(), Theme.bold(12),
                Color.WHITE);
        customer.setAlignmentX(Component.RIGHT_ALIGNMENT);
        right.add(status);
        right.add(Box.createRigidArea(new Dimension(0, 8)));
        right.add(customer);
        header.add(right, BorderLayout.EAST);
        return header;
    }

    private JPanel buildContent() {
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.setBorder(new EmptyBorder(16, 24, 8, 24));

        RoundedPanel card = new RoundedPanel(new BorderLayout(), Color.WHITE, 18, true);
        card.setBorder(new EmptyBorder(20, 22, 20, 22));

        JTextPane pane = new JTextPane();
        pane.setEditable(false);
        pane.setOpaque(false);
        pane.setEditorKit(new HTMLEditorKit());
        pane.setText(buildHtml());
        pane.setCaretPosition(0);
        JScrollPane scroll = Ui.scroll(pane);
        card.add(scroll, BorderLayout.CENTER);
        wrapper.add(card, BorderLayout.CENTER);
        return wrapper;
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new BorderLayout(10, 0));
        footer.setOpaque(false);
        footer.setBorder(new EmptyBorder(0, 24, 20, 24));

        JButton close = Ui.ghostButton("Close");
        close.addActionListener(e -> dispose());
        footer.add(close, BorderLayout.WEST);

        JPanel actions = new JPanel();
        actions.setOpaque(false);
        actions.setLayout(new BoxLayout(actions, BoxLayout.X_AXIS));

        if (booking.isConfirmed()) {
            JButton ticket = Ui.secondaryButton("Download e-ticket");
            ticket.addActionListener(e -> downloadTicket());
            actions.add(ticket);
            actions.add(Box.createRigidArea(new Dimension(8, 0)));
        }

        if (booking.getStatus() == BookingStatus.CONFIRMED
                || booking.getStatus() == BookingStatus.PENDING_PAYMENT) {
            JButton cancel = Ui.dangerButton(booking.getStatus() == BookingStatus.PENDING_PAYMENT
                    ? "Release seats" : "Cancel booking");
            cancel.addActionListener(e -> cancelBooking());
            actions.add(cancel);
        }
        footer.add(actions, BorderLayout.EAST);
        return footer;
    }

    private void downloadTicket() {
        try {
            Path path = controller.generateTicket(booking);
            Ui.openPath(this, path);
        } catch (AppException e) {
            Ui.showError(this, e.getMessage());
        }
    }

    private void cancelBooking() {
        String message = booking.getStatus() == BookingStatus.PENDING_PAYMENT
                ? "This booking is awaiting payment. Releasing it will free the held seats. Continue?"
                : null;
        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            RefundQuote quote = controller.previewRefund(booking);
            if (!quote.allowed()) {
                Ui.showInfo(this, quote.message());
                return;
            }
            message = quote.message() + "\n\nCancel booking " + booking.getPnrDisplay() + "?";
        }
        if (!Ui.confirm(this, "Cancel booking", message)) {
            return;
        }
        String reason = Ui.input(this, "Cancellation reason",
                "Tell us why this booking is being cancelled (optional):",
                admin ? "Cancelled by administrator" : "Change of travel plans");
        try {
            Booking cancelled = controller.cancel(booking.getId(), context.requireUser(),
                    reason == null || reason.isBlank() ? "Cancelled" : reason, admin);
            if (cancelled.getCancellation() != null) {
                Ui.showSuccess(this, "Booking cancelled. Refund of "
                        + Formats.money(cancelled.getRefundAmount()) + " will be processed.");
            } else {
                Ui.showSuccess(this, "Booking cancelled and seats released.");
            }
            try {
                controller.sendCancellation(cancelled);
            } catch (AppException ignored) {
                // Simulated notification; do not block the cancellation.
            }
            if (onChanged != null) {
                onChanged.run();
            }
            dispose();
        } catch (AppException e) {
            Ui.showError(this, e.getMessage());
        }
    }

    private String buildHtml() {
        StringBuilder html = new StringBuilder();
        html.append("<html><head><style>")
                .append("body{font-family:'Segoe UI',Arial,sans-serif;color:#0f172a;font-size:12px;}")
                .append("h3{color:#0b3c7a;font-size:14px;margin:18px 0 8px 0;}")
                .append("table{width:100%;border-collapse:collapse;}")
                .append("td{padding:6px 4px;border-bottom:1px solid #eef2f7;}")
                .append(".muted{color:#64748b;}")
                .append(".right{text-align:right;}")
                .append(".total{font-size:16px;font-weight:bold;color:#0b3c7a;}")
                .append(".chip{background:#eaf2fc;color:#0b3c7a;padding:3px 8px;border-radius:8px;font-size:11px;}")
                .append("</style></head><body>");

        html.append("<h3 style='margin-top:0'>Itinerary</h3>");
        html.append("<table>");
        html.append(row("Flight", escape(booking.getFlightNumber()) + "  \u00B7  "
                + escape(booking.getFlight() == null ? "" : booking.getFlight().getAirline())));
        html.append(row("Route", escape(booking.getRoute()) + "  ("
                + escape(booking.getFlight() == null ? "" : booking.getFlight().getRouteCodes()) + ")"));
        html.append(row("Departure", Formats.dateWithDay(booking.getDepartureTime()) + "  \u00B7  "
                + Formats.time(booking.getDepartureTime())
                + (booking.getFlight() != null && booking.getFlight().arrivesNextDay()
                ? "  \u00B7  arrives next day" : "")));
        html.append(row("Passengers", String.valueOf(booking.getPassengerCount())));
        html.append(row("Seats", escape(booking.getSeatNumbers())));
        html.append(row("Booked on", Formats.dateTime(booking.getCreatedAt())));
        html.append("</table>");

        html.append("<h3>Passengers</h3>");
        html.append("<table><tr class='muted'><td>Name</td><td>Age</td><td>Seat</td><td>Cabin</td>"
                + "<td class='right'>Fare</td></tr>");
        for (Passenger passenger : booking.getPassengers()) {
            html.append("<tr><td><b>").append(escape(passenger.getFullName())).append("</b></td>")
                    .append("<td>").append(passenger.getAge()).append("</td>")
                    .append("<td>").append(escape(passenger.getSeatNumber() == null
                            ? "-" : passenger.getSeatNumber())).append("</td>")
                    .append("<td>").append(passenger.getSeatClass() == null ? "-"
                            : escape(passenger.getSeatClass().getLabel())).append("</td>")
                    .append("<td class='right'>").append(Formats.money(passenger.getTicketPrice()))
                    .append("</td></tr>");
        }
        html.append("</table>");

        html.append("<h3>Additional services</h3>");
        if (booking.getAddOns().isEmpty()) {
            html.append("<div class='muted'>No optional services selected.</div>");
        } else {
            html.append("<table>");
            for (BookingAddOn addOn : booking.getAddOns()) {
                html.append("<tr><td>").append(escape(addOn.getAddOnName()))
                        .append(" <span class='muted'>x").append(addOn.getQuantity()).append("</span></td>")
                        .append("<td class='right'>").append(Formats.money(addOn.getAmount()))
                        .append("</td></tr>");
            }
            html.append("</table>");
        }

        html.append("<h3>Fare summary</h3>");
        html.append("<table>");
        html.append(row("Base fare", Formats.money(booking.getBaseFare())));
        html.append(row("Taxes, fees &amp; surcharges", Formats.money(booking.getTaxes())));
        html.append(row("Additional services", Formats.money(booking.getAddOnTotal())));
        html.append("<tr><td><b>Total paid</b></td><td class='right total'>")
                .append(Formats.money(booking.getTotalAmount())).append("</td></tr>");
        html.append("</table>");

        html.append("<h3>Payment &amp; contact</h3>");
        html.append("<table>");
        if (booking.getPayment() == null) {
            html.append(row("Payment", "Not paid yet"));
        } else {
            html.append(row("Method", escape(booking.getPayment().getMethodLabel())));
            html.append(row("Reference", escape(booking.getPayment().getMaskedDetail())));
            html.append(row("Status", escape(booking.getPayment().getStatus().getLabel())));
            html.append(row("Transaction", escape(booking.getPayment().getTransactionRef())));
        }
        html.append(row("Contact", escape(booking.getContactEmail()) + "  \u00B7  "
                + escape(booking.getContactPhone())));
        html.append(row("Customer", escape(booking.getCustomerName()) + "  \u00B7  "
                + escape(booking.getCustomerEmail())));
        html.append("</table>");

        if (booking.getCancellation() != null) {
            html.append("<h3>Cancellation</h3><table>");
            html.append(row("Status", escape(booking.getCancellation().getStatus().getLabel())));
            html.append(row("Reason", escape(booking.getCancellation().getReason())));
            html.append(row("Refund", Formats.money(booking.getCancellation().getRefundAmount())));
            html.append(row("Cancellation fee",
                    Formats.money(booking.getCancellation().getCancellationFee())));
            html.append(row("Processed", Formats.dateTime(
                    booking.getCancellation().getProcessedAt())));
            html.append("</table>");
        }

        html.append("<p class='muted' style='margin-top:18px'>This is a simulated reservation "
                + "created for the AeroReserve academic project. No real payment was processed.</p>");
        html.append("</body></html>");
        return html.toString();
    }

    private String row(String label, String value) {
        return "<tr><td class='muted'>" + escape(label) + "</td><td class='right'>"
                + escape(value) + "</td></tr>";
    }

    private String escape(String value) {
        if (value == null) {
            return "-";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
