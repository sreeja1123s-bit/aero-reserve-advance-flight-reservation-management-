package com.aeroreserve.ui;

import com.aeroreserve.AppContext;
import com.aeroreserve.controller.FlightSearchController;
import com.aeroreserve.model.Flight;
import com.aeroreserve.model.FlightSearchCriteria;
import com.aeroreserve.model.Location;
import com.aeroreserve.ui.components.EmptyStatePanel;
import com.aeroreserve.ui.components.FlightCard;
import com.aeroreserve.ui.components.GradientPanel;
import com.aeroreserve.ui.components.RoundedPanel;
import com.aeroreserve.utils.AppException;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Flight search screen with a hero search panel and a scrollable list of flight result cards.
 */
public class SearchPanel extends JPanel {

    private static final int MAX_PASSENGERS = com.aeroreserve.config.AppConfig.maxPassengersPerBooking();

    private final AppContext context;
    private final FlightSearchController controller;
    private final Runnable onBookingChanged;

    private final JComboBox<Location> originCombo = Ui.combo();
    private final JComboBox<Location> destinationCombo = Ui.combo();
    private final JSpinner dateSpinner = Ui.dateSpinner(LocalDate.now().plusDays(1));
    private final JSpinner passengersSpinner = new JSpinner(
            new javax.swing.SpinnerNumberModel(1, 1, MAX_PASSENGERS, 1));
    private final JButton searchButton = Ui.accentButton("Search flights");

    private final JPanel resultsList = new JPanel();
    private final JLabel resultsTitle = Ui.heading("Upcoming departures");
    private final JLabel resultsSubtitle = Ui.muted("Popular routes departing soon");
    private final JLabel loadingLabel = Ui.muted("Loading flights...");
    private final JButton upcomingButton = Ui.secondaryButton("Show upcoming flights");

    private FlightSearchCriteria lastCriteria;

    public SearchPanel(AppContext context, Runnable onBookingChanged) {
        this.context = context;
        this.controller = context.getFlightSearchController();
        this.onBookingChanged = onBookingChanged;

        setLayout(new BorderLayout(0, 18));
        setBackground(Theme.BG);
        setBorder(new EmptyBorder(24, 28, 24, 28));

        add(buildHeader(), BorderLayout.NORTH);
        add(buildBody(), BorderLayout.CENTER);

        refreshLocations();
        loadRecommended();
    }

    // ------------------------------------------------------------------ header

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);

        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        JLabel eyebrow = Ui.label("PASSENGER PORTAL", Theme.bold(10.5f), Theme.ACCENT);
        eyebrow.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel title = Ui.title("Find your next flight");
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel subtitle = Ui.muted("Search live schedules, choose your seat and book in one place.");
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        text.add(eyebrow);
        text.add(Box.createRigidArea(new Dimension(0, 5)));
        text.add(title);
        text.add(Box.createRigidArea(new Dimension(0, 4)));
        text.add(subtitle);
        header.add(text, BorderLayout.WEST);

        JLabel greeting = Ui.label("Welcome, " + context.requireUser().getFullName(),
                Theme.bold(12.5f), Theme.PRIMARY);
        greeting.setVerticalAlignment(SwingConstants.CENTER);
        header.add(greeting, BorderLayout.EAST);
        return header;
    }

    // ------------------------------------------------------------------ body

    private JPanel buildBody() {
        JPanel body = new JPanel(new BorderLayout(0, 18));
        body.setOpaque(false);
        body.add(buildSearchHero(), BorderLayout.NORTH);
        body.add(buildResults(), BorderLayout.CENTER);
        return body;
    }

    private JPanel buildSearchHero() {
        GradientPanel hero = GradientPanel.hero(new BorderLayout(0, 14));
        hero.setBorder(new EmptyBorder(20, 24, 20, 24));

        JPanel headline = new JPanel(new BorderLayout());
        headline.setOpaque(false);
        JLabel title = Ui.label("Where would you like to fly?", Theme.bold(21), Color.WHITE);
        JLabel hint = Ui.label("Best fares across 10 airports, refreshed every day.",
                Theme.regular(11.5f), new Color(0xC7E3F8));
        headline.add(title, BorderLayout.NORTH);
        headline.add(hint, BorderLayout.SOUTH);
        hero.add(headline, BorderLayout.NORTH);

        RoundedPanel form = new RoundedPanel(new GridBagLayout(), Color.WHITE, 16, false);
        form.setBorder(new EmptyBorder(14, 16, 14, 16));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(0, 4, 0, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.SOUTH;
        gbc.weighty = 1;

        gbc.gridy = 0;
        gbc.weightx = 1.25;
        form.add(Ui.labeled("From", originCombo), gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.05;
        JButton swap = Ui.smallButton("\u21C4");
        swap.setToolTipText("Swap origin and destination");
        swap.setPreferredSize(new Dimension(42, 40));
        swap.addActionListener(e -> swapLocations());
        form.add(swap, gbc);

        gbc.gridx = 2;
        gbc.weightx = 1.25;
        form.add(Ui.labeled("To", destinationCombo), gbc);

        gbc.gridx = 3;
        gbc.weightx = 0.9;
        form.add(Ui.labeled("Departure date", dateSpinner), gbc);

        passengersSpinner.setPreferredSize(new Dimension(80, 40));
        passengersSpinner.setFont(Theme.regular(13f));
        gbc.gridx = 4;
        gbc.weightx = 0.55;
        form.add(Ui.labeled("Passengers", passengersSpinner), gbc);

        searchButton.setPreferredSize(new Dimension(176, 42));
        searchButton.addActionListener(e -> runSearch());
        gbc.gridx = 5;
        gbc.weightx = 0.35;
        form.add(Ui.labeled(" ", searchButton), gbc);

        hero.add(form, BorderLayout.CENTER);
        return hero;
    }

    private JPanel buildResults() {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setOpaque(false);

        JPanel headingRow = new JPanel(new BorderLayout());
        headingRow.setOpaque(false);
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        resultsTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        resultsSubtitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        text.add(resultsTitle);
        text.add(Box.createRigidArea(new Dimension(0, 3)));
        text.add(resultsSubtitle);
        headingRow.add(text, BorderLayout.WEST);

        upcomingButton.setFont(Theme.bold(11.5f));
        upcomingButton.addActionListener(e -> loadRecommended());
        headingRow.add(upcomingButton, BorderLayout.EAST);
        panel.add(headingRow, BorderLayout.NORTH);

        resultsList.setOpaque(false);
        resultsList.setLayout(new BoxLayout(resultsList, BoxLayout.Y_AXIS));
        resultsList.setBorder(new EmptyBorder(0, 0, 8, 0));

        JPanel viewport = new JPanel(new BorderLayout());
        viewport.setOpaque(false);
        viewport.add(resultsList, BorderLayout.NORTH);
        JScrollPane scroll = Ui.scroll(viewport);
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    // ------------------------------------------------------------------ data

    public void refreshLocations() {
        String originCode = selectedCode(originCombo);
        String destinationCode = selectedCode(destinationCombo);
        List<Location> locations = controller.locations();
        originCombo.removeAllItems();
        destinationCombo.removeAllItems();
        for (Location location : locations) {
            originCombo.addItem(location);
            destinationCombo.addItem(location);
        }
        selectCode(originCombo, originCode == null ? "DEL" : originCode);
        selectCode(destinationCombo, destinationCode == null ? "BOM" : destinationCode);
    }

    private String selectedCode(JComboBox<Location> combo) {
        Location location = (Location) combo.getSelectedItem();
        return location == null ? null : location.getAirportCode();
    }

    private void selectCode(JComboBox<Location> combo, String code) {
        for (int i = 0; i < combo.getItemCount(); i++) {
            Location location = combo.getItemAt(i);
            if (location.getAirportCode().equalsIgnoreCase(code)) {
                combo.setSelectedIndex(i);
                return;
            }
        }
        if (combo.getItemCount() > 0) {
            combo.setSelectedIndex(0);
        }
    }

    private void swapLocations() {
        Location origin = (Location) originCombo.getSelectedItem();
        Location destination = (Location) destinationCombo.getSelectedItem();
        if (origin != null && destination != null) {
            originCombo.setSelectedItem(destination);
            destinationCombo.setSelectedItem(origin);
        }
    }

    private int passengers() {
        return ((Number) passengersSpinner.getValue()).intValue();
    }

    private void runSearch() {
        Location origin = (Location) originCombo.getSelectedItem();
        Location destination = (Location) destinationCombo.getSelectedItem();
        if (origin == null || destination == null) {
            Ui.showError(this, "Select both origin and destination.");
            return;
        }
        if (origin.getId() == destination.getId()) {
            Ui.showError(this, "Origin and destination must be different.");
            return;
        }
        lastCriteria = new FlightSearchCriteria(origin, destination,
                Ui.dateFromSpinner(dateSpinner), passengers());
        loadResults(lastCriteria);
    }

    private void loadResults(FlightSearchCriteria criteria) {
        setSearchBusy(true);
        resultsTitle.setText("Flights from " + criteria.origin().getCity()
                + " to " + criteria.destination().getCity());
        resultsSubtitle.setText(criteria.dateLabel() + "  \u00B7  "
                + criteria.passengers() + " passenger"
                + (criteria.passengers() == 1 ? "" : "s"));

        new SwingWorker<List<Flight>, Void>() {
            @Override
            protected List<Flight> doInBackground() {
                return controller.search(criteria);
            }

            @Override
            protected void done() {
                setSearchBusy(false);
                try {
                    renderFlights(get(), criteria.passengers(),
                            "flight" + (get().size() == 1 ? "" : "s") + " found");
                } catch (Exception e) {
                    Throwable cause = e.getCause() == null ? e : e.getCause();
                    showEmpty("Could not load flights",
                            cause.getMessage() == null ? "Please try again." : cause.getMessage(), true);
                }
            }
        }.execute();
    }

    private void loadRecommended() {
        resultsTitle.setText("Upcoming departures");
        resultsSubtitle.setText("Popular routes departing soon");
        setSearchBusy(true);
        new SwingWorker<List<Flight>, Void>() {
            @Override
            protected List<Flight> doInBackground() {
                return context.getFlightService().upcomingFlights(6);
            }

            @Override
            protected void done() {
                setSearchBusy(false);
                try {
                    renderFlights(get(), 1, "departures");
                } catch (Exception e) {
                    showEmpty("Could not load flights", "Please check the database and try again.", true);
                }
            }
        }.execute();
    }

    private void renderFlights(List<Flight> flights, int passengers, String summary) {
        resultsList.removeAll();
        if (flights.isEmpty()) {
            showEmpty("No flights found",
                    "Try another date, route or a lower passenger count. "
                            + "You can also browse upcoming departures.", true);
            return;
        }
        resultsSubtitle.setText(resultsSubtitle.getText() + "  \u00B7  " + summary);
        for (Flight flight : flights) {
            FlightCard card = new FlightCard(flight, passengers, selected -> openBooking(selected, passengers));
            card.setAlignmentX(Component.CENTER_ALIGNMENT);
            resultsList.add(card);
            resultsList.add(Box.createRigidArea(new Dimension(0, 12)));
        }
        resultsList.add(loadingLabel);
        loadingLabel.setVisible(false);
        resultsList.revalidate();
        resultsList.repaint();
        SwingUtilities.invokeLater(() -> resultsList.scrollRectToVisible(
                new java.awt.Rectangle(0, 0, 1, 1)));
    }

    private void showEmpty(String title, String message, boolean withAction) {
        resultsList.removeAll();
        JButton action = null;
        if (withAction) {
            action = Ui.secondaryButton("Browse upcoming flights");
            action.addActionListener(e -> loadRecommended());
        }
        EmptyStatePanel empty = new EmptyStatePanel("\u2708", title, message, action);
        empty.setAlignmentX(Component.CENTER_ALIGNMENT);
        empty.setMaximumSize(new Dimension(Integer.MAX_VALUE, 440));
        empty.setPreferredSize(new Dimension(0, 380));
        resultsList.add(empty);
        resultsList.revalidate();
        resultsList.repaint();
    }

    private void setSearchBusy(boolean busy) {
        searchButton.setEnabled(!busy);
        searchButton.setText(busy ? "Searching..." : "Search flights");
        upcomingButton.setEnabled(!busy);
        setCursor(busy ? Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR) : Cursor.getDefaultCursor());
    }

    private void openBooking(Flight flight, int passengers) {
        Window window = SwingUtilities.getWindowAncestor(this);
        BookingWizardDialog dialog = new BookingWizardDialog(window, context, flight, passengers, () -> {
            onBookingChanged.run();
            if (lastCriteria != null) {
                loadResults(lastCriteria);
            } else {
                loadRecommended();
            }
        });
        dialog.setVisible(true);
    }
}
