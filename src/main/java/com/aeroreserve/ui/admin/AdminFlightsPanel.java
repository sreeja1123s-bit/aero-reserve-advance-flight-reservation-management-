package com.aeroreserve.ui.admin;

import com.aeroreserve.AppContext;
import com.aeroreserve.controller.AdminController;
import com.aeroreserve.model.Flight;
import com.aeroreserve.model.FlightStatus;
import com.aeroreserve.ui.Refreshable;
import com.aeroreserve.ui.Theme;
import com.aeroreserve.ui.Ui;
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
import javax.swing.RowFilter;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Flight inventory table with create, edit and delete actions.
 */
public class AdminFlightsPanel extends JPanel implements Refreshable {

    private final AppContext context;
    private final AdminController controller;
    private final FlightTableModel model = new FlightTableModel();
    private final JTable table = Ui.table(model);
    private final TableRowSorter<FlightTableModel> sorter = new TableRowSorter<>(model);
    private final JTextField filterField = Ui.textField("Filter by flight, airline or route");
    private final JLabel summary = Ui.muted(" ");

    public AdminFlightsPanel(AppContext context) {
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
        JLabel eyebrow = Ui.label("INVENTORY", Theme.bold(10.5f), Theme.ACCENT);
        JLabel title = Ui.title("Flights & capacity");
        JLabel subtitle = Ui.muted("Add departures, adjust schedules and monitor seat availability.");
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

        filterField.setMaximumSize(new Dimension(320, 38));
        filterField.setPreferredSize(new Dimension(320, 38));
        filterField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                applyFilter();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                applyFilter();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                applyFilter();
            }
        });
        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.X_AXIS));
        left.add(filterField);
        left.add(Box.createRigidArea(new Dimension(8, 0)));
        summary.setBorder(new EmptyBorder(0, 4, 0, 0));
        left.add(summary);
        toolbar.add(left, BorderLayout.WEST);

        JPanel actions = new JPanel();
        actions.setOpaque(false);
        actions.setLayout(new BoxLayout(actions, BoxLayout.X_AXIS));
        JButton refresh = Ui.ghostButton("Refresh");
        refresh.addActionListener(e -> refresh());
        JButton create = Ui.primaryButton("Add flight");
        create.addActionListener(e -> openEditor(null));
        JButton edit = Ui.secondaryButton("Edit");
        edit.addActionListener(e -> editSelected());
        JButton delete = Ui.dangerButton("Delete");
        delete.addActionListener(e -> deleteSelected());
        actions.add(refresh);
        actions.add(Box.createRigidArea(new Dimension(6, 0)));
        actions.add(edit);
        actions.add(Box.createRigidArea(new Dimension(6, 0)));
        actions.add(delete);
        actions.add(Box.createRigidArea(new Dimension(8, 0)));
        actions.add(create);
        toolbar.add(actions, BorderLayout.EAST);
        card.add(toolbar, BorderLayout.NORTH);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowSorter(sorter);
        table.getColumnModel().getColumn(7).setCellRenderer(Ui.statusRenderer());
        table.getColumnModel().getColumn(0).setPreferredWidth(90);
        table.getColumnModel().getColumn(1).setPreferredWidth(150);
        table.getColumnModel().getColumn(2).setPreferredWidth(220);
        table.getColumnModel().getColumn(3).setPreferredWidth(160);
        table.getColumnModel().getColumn(7).setPreferredWidth(100);
        JScrollPane scroll = Ui.tableScroll(table);
        scroll.getViewport().setBackground(Theme.CARD);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    @Override
    public void refresh() {
        try {
            List<Flight> flights = controller.flights();
            model.setData(flights);
            summary.setText(flights.size() + " departures");
            applyFilter();
        } catch (RuntimeException e) {
            summary.setText("Could not load flights: " + e.getMessage());
        }
    }

    private void applyFilter() {
        String text = filterField.getText();
        if (text == null || text.isBlank()) {
            sorter.setRowFilter(null);
        } else {
            sorter.setRowFilter(RowFilter.regexFilter("(?i)" + Pattern.quote(text.trim())));
        }
    }

    private Flight selected() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            return null;
        }
        return model.get(table.convertRowIndexToModel(viewRow));
    }

    private void editSelected() {
        Flight flight = selected();
        if (flight == null) {
            Ui.showInfo(this, "Select a flight to edit.");
            return;
        }
        openEditor(flight);
    }

    private void openEditor(Flight flight) {
        FlightEditorDialog dialog = new FlightEditorDialog(
                SwingUtilities.getWindowAncestor(this), controller, flight, this::refresh);
        dialog.setVisible(true);
    }

    private void deleteSelected() {
        Flight flight = selected();
        if (flight == null) {
            Ui.showInfo(this, "Select a flight to delete.");
            return;
        }
        if (!Ui.confirm(this, "Delete flight",
                "Delete " + flight.getFlightNumber() + " on "
                        + Formats.dateTime(flight.getDepartureTime()) + "?\n"
                        + "Flights with booking history cannot be deleted.")) {
            return;
        }
        try {
            controller.deleteFlight(flight.getId());
            Ui.showSuccess(this, "Flight deleted.");
            refresh();
        } catch (RuntimeException e) {
            Ui.showError(this, e.getMessage());
        }
    }

    private static final class FlightTableModel extends AbstractTableModel {

        private final String[] columns = {"Flight", "Airline", "Route", "Departure",
                "Duration", "Fare", "Seats", "Status"};
        private final List<Flight> rows = new ArrayList<>();

        void setData(List<Flight> data) {
            rows.clear();
            if (data != null) {
                rows.addAll(data);
            }
            fireTableDataChanged();
        }

        Flight get(int row) {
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
            return column == 7 ? FlightStatus.class : Object.class;
        }

        @Override
        public Object getValueAt(int row, int column) {
            Flight flight = rows.get(row);
            LocalDateTime departure = flight.getDepartureTime();
            return switch (column) {
                case 0 -> flight.getFlightNumber();
                case 1 -> flight.getAirline();
                case 2 -> flight.getRouteCodes() + "  \u00B7  " + flight.getRoute();
                case 3 -> departure == null ? "-" : Formats.date(departure) + "  " + Formats.time(departure);
                case 4 -> Formats.duration(flight.getDurationMinutes());
                case 5 -> Formats.money(flight.getBasePrice());
                case 6 -> flight.getAvailableSeats() + " / " + flight.getTotalSeats();
                case 7 -> flight.getStatus();
                default -> "";
            };
        }
    }
}
