package com.aeroreserve.ui.admin;

import com.aeroreserve.AppContext;
import com.aeroreserve.controller.AdminController;
import com.aeroreserve.model.CancellationRecord;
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
import javax.swing.RowFilter;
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
 * Cancellation audit trail with refund and fee amounts.
 */
public class AdminCancellationsPanel extends JPanel implements Refreshable {

    private final AdminController controller;
    private final CancellationTableModel model = new CancellationTableModel();
    private final JTable table = Ui.table(model);
    private final TableRowSorter<CancellationTableModel> sorter = new TableRowSorter<>(model);
    private final JTextField filterField = Ui.textField("Filter by PNR, customer or reason");
    private final JLabel summary = Ui.muted(" ");

    public AdminCancellationsPanel(AppContext context) {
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
        JLabel eyebrow = Ui.label("AUDIT", Theme.bold(10.5f), Theme.ACCENT);
        JLabel title = Ui.title("Cancellations & refunds");
        JLabel subtitle = Ui.muted("Every processed cancellation with its calculated refund.");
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
        JPanel toolbar = new JPanel(new BorderLayout());
        toolbar.setOpaque(false);
        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.X_AXIS));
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
        left.add(filterField);
        left.add(Box.createRigidArea(new Dimension(10, 0)));
        summary.setBorder(new EmptyBorder(0, 4, 0, 0));
        left.add(summary);
        toolbar.add(left, BorderLayout.WEST);
        JButton refresh = Ui.ghostButton("Refresh");
        refresh.addActionListener(e -> refresh());
        toolbar.add(refresh, BorderLayout.EAST);
        card.add(toolbar, BorderLayout.NORTH);

        table.setRowSorter(sorter);
        table.getColumnModel().getColumn(0).setPreferredWidth(90);
        table.getColumnModel().getColumn(1).setPreferredWidth(150);
        table.getColumnModel().getColumn(4).setPreferredWidth(160);
        table.getColumnModel().getColumn(7).setPreferredWidth(220);
        JScrollPane scroll = Ui.tableScroll(table);
        scroll.getViewport().setBackground(Theme.CARD);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    @Override
    public void refresh() {
        try {
            List<CancellationRecord> records = controller.cancellations();
            model.setData(records);
            summary.setText(records.size() + " cancellation record"
                    + (records.size() == 1 ? "" : "s"));
            applyFilter();
        } catch (RuntimeException e) {
            summary.setText("Could not load cancellations: " + e.getMessage());
        }
    }

    private void applyFilter() {
        String text = filterField.getText();
        if (text == null || text.isBlank()) {
            sorter.setRowFilter(null);
            return;
        }
        sorter.setRowFilter(RowFilter.regexFilter("(?i)" + Pattern.quote(text.trim())));
    }

    private static final class CancellationTableModel extends AbstractTableModel {

        private final String[] columns = {"PNR", "Customer", "Flight", "Route",
                "Departure", "Refund", "Fee", "Reason", "Status", "Processed"};
        private final List<CancellationRecord> rows = new ArrayList<>();

        void setData(List<CancellationRecord> data) {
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
        public Object getValueAt(int row, int column) {
            CancellationRecord record = rows.get(row);
            LocalDateTime departure = record.departureTime();
            return switch (column) {
                case 0 -> record.pnr();
                case 1 -> record.customerName();
                case 2 -> record.flightNumber();
                case 3 -> record.route();
                case 4 -> departure == null ? "-" : Formats.dateTime(departure);
                case 5 -> Formats.money(record.refundAmount());
                case 6 -> Formats.money(record.cancellationFee());
                case 7 -> record.reason();
                case 8 -> record.status().getLabel();
                case 9 -> Formats.dateTime(record.processedAt());
                default -> "";
            };
        }
    }
}
