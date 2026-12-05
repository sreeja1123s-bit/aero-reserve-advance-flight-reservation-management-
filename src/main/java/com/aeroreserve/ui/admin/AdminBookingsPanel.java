package com.aeroreserve.ui.admin;

import com.aeroreserve.AppContext;
import com.aeroreserve.controller.AdminController;
import com.aeroreserve.model.Booking;
import com.aeroreserve.model.BookingStatus;
import com.aeroreserve.model.RefundQuote;
import com.aeroreserve.ui.BookingDetailsDialog;
import com.aeroreserve.ui.Refreshable;
import com.aeroreserve.ui.Theme;
import com.aeroreserve.ui.Ui;
import com.aeroreserve.utils.Formats;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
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
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Administrator booking register with search, status filter, cancellation and CSV export.
 */
public class AdminBookingsPanel extends JPanel implements Refreshable {

    private final AppContext context;
    private final AdminController controller;
    private final BookingTableModel model = new BookingTableModel();
    private final JTable table = Ui.table(model);
    private final JTextField searchField = Ui.textField("PNR, customer, flight or route");
    private final JComboBox<String> statusFilter = Ui.combo();
    private final JLabel summary = Ui.muted(" ");

    public AdminBookingsPanel(AppContext context) {
        this.context = context;
        this.controller = context.getAdminController();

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
        JLabel eyebrow = Ui.label("RESERVATIONS", Theme.bold(10.5f), Theme.ACCENT);
        JLabel title = Ui.title("Booking register");
        JLabel subtitle = Ui.muted("Search reservations, inspect passengers and process cancellations.");
        eyebrow.setAlignmentX(Component.LEFT_ALIGNMENT);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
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

        JPanel filters = new JPanel();
        filters.setOpaque(false);
        filters.setLayout(new BoxLayout(filters, BoxLayout.X_AXIS));
        searchField.setMaximumSize(new Dimension(280, 38));
        searchField.setPreferredSize(new Dimension(280, 38));
        searchField.addActionListener(e -> refresh());
        statusFilter.setMaximumSize(new Dimension(170, 38));
        statusFilter.setPreferredSize(new Dimension(170, 38));
        statusFilter.addItem("All statuses");
        for (BookingStatus status : BookingStatus.values()) {
            statusFilter.addItem(status.getLabel());
        }
        statusFilter.addActionListener(e -> refresh());
        JButton apply = Ui.secondaryButton("Apply");
        apply.addActionListener(e -> refresh());
        filters.add(searchField);
        filters.add(Box.createRigidArea(new Dimension(8, 0)));
        filters.add(statusFilter);
        filters.add(Box.createRigidArea(new Dimension(8, 0)));
        filters.add(apply);
        toolbar.add(filters, BorderLayout.WEST);

        JPanel actions = new JPanel();
        actions.setOpaque(false);
        actions.setLayout(new BoxLayout(actions, BoxLayout.X_AXIS));
        JButton refresh = Ui.ghostButton("Refresh");
        refresh.addActionListener(e -> refresh());
        JButton view = Ui.secondaryButton("View details");
        view.addActionListener(e -> openSelected());
        JButton cancel = Ui.dangerButton("Cancel booking");
        cancel.addActionListener(e -> cancelSelected());
        JButton export = Ui.secondaryButton("Export CSV");
        export.addActionListener(e -> exportCsv());
        actions.add(refresh);
        actions.add(Box.createRigidArea(new Dimension(6, 0)));
        actions.add(view);
        actions.add(Box.createRigidArea(new Dimension(6, 0)));
        actions.add(cancel);
        actions.add(Box.createRigidArea(new Dimension(6, 0)));
        actions.add(export);
        toolbar.add(actions, BorderLayout.EAST);
        card.add(toolbar, BorderLayout.NORTH);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getColumnModel().getColumn(7).setCellRenderer(Ui.statusRenderer());
        table.getColumnModel().getColumn(0).setPreferredWidth(95);
        table.getColumnModel().getColumn(1).setPreferredWidth(150);
        table.getColumnModel().getColumn(2).setPreferredWidth(85);
        table.getColumnModel().getColumn(3).setPreferredWidth(190);
        table.getColumnModel().getColumn(7).setPreferredWidth(100);
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent event) {
                if (event.getClickCount() == 2) {
                    openSelected();
                }
            }
        });
        JScrollPane scroll = Ui.tableScroll(table);
        scroll.getViewport().setBackground(Theme.CARD);
        card.add(scroll, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        summary.setBorder(new EmptyBorder(2, 2, 0, 2));
        footer.add(summary, BorderLayout.WEST);
        footer.add(Ui.small("Double-click a row for full details."), BorderLayout.EAST);
        card.add(footer, BorderLayout.SOUTH);
        return card;
    }

    @Override
    public void refresh() {
        try {
            BookingStatus status = statusFilter.getSelectedIndex() <= 0 ? null
                    : BookingStatus.values()[statusFilter.getSelectedIndex() - 1];
            List<Booking> bookings = controller.bookings(searchField.getText(), status);
            model.setData(bookings);
            summary.setText(bookings.size() + " booking" + (bookings.size() == 1 ? "" : "s")
                    + " shown");
        } catch (RuntimeException e) {
            summary.setText("Could not load bookings: " + e.getMessage());
        }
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
        BookingDetailsDialog dialog = new BookingDetailsDialog(
                SwingUtilities.getWindowAncestor(this), context, booking, true, this::refresh);
        dialog.setVisible(true);
    }

    private void cancelSelected() {
        Booking booking = selected();
        if (booking == null) {
            Ui.showInfo(this, "Select a booking first.");
            return;
        }
        if (booking.getStatus() == BookingStatus.CANCELLED) {
            Ui.showInfo(this, "This booking is already cancelled.");
            return;
        }
        String message;
        if (booking.getStatus() == BookingStatus.PENDING_PAYMENT) {
            message = "This booking is awaiting payment. Cancelling releases the held seats.";
        } else {
            RefundQuote quote = context.getBookingController().previewRefund(booking);
            if (!quote.allowed()) {
                Ui.showInfo(this, quote.message());
                return;
            }
            message = quote.message() + "\n\nCancel " + booking.getPnrDisplay() + "?";
        }
        if (!Ui.confirm(this, "Cancel booking", message)) {
            return;
        }
        String reason = Ui.input(this, "Cancellation reason",
                "Reason for cancelling this booking:", "Cancelled by administrator");
        try {
            Booking cancelled = context.getBookingController().cancel(booking.getId(),
                    context.requireUser(), reason, true);
            Ui.showSuccess(this, "Booking " + cancelled.getPnrDisplay() + " cancelled."
                    + (cancelled.getRefundAmount().signum() > 0
                    ? "\nRefund: " + Formats.money(cancelled.getRefundAmount()) : ""));
            refresh();
        } catch (RuntimeException e) {
            Ui.showError(this, e.getMessage());
        }
    }

    private void exportCsv() {
        try {
            Path path = controller.exportBookingsCsv(null);
            Ui.openPath(this, path);
        } catch (RuntimeException e) {
            Ui.showError(this, e.getMessage());
        }
    }

    private static final class BookingTableModel extends AbstractTableModel {

        private final String[] columns = {"PNR", "Customer", "Flight", "Route & departure",
                "Passengers", "Seats", "Total", "Status"};
        private final List<Booking> rows = new ArrayList<>();

        void setData(List<Booking> data) {
            rows.clear();
            if (data != null) {
                rows.addAll(data);
            }
            fireTableDataChanged();
        }

        Booking get(int row) {
            return rows.get(row);
        }

        @Override
        public int getRowCount() {
            return rows.size();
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
            if (column == 7) return BookingStatus.class;
            if (column == 4) return Integer.class;
            return Object.class;
        }

        @Override
        public Object getValueAt(int row, int column) {
            Booking booking = rows.get(row);
            LocalDateTime departure = booking.getDepartureTime();
            return switch (column) {
                case 0 -> booking.getPnrDisplay();
                case 1 -> booking.getCustomerName();
                case 2 -> booking.getFlightNumber();
                case 3 -> booking.getRoute() + (departure == null ? ""
                        : "\n" + Formats.date(departure) + "  " + Formats.time(departure));
                case 4 -> booking.getPassengerCount();
                case 5 -> booking.getSeatNumbers();
                case 6 -> Formats.money(booking.getTotalAmount());
                case 7 -> booking.getStatus();
                default -> "";
            };
        }
    }
}
