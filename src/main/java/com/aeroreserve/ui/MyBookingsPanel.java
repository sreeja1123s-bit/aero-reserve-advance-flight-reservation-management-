package com.aeroreserve.ui;

import com.aeroreserve.AppContext;
import com.aeroreserve.controller.BookingController;
import com.aeroreserve.model.Booking;
import com.aeroreserve.model.BookingStatus;
import com.aeroreserve.model.RefundQuote;
import com.aeroreserve.model.User;
import com.aeroreserve.utils.AppException;
import com.aeroreserve.utils.Formats;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Passenger booking history with PNR search, e-ticket download and cancellation.
 */
public class MyBookingsPanel extends JPanel {

    private final AppContext context;
    private final BookingController controller;
    private final User user;

    private final BookingTableModel model = new BookingTableModel();
    private final JTable table = Ui.table(model);
    private final JTextField pnrField = Ui.textField("Enter a PNR, e.g. AR7K2Q");
    private final JButton cancelButton = Ui.dangerButton("Cancel booking");
    private final JLabel summaryLabel = Ui.muted(" ");

    public MyBookingsPanel(AppContext context) {
        this.context = context;
        this.controller = context.getBookingController();
        this.user = context.requireUser();

        setLayout(new BorderLayout(0, 18));
        setBackground(Theme.BG);
        setBorder(new EmptyBorder(24, 28, 24, 28));

        add(buildHeader(), BorderLayout.NORTH);
        add(buildCard(), BorderLayout.CENTER);
        refresh();
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        JLabel eyebrow = Ui.label("YOUR TRIPS", Theme.bold(10.5f), Theme.ACCENT);
        eyebrow.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel title = Ui.title("My bookings");
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel subtitle = Ui.muted("Review itineraries, download e-tickets or cancel a reservation.");
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        text.add(eyebrow);
        text.add(Box.createRigidArea(new Dimension(0, 5)));
        text.add(title);
        text.add(Box.createRigidArea(new Dimension(0, 4)));
        text.add(subtitle);
        header.add(text, BorderLayout.WEST);
        return header;
    }

    private JPanel buildCard() {
        JPanel card = Ui.card(new BorderLayout(0, 12));

        JPanel toolbar = new JPanel(new BorderLayout(10, 0));
        toolbar.setOpaque(false);

        JPanel search = new JPanel();
        search.setOpaque(false);
        search.setLayout(new BoxLayout(search, BoxLayout.X_AXIS));
        pnrField.setMaximumSize(new Dimension(250, 38));
        pnrField.setPreferredSize(new Dimension(250, 38));
        JButton find = Ui.secondaryButton("Find PNR");
        find.addActionListener(e -> findPnr());
        pnrField.addActionListener(e -> findPnr());
        search.add(pnrField);
        search.add(Box.createRigidArea(new Dimension(8, 0)));
        search.add(find);
        toolbar.add(search, BorderLayout.WEST);

        JPanel actions = new JPanel();
        actions.setOpaque(false);
        actions.setLayout(new BoxLayout(actions, BoxLayout.X_AXIS));
        JButton refresh = Ui.ghostButton("Refresh");
        refresh.addActionListener(e -> refresh());
        JButton view = Ui.secondaryButton("View details");
        view.addActionListener(e -> openSelected());
        JButton ticket = Ui.secondaryButton("E-ticket PDF");
        ticket.addActionListener(e -> downloadTicket());
        cancelButton.addActionListener(e -> cancelSelected());
        actions.add(refresh);
        actions.add(Box.createRigidArea(new Dimension(6, 0)));
        actions.add(view);
        actions.add(Box.createRigidArea(new Dimension(6, 0)));
        actions.add(ticket);
        actions.add(Box.createRigidArea(new Dimension(6, 0)));
        actions.add(cancelButton);
        toolbar.add(actions, BorderLayout.EAST);
        card.add(toolbar, BorderLayout.NORTH);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getColumnModel().getColumn(6).setCellRenderer(Ui.statusRenderer());
        table.getColumnModel().getColumn(0).setPreferredWidth(100);
        table.getColumnModel().getColumn(1).setPreferredWidth(190);
        table.getColumnModel().getColumn(2).setPreferredWidth(95);
        table.getColumnModel().getColumn(3).setPreferredWidth(170);
        table.getColumnModel().getColumn(7).setPreferredWidth(110);
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                if (event.getClickCount() == 2) {
                    openSelected();
                }
            }
        });
        table.getSelectionModel().addListSelectionListener(event -> updateButtons());
        JScrollPane scroll = Ui.tableScroll(table);
        scroll.getViewport().setBackground(Theme.CARD);
        card.add(scroll, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        summaryLabel.setBorder(new EmptyBorder(2, 2, 0, 2));
        footer.add(summaryLabel, BorderLayout.WEST);
        JLabel tip = Ui.small("Tip: double-click a booking to open it.");
        footer.add(tip, BorderLayout.EAST);
        card.add(footer, BorderLayout.SOUTH);
        return card;
    }

    public void refresh() {
        try {
            List<Booking> bookings = controller.listUserBookings(user);
            model.setBookings(bookings);
            summaryLabel.setText(bookings.size() + " booking" + (bookings.size() == 1 ? "" : "s")
                    + " on this account");
            updateButtons();
        } catch (RuntimeException e) {
            summaryLabel.setText("Could not load bookings: " + e.getMessage());
        }
    }

    private void updateButtons() {
        Booking booking = selected();
        boolean hasSelection = booking != null;
        cancelButton.setEnabled(hasSelection && booking.getStatus() == BookingStatus.PENDING_PAYMENT
                || hasSelection && booking.getStatus() == BookingStatus.CONFIRMED);
    }

    private Booking selected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            return null;
        }
        return model.get(table.convertRowIndexToModel(row));
    }

    private void openSelected() {
        Booking booking = selected();
        if (booking == null) {
            Ui.showInfo(this, "Select a booking first.");
            return;
        }
        openDetails(booking);
    }

    private void openDetails(Booking booking) {
        BookingDetailsDialog dialog = new BookingDetailsDialog(
                SwingUtilities.getWindowAncestor(this), context, booking, false, this::refresh);
        dialog.setVisible(true);
    }

    private void findPnr() {
        String pnr = pnrField.getText();
        if (pnr == null || pnr.isBlank()) {
            Ui.showError(this, "Enter a PNR to search.");
            return;
        }
        try {
            Booking booking = controller.findByPnr(pnr.trim(), user, false);
            model.setBookings(List.of(booking));
            summaryLabel.setText("Showing booking " + booking.getPnrDisplay());
            openDetails(booking);
        } catch (AppException e) {
            Ui.showError(this, e.getMessage());
        }
    }

    private void downloadTicket() {
        Booking booking = selected();
        if (booking == null) {
            Ui.showInfo(this, "Select a booking first.");
            return;
        }
        if (!booking.isConfirmed()) {
            Ui.showError(this, "An e-ticket is available only after payment is confirmed.");
            return;
        }
        try {
            Path path = controller.generateTicket(booking);
            Ui.openPath(this, path);
        } catch (AppException e) {
            Ui.showError(this, e.getMessage());
        }
    }

    private void cancelSelected() {
        Booking booking = selected();
        if (booking == null) {
            Ui.showInfo(this, "Select a booking first.");
            return;
        }
        cancelBooking(booking);
    }

    private void cancelBooking(Booking booking) {
        String message;
        if (booking.getStatus() == BookingStatus.PENDING_PAYMENT) {
            message = "This booking is awaiting payment. Cancelling it will release the held seats "
                    + "immediately. Continue?";
        } else {
            RefundQuote quote = controller.previewRefund(booking);
            message = quote.allowed() ? quote.message() + "\n\nCancel booking "
                    + booking.getPnrDisplay() + "?" : quote.message();
            if (!quote.allowed()) {
                Ui.showInfo(this, quote.message());
                return;
            }
        }
        if (!Ui.confirm(this, "Cancel booking", message)) {
            return;
        }
        String reason = Ui.input(this, "Cancellation reason",
                "Tell us why you are cancelling (optional):", "Change of travel plans");
        try {
            Booking cancelled = controller.cancel(booking.getId(), user,
                    reason == null || reason.isBlank() ? "Cancelled by passenger" : reason, false);
            if (cancelled.isConfirmed() && cancelled.getCancellation() != null) {
                Ui.showSuccess(this, "Booking " + cancelled.getPnrDisplay() + " cancelled.\n"
                        + "Refund: " + Formats.money(cancelled.getRefundAmount()));
            } else {
                Ui.showSuccess(this, "Booking " + cancelled.getPnrDisplay() + " cancelled.");
            }
            try {
                controller.sendCancellation(cancelled);
            } catch (AppException ignored) {
                // Notification is simulated and must never block a cancellation.
            }
            refresh();
        } catch (AppException e) {
            Ui.showError(this, e.getMessage());
        }
    }

    /**
     * Table model over the current user's bookings.
     */
    private static final class BookingTableModel extends AbstractTableModel {

        private final String[] columns = {"PNR", "Route", "Flight", "Departure",
                "Passengers", "Seats", "Status", "Total"};
        private final List<Booking> bookings = new ArrayList<>();

        void setBookings(List<Booking> bookings) {
            this.bookings.clear();
            if (bookings != null) {
                this.bookings.addAll(bookings);
            }
            fireTableDataChanged();
        }

        Booking get(int row) {
            return bookings.get(row);
        }

        @Override
        public int getRowCount() {
            return bookings.size();
        }

        @Override
        public int getColumnCount() {
            return columns.length;
        }

        @Override
        public String getColumnName(int column) {
            return columns[column];
        }

        @Override
        public Class<?> getColumnClass(int column) {
            if (column == 6) return BookingStatus.class;
            if (column == 4) return Integer.class;
            return Object.class;
        }

        @Override
        public Object getValueAt(int row, int column) {
            Booking booking = bookings.get(row);
            LocalDateTime departure = booking.getDepartureTime();
            return switch (column) {
                case 0 -> booking.getPnrDisplay();
                case 1 -> booking.getRoute();
                case 2 -> booking.getFlightNumber();
                case 3 -> departure == null ? "-" : Formats.date(departure) + "  " + Formats.time(departure);
                case 4 -> booking.getPassengerCount();
                case 5 -> booking.getSeatNumbers();
                case 6 -> booking.getStatus();
                case 7 -> Formats.money(booking.getTotalAmount());
                default -> "";
            };
        }
    }
}
