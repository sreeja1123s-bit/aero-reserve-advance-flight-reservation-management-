package com.aeroreserve.ui.admin;

import com.aeroreserve.AppContext;
import com.aeroreserve.controller.AdminController;
import com.aeroreserve.model.AddOn;
import com.aeroreserve.model.Location;
import com.aeroreserve.ui.Refreshable;
import com.aeroreserve.ui.Theme;
import com.aeroreserve.ui.Ui;
import com.aeroreserve.utils.Formats;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;

/**
 * Reference-data management for airports and ancillary services.
 */
public class CatalogAdminPanel extends JPanel implements Refreshable {

    private final AdminController controller;

    private final LocationTableModel locationModel = new LocationTableModel();
    private final JTable locationTable = Ui.table(locationModel);
    private final JLabel locationSummary = Ui.muted(" ");

    private final AddOnTableModel addOnModel = new AddOnTableModel();
    private final JTable addOnTable = Ui.table(addOnModel);
    private final JLabel addOnSummary = Ui.muted(" ");

    public CatalogAdminPanel(AppContext context) {
        this.controller = context.getAdminController();
        setLayout(new BorderLayout(0, 18));
        setBackground(Theme.BG);
        setBorder(new EmptyBorder(24, 28, 24, 28));

        add(buildHeader(), BorderLayout.NORTH);

        JPanel split = new JPanel(new GridLayout(1, 2, 16, 0));
        split.setOpaque(false);
        split.add(buildLocationsCard());
        split.add(buildAddOnsCard());
        add(split, BorderLayout.CENTER);
        refresh();
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        JLabel eyebrow = Ui.label("REFERENCE DATA", Theme.bold(10.5f), Theme.ACCENT);
        JLabel title = Ui.title("Airports & extras");
        JLabel subtitle = Ui.muted("Manage the cities AeroReserve serves and the optional services sold.");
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

    private JPanel buildLocationsCard() {
        JPanel card = Ui.card(new BorderLayout(0, 12));
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(Ui.subheading("Airports"), BorderLayout.WEST);
        JPanel actions = new JPanel();
        actions.setOpaque(false);
        actions.setLayout(new BoxLayout(actions, BoxLayout.X_AXIS));
        JButton create = Ui.smallButton("Add");
        create.addActionListener(e -> editLocation(null));
        JButton edit = Ui.smallButton("Edit");
        edit.addActionListener(e -> {
            Location location = selectedLocation();
            if (location == null) {
                Ui.showInfo(this, "Select an airport first.");
            } else {
                editLocation(location);
            }
        });
        JButton delete = Ui.smallButton("Delete");
        delete.addActionListener(e -> deleteLocation());
        actions.add(create);
        actions.add(Box.createRigidArea(new Dimension(4, 0)));
        actions.add(edit);
        actions.add(Box.createRigidArea(new Dimension(4, 0)));
        actions.add(delete);
        header.add(actions, BorderLayout.EAST);
        card.add(header, BorderLayout.NORTH);

        locationTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane scroll = Ui.tableScroll(locationTable);
        scroll.getViewport().setBackground(Theme.CARD);
        card.add(scroll, BorderLayout.CENTER);

        locationSummary.setBorder(new EmptyBorder(2, 2, 0, 2));
        card.add(locationSummary, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildAddOnsCard() {
        JPanel card = Ui.card(new BorderLayout(0, 12));
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(Ui.subheading("Optional services"), BorderLayout.WEST);
        JPanel actions = new JPanel();
        actions.setOpaque(false);
        actions.setLayout(new BoxLayout(actions, BoxLayout.X_AXIS));
        JButton toggle = Ui.smallButton("Enable / disable");
        toggle.addActionListener(e -> toggleAddOn());
        actions.add(toggle);
        header.add(actions, BorderLayout.EAST);
        card.add(header, BorderLayout.NORTH);

        addOnTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane scroll = Ui.tableScroll(addOnTable);
        scroll.getViewport().setBackground(Theme.CARD);
        card.add(scroll, BorderLayout.CENTER);

        addOnSummary.setBorder(new EmptyBorder(2, 2, 0, 2));
        card.add(addOnSummary, BorderLayout.SOUTH);
        return card;
    }

    @Override
    public void refresh() {
        try {
            List<Location> locations = controller.locations();
            locationModel.setData(locations);
            locationSummary.setText(locations.size() + " airports in the network");
            List<AddOn> addOns = controller.addOns();
            addOnModel.setData(addOns);
            addOnSummary.setText(addOns.size() + " services \u00B7 "
                    + addOns.stream().filter(AddOn::isActive).count() + " active");
        } catch (RuntimeException e) {
            locationSummary.setText("Could not load reference data: " + e.getMessage());
        }
    }

    private Location selectedLocation() {
        int row = locationTable.getSelectedRow();
        return row < 0 ? null : locationModel.get(row);
    }

    private void editLocation(Location existing) {
        JTextField city = Ui.textField("City");
        JTextField code = Ui.textField("3-letter code");
        JTextField country = Ui.textField("Country");
        if (existing != null) {
            city.setText(existing.getCity());
            code.setText(existing.getAirportCode());
            country.setText(existing.getCountry());
        }
        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1;
        gbc.gridx = 0;
        gbc.gridy = 0;
        panel.add(Ui.labeled("City", city), gbc);
        gbc.gridy = 1;
        panel.add(Ui.labeled("Airport code", code), gbc);
        gbc.gridy = 2;
        panel.add(Ui.labeled("Country", country), gbc);

        int result = JOptionPane.showConfirmDialog(this, panel,
                existing == null ? "Add airport" : "Edit airport",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) {
            return;
        }
        try {
            if (existing == null) {
                controller.createLocation(city.getText(), code.getText(), country.getText());
            } else {
                existing.setCity(city.getText());
                existing.setAirportCode(code.getText());
                existing.setCountry(country.getText());
                controller.updateLocation(existing);
            }
            refresh();
        } catch (RuntimeException e) {
            Ui.showError(this, e.getMessage());
        }
    }

    private void deleteLocation() {
        Location location = selectedLocation();
        if (location == null) {
            Ui.showInfo(this, "Select an airport first.");
            return;
        }
        if (!Ui.confirm(this, "Delete airport", "Delete " + location.getDisplayName()
                + "?\nAirports used by flights cannot be deleted.")) {
            return;
        }
        try {
            controller.deleteLocation(location.getId());
            refresh();
        } catch (RuntimeException e) {
            Ui.showError(this, e.getMessage());
        }
    }

    private void toggleAddOn() {
        int row = addOnTable.getSelectedRow();
        if (row < 0) {
            Ui.showInfo(this, "Select a service first.");
            return;
        }
        AddOn addOn = addOnModel.get(row);
        addOn.setActive(!addOn.isActive());
        try {
            controller.updateAddOn(addOn);
            refresh();
        } catch (RuntimeException e) {
            Ui.showError(this, e.getMessage());
        }
    }

    private static final class LocationTableModel extends AbstractTableModel {

        private final String[] columns = {"City", "Code", "Country"};
        private final List<Location> rows = new ArrayList<>();

        void setData(List<Location> data) {
            rows.clear();
            if (data != null) {
                rows.addAll(data);
            }
            fireTableDataChanged();
        }

        Location get(int row) {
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
        public Object getValueAt(int row, int column) {
            Location location = rows.get(row);
            return switch (column) {
                case 0 -> location.getCity();
                case 1 -> location.getAirportCode();
                case 2 -> location.getCountry();
                default -> "";
            };
        }
    }

    private static final class AddOnTableModel extends AbstractTableModel {

        private final String[] columns = {"Code", "Service", "Price", "Charged", "Status"};
        private final List<AddOn> rows = new ArrayList<>();

        void setData(List<AddOn> data) {
            rows.clear();
            if (data != null) {
                rows.addAll(data);
            }
            fireTableDataChanged();
        }

        AddOn get(int row) {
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
        public Object getValueAt(int row, int column) {
            AddOn addOn = rows.get(row);
            return switch (column) {
                case 0 -> addOn.getCode();
                case 1 -> addOn.getName();
                case 2 -> Formats.money(addOn.getPrice());
                case 3 -> addOn.isPerPassenger() ? "Per passenger" : "Per booking";
                case 4 -> addOn.isActive() ? "Active" : "Inactive";
                default -> "";
            };
        }
    }
}
