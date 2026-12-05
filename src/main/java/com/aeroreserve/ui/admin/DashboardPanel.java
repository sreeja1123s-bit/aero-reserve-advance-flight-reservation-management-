package com.aeroreserve.ui.admin;

import com.aeroreserve.AppContext;
import com.aeroreserve.controller.AdminController;
import com.aeroreserve.model.Booking;
import com.aeroreserve.model.BookingStatus;
import com.aeroreserve.model.DashboardStats;
import com.aeroreserve.model.RevenuePoint;
import com.aeroreserve.model.RouteRevenue;
import com.aeroreserve.ui.Refreshable;
import com.aeroreserve.ui.Theme;
import com.aeroreserve.ui.Ui;
import com.aeroreserve.ui.components.BarChartPanel;
import com.aeroreserve.ui.components.GlyphBadge;
import com.aeroreserve.ui.components.RoundedPanel;
import com.aeroreserve.utils.Formats;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Administrator dashboard with key metrics, revenue trend and recent reservations.
 */
public class DashboardPanel extends JPanel implements Refreshable {

    private final AppContext context;
    private final AdminController controller;
    private final Consumer<String> navigate;

    private final JLabel revenueValue = statValue();
    private final JLabel revenueNote = Ui.small(" ");
    private final JLabel confirmedValue = statValue();
    private final JLabel confirmedNote = Ui.small(" ");
    private final JLabel todayValue = statValue();
    private final JLabel todayNote = Ui.small(" ");
    private final JLabel upcomingValue = statValue();
    private final JLabel refundsValue = statValue();
    private final JLabel usersValue = statValue();

    private final BarChartPanel chart = new BarChartPanel();
    private final RouteTableModel routeModel = new RouteTableModel();
    private final RecentTableModel recentModel = new RecentTableModel();
    private final JLabel statusLabel = Ui.small(" ");

    public DashboardPanel(AppContext context, Consumer<String> navigate) {
        this.context = context;
        this.controller = context.getAdminController();
        this.navigate = navigate;

        setLayout(new BorderLayout(0, 16));
        setBackground(Theme.BG);
        setBorder(new EmptyBorder(24, 28, 24, 28));

        add(buildHeader(), BorderLayout.NORTH);
        add(buildBody(), BorderLayout.CENTER);
        refresh();
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);

        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        JLabel eyebrow = Ui.label("ADMINISTRATOR CONSOLE", Theme.bold(10.5f), Theme.ACCENT);
        JLabel title = Ui.title("Operations dashboard");
        JLabel subtitle = Ui.muted("Live booking, revenue and capacity overview.");
        eyebrow.setAlignmentX(Component.LEFT_ALIGNMENT);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        text.add(eyebrow);
        text.add(Box.createRigidArea(new Dimension(0, 5)));
        text.add(title);
        text.add(Box.createRigidArea(new Dimension(0, 4)));
        text.add(subtitle);
        header.add(text, BorderLayout.WEST);

        JPanel actions = new JPanel();
        actions.setOpaque(false);
        actions.setLayout(new BoxLayout(actions, BoxLayout.X_AXIS));
        JButton refresh = Ui.ghostButton("Refresh");
        refresh.addActionListener(e -> refresh());
        JButton export = Ui.secondaryButton("Export CSV report");
        export.addActionListener(e -> exportReport());
        actions.add(refresh);
        actions.add(Box.createRigidArea(new Dimension(8, 0)));
        actions.add(export);
        header.add(actions, BorderLayout.EAST);
        return header;
    }

    private JPanel buildBody() {
        JPanel body = new JPanel(new BorderLayout(0, 14));
        body.setOpaque(false);

        JPanel stats = new JPanel(new GridLayout(2, 3, 12, 12));
        stats.setOpaque(false);
        stats.add(statCard("\u20B9", "Total revenue", Theme.SUCCESS, revenueValue, revenueNote));
        stats.add(statCard("\u2713", "Confirmed bookings", Theme.BLUE, confirmedValue, confirmedNote));
        stats.add(statCard("\u25F7", "Today's bookings", Theme.ACCENT, todayValue, todayNote));
        stats.add(statCard("\u2708", "Upcoming flights", Theme.PRIMARY, upcomingValue,
                Ui.small("Scheduled and on sale")));
        stats.add(statCard("\u21A9", "Total refunds", Theme.GOLD, refundsValue,
                Ui.small("Processed cancellations")));
        stats.add(statCard("\u263A", "Registered users", Theme.MUTED, usersValue,
                Ui.small("Passengers and administrators")));
        stats.setPreferredSize(new Dimension(0, 190));
        body.add(stats, BorderLayout.NORTH);

        JPanel middle = new JPanel(new GridLayout(1, 2, 14, 14));
        middle.setOpaque(false);
        middle.add(buildChartCard());
        middle.add(buildRouteCard());
        body.add(middle, BorderLayout.CENTER);

        body.add(buildRecentCard(), BorderLayout.SOUTH);
        return body;
    }

    private JLabel statValue() {
        JLabel label = Ui.label("-", Theme.bold(24), Theme.TEXT);
        return label;
    }

    private JPanel statCard(String glyph, String caption, Color accent, JLabel value, JLabel note) {
        RoundedPanel card = new RoundedPanel(new BorderLayout(12, 0), Color.WHITE, 16, true);
        card.setBorder(new EmptyBorder(14, 16, 14, 16));
        GlyphBadge badge = new GlyphBadge(glyph, Theme.alpha(accent, 30), accent, 40, false);
        card.add(badge, BorderLayout.WEST);

        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        JLabel captionLabel = Ui.label(caption.toUpperCase(java.util.Locale.ROOT),
                Theme.bold(9f), Theme.MUTED);
        captionLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        value.setAlignmentX(Component.LEFT_ALIGNMENT);
        note.setAlignmentX(Component.LEFT_ALIGNMENT);
        text.add(captionLabel);
        text.add(Box.createRigidArea(new Dimension(0, 3)));
        text.add(value);
        text.add(Box.createRigidArea(new Dimension(0, 2)));
        text.add(note);
        card.add(text, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildChartCard() {
        RoundedPanel card = new RoundedPanel(new BorderLayout(), Color.WHITE, 16, true);
        card.setBorder(new EmptyBorder(16, 18, 16, 18));
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(Ui.subheading("Revenue - last 7 days"), BorderLayout.WEST);
        header.add(Ui.small("Confirmed bookings only"), BorderLayout.EAST);
        card.add(header, BorderLayout.NORTH);
        card.add(chart, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildRouteCard() {
        RoundedPanel card = new RoundedPanel(new BorderLayout(), Color.WHITE, 16, true);
        card.setBorder(new EmptyBorder(16, 18, 16, 18));
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(Ui.subheading("Top routes by revenue"), BorderLayout.WEST);
        JButton open = Ui.linkButton("View flights");
        open.addActionListener(e -> navigate.accept("flights"));
        header.add(open, BorderLayout.EAST);
        card.add(header, BorderLayout.NORTH);

        JTable table = Ui.table(routeModel);
        table.setRowHeight(34);
        table.getColumnModel().getColumn(0).setPreferredWidth(190);
        JScrollPane scroll = Ui.tableScroll(table);
        scroll.setPreferredSize(new Dimension(0, 140));
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildRecentCard() {
        RoundedPanel card = new RoundedPanel(new BorderLayout(), Color.WHITE, 16, true);
        card.setBorder(new EmptyBorder(14, 18, 14, 18));
        card.setPreferredSize(new Dimension(0, 218));
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(Ui.subheading("Recent bookings"), BorderLayout.WEST);
        JPanel right = new JPanel();
        right.setOpaque(false);
        right.setLayout(new BoxLayout(right, BoxLayout.X_AXIS));
        statusLabel.setBorder(new EmptyBorder(0, 0, 0, 10));
        right.add(statusLabel);
        JButton open = Ui.linkButton("Manage bookings");
        open.addActionListener(e -> navigate.accept("bookings"));
        right.add(open);
        header.add(right, BorderLayout.EAST);
        card.add(header, BorderLayout.NORTH);

        JTable table = Ui.table(recentModel);
        table.setRowHeight(34);
        table.getColumnModel().getColumn(4).setCellRenderer(Ui.statusRenderer());
        JScrollPane scroll = Ui.tableScroll(table);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    @Override
    public void refresh() {
        statusLabel.setText("Loading...");
        new SwingWorker<DashboardData, Void>() {
            @Override
            protected DashboardData doInBackground() {
                List<Booking> recent = controller.bookings("", null);
                if (recent.size() > 7) {
                    recent = new ArrayList<>(recent.subList(0, 7));
                }
                return new DashboardData(controller.stats(), controller.revenue(7),
                        controller.routeRevenue(), recent, controller.cancellations().size());
            }

            @Override
            protected void done() {
                try {
                    DashboardData data = get();
                    apply(data);
                } catch (Exception e) {
                    Throwable cause = e.getCause() == null ? e : e.getCause();
                    statusLabel.setText("Could not load the dashboard: " + cause.getMessage());
                }
            }
        }.execute();
    }

    private void apply(DashboardData data) {
        DashboardStats stats = data.stats();
        revenueValue.setText(Formats.money(stats.totalRevenue()));
        revenueNote.setText(stats.todayRevenue().signum() > 0
                ? "Today: " + Formats.money(stats.todayRevenue()) : "No revenue today yet");
        confirmedValue.setText(String.valueOf(stats.confirmedBookings()));
        confirmedNote.setText(stats.totalBookings() + " total \u00B7 "
                + stats.cancelledBookings() + " cancelled");
        todayValue.setText(String.valueOf(stats.todayBookings()));
        todayNote.setText("Bookings created today");
        upcomingValue.setText(String.valueOf(stats.upcomingFlights()));
        refundsValue.setText(Formats.money(stats.totalRefunds()));
        usersValue.setText(String.valueOf(stats.totalUsers()));

        chart.setData(data.revenue());
        routeModel.setData(data.routes());
        recentModel.setData(data.recent());
        statusLabel.setText(data.recent().size() + " of " + stats.totalBookings()
                + " bookings \u00B7 " + data.cancellationCount() + " cancellation records");
    }

    private void exportReport() {
        try {
            Path path = controller.exportBookingsCsv(null);
            Ui.openPath(this, path);
        } catch (RuntimeException e) {
            Ui.showError(this, e.getMessage());
        }
    }

    private record DashboardData(DashboardStats stats, List<RevenuePoint> revenue,
                                 List<RouteRevenue> routes, List<Booking> recent,
                                 int cancellationCount) {
    }

    private static final class RouteTableModel extends AbstractTableModel {

        private final String[] columns = {"Route", "Flight", "Bookings", "Passengers", "Revenue"};
        private final List<RouteRevenue> rows = new ArrayList<>();

        void setData(List<RouteRevenue> data) {
            rows.clear();
            if (data != null) {
                rows.addAll(data.stream().limit(6).toList());
            }
            fireTableDataChanged();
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
        public Object getValueAt(int row, int column) {
            RouteRevenue route = rows.get(row);
            return switch (column) {
                case 0 -> route.route();
                case 1 -> route.flightNumber();
                case 2 -> route.bookings();
                case 3 -> route.passengers();
                case 4 -> Formats.money(route.revenue());
                default -> "";
            };
        }
    }

    private static final class RecentTableModel extends AbstractTableModel {

        private final String[] columns = {"PNR", "Customer", "Route", "Departure", "Status", "Total"};
        private final List<Booking> rows = new ArrayList<>();

        void setData(List<Booking> data) {
            rows.clear();
            if (data != null) {
                rows.addAll(data);
            }
            fireTableDataChanged();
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
            return column == 4 ? BookingStatus.class : Object.class;
        }

        @Override
        public Object getValueAt(int row, int column) {
            Booking booking = rows.get(row);
            LocalDateTime departure = booking.getDepartureTime();
            return switch (column) {
                case 0 -> booking.getPnrDisplay();
                case 1 -> booking.getCustomerName();
                case 2 -> booking.getRoute();
                case 3 -> departure == null ? "-" : Formats.date(departure);
                case 4 -> booking.getStatus();
                case 5 -> Formats.money(booking.getTotalAmount());
                default -> "";
            };
        }
    }
}
