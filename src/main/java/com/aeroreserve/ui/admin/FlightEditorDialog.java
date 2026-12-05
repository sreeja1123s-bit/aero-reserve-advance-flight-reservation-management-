package com.aeroreserve.ui.admin;

import com.aeroreserve.controller.AdminController;
import com.aeroreserve.model.Flight;
import com.aeroreserve.model.FlightForm;
import com.aeroreserve.model.FlightStatus;
import com.aeroreserve.model.Location;
import com.aeroreserve.ui.Theme;
import com.aeroreserve.ui.Ui;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Create/edit flight form covering route, schedule, fare and seat capacity.
 */
public class FlightEditorDialog extends JDialog {

    private final AdminController controller;
    private final Flight existing;
    private final Runnable onSaved;
    private final JLabel errorLabel = Ui.errorLabel();

    private final JTextField flightNumber = Ui.textField("e.g. AR101");
    private final JTextField airline = Ui.textField("Airline name");
    private final JComboBox<Location> originCombo = Ui.combo();
    private final JComboBox<Location> destinationCombo = Ui.combo();
    private final JSpinner dateSpinner = Ui.dateSpinner(LocalDate.now().plusDays(1));
    private final JSpinner timeSpinner = Ui.timeSpinner("HH:mm");
    private final JSpinner durationSpinner = new JSpinner(new SpinnerNumberModel(120, 15, 1440, 5));
    private final JTextField priceField = Ui.textField("4999.00");
    private final JSpinner businessSpinner = new JSpinner(new SpinnerNumberModel(24, 0, 120, 1));
    private final JSpinner economySpinner = new JSpinner(new SpinnerNumberModel(150, 0, 600, 1));
    private final JComboBox<FlightStatus> statusCombo = new JComboBox<>(FlightStatus.values());

    public FlightEditorDialog(Window owner, AdminController controller, Flight existing,
                              Runnable onSaved) {
        super(owner, existing == null ? "Add flight" : "Edit flight",
                ModalityType.APPLICATION_MODAL);
        this.controller = controller;
        this.existing = existing;
        this.onSaved = onSaved;

        setSize(720, 660);
        setMinimumSize(new Dimension(660, 600));
        setLocationRelativeTo(owner);
        setLayout(new BorderLayout());
        getContentPane().setBackground(Theme.BG);

        add(buildHeader(), BorderLayout.NORTH);
        add(buildForm(), BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);

        for (Location location : controller.locations()) {
            originCombo.addItem(location);
            destinationCombo.addItem(location);
        }
        populate();
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel();
        header.setBackground(Theme.PRIMARY);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setBorder(new EmptyBorder(18, 26, 18, 26));
        JLabel eyebrow = Ui.label(existing == null ? "NEW DEPARTURE" : "EDIT DEPARTURE",
                Theme.bold(9.5f), new Color(0xB9D9F7));
        JLabel title = Ui.label(existing == null ? "Add a flight" : "Update flight",
                Theme.bold(23), java.awt.Color.WHITE);
        JLabel hint = Ui.label("Seat maps are generated automatically for new flights.",
                Theme.regular(11.5f), new java.awt.Color(0xD7E9FA));
        eyebrow.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        title.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        hint.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        header.add(eyebrow);
        header.add(Box.createRigidArea(new Dimension(0, 4)));
        header.add(title);
        header.add(Box.createRigidArea(new Dimension(0, 4)));
        header.add(hint);
        return header;
    }

    private JPanel buildForm() {
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(Theme.BG);
        wrapper.setBorder(new EmptyBorder(14, 24, 8, 24));

        JPanel form = Ui.card(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1;

        flightNumber.setPreferredSize(new Dimension(200, 40));
        airline.setPreferredSize(new Dimension(260, 40));
        priceField.setPreferredSize(new Dimension(160, 40));
        originCombo.setPreferredSize(new Dimension(200, 40));
        destinationCombo.setPreferredSize(new Dimension(200, 40));

        int row = 0;
        add(form, gbc, 0, row, 1, "Flight number", flightNumber);
        add(form, gbc, 1, row, 1, "Airline", airline);
        row++;
        add(form, gbc, 0, row, 1, "Origin", originCombo);
        add(form, gbc, 1, row, 1, "Destination", destinationCombo);
        row++;
        add(form, gbc, 0, row, 1, "Departure date", dateSpinner);
        add(form, gbc, 1, row, 1, "Departure time", timeSpinner);
        row++;
        add(form, gbc, 0, row, 1, "Duration (minutes)", durationSpinner);
        add(form, gbc, 1, row, 1, "Base fare (INR)", priceField);
        row++;
        add(form, gbc, 0, row, 1, "Business seats", businessSpinner);
        add(form, gbc, 1, row, 1, "Economy seats", economySpinner);
        row++;
        add(form, gbc, 0, row, 1, "Status", statusCombo);
        gbc.gridx = 0;
        gbc.gridy = row + 1;
        gbc.gridwidth = 2;
        errorLabel.setBorder(new EmptyBorder(8, 6, 0, 6));
        form.add(errorLabel, gbc);

        JPanel viewport = new JPanel(new BorderLayout());
        viewport.setOpaque(false);
        viewport.add(form, BorderLayout.NORTH);
        wrapper.add(Ui.scroll(viewport), BorderLayout.CENTER);
        return wrapper;
    }

    private void add(JPanel form, GridBagConstraints gbc, int column, int row, int width,
                     String label, java.awt.Component field) {
        gbc.gridx = column;
        gbc.gridy = row;
        gbc.gridwidth = width;
        form.add(Ui.labeled(label, (javax.swing.JComponent) field), gbc);
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        footer.setBorder(new EmptyBorder(4, 24, 18, 24));

        JButton cancel = Ui.ghostButton("Cancel");
        cancel.addActionListener(e -> dispose());
        footer.add(cancel, BorderLayout.WEST);

        JButton save = Ui.primaryButton(existing == null ? "Create flight" : "Save changes");
        save.addActionListener(e -> save());
        footer.add(save, BorderLayout.EAST);
        return footer;
    }

    private void populate() {
        if (existing == null) {
            flightNumber.setText("");
            airline.setText("AeroReserve");
            selectCode(originCombo, "DEL");
            selectCode(destinationCombo, "BOM");
            return;
        }
        flightNumber.setText(existing.getFlightNumber());
        airline.setText(existing.getAirline());
        selectCode(originCombo, existing.getOriginCode());
        selectCode(destinationCombo, existing.getDestinationCode());
        if (existing.getDepartureTime() != null) {
            Ui.setDateSpinner(dateSpinner, existing.getDepartureTime().toLocalDate());
            Ui.setTimeSpinner(timeSpinner, existing.getDepartureTime().toLocalTime());
        }
        durationSpinner.setValue(existing.getDurationMinutes());
        priceField.setText(existing.getBasePrice().toPlainString());
        businessSpinner.setValue(existing.getBusinessSeats());
        economySpinner.setValue(existing.getEconomySeats());
        statusCombo.setSelectedItem(existing.getStatus());
    }

    private void selectCode(JComboBox<Location> combo, String code) {
        for (int i = 0; i < combo.getItemCount(); i++) {
            if (combo.getItemAt(i).getAirportCode().equalsIgnoreCase(code)) {
                combo.setSelectedIndex(i);
                return;
            }
        }
    }

    private void save() {
        Ui.clearError(errorLabel);
        try {
            Location origin = (Location) originCombo.getSelectedItem();
            Location destination = (Location) destinationCombo.getSelectedItem();
            if (origin == null || destination == null) {
                throw new com.aeroreserve.utils.ValidationException(
                        "Select both an origin and a destination.");
            }
            if (origin.getId() == destination.getId()) {
                throw new com.aeroreserve.utils.ValidationException(
                        "Origin and destination must be different.");
            }
            BigDecimal price;
            try {
                price = new BigDecimal(priceField.getText().trim());
            } catch (NumberFormatException e) {
                throw new com.aeroreserve.utils.ValidationException("Enter a valid base fare.");
            }
            LocalDate date = Ui.dateFromSpinner(dateSpinner);
            LocalTime time = Ui.timeFromSpinner(timeSpinner);
            LocalDateTime departure = LocalDateTime.of(date.getYear(), date.getMonthValue(),
                    date.getDayOfMonth(), time.getHour(), time.getMinute());
            int duration = ((Number) durationSpinner.getValue()).intValue();

            FlightForm form = new FlightForm(
                    existing == null ? null : existing.getId(),
                    flightNumber.getText(),
                    airline.getText(),
                    origin.getId(),
                    destination.getId(),
                    departure,
                    duration,
                    price,
                    ((Number) businessSpinner.getValue()).intValue(),
                    ((Number) economySpinner.getValue()).intValue(),
                    (FlightStatus) statusCombo.getSelectedItem());

            if (existing == null) {
                controller.createFlight(form);
            } else {
                controller.updateFlight(form);
            }
            if (onSaved != null) {
                onSaved.run();
            }
            dispose();
        } catch (RuntimeException e) {
            Ui.showError(errorLabel, e.getMessage());
        }
    }
}
