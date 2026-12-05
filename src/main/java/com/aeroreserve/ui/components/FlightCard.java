package com.aeroreserve.ui.components;

import com.aeroreserve.model.Flight;
import com.aeroreserve.ui.Theme;
import com.aeroreserve.ui.Ui;
import com.aeroreserve.utils.Formats;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;

/**
 * Flight result card with airline, schedule, price and availability.
 */
public class FlightCard extends RoundedPanel {

    public interface Listener {
        void onSelect(Flight flight);
    }

    public FlightCard(Flight flight, int passengers, Listener listener) {
        super(new BorderLayout(16, 0), Color.WHITE, 18, true);
        setBorder(new EmptyBorder(16, 18, 16, 18));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, 132));

        add(buildAirline(flight), BorderLayout.WEST);
        add(buildSchedule(flight), BorderLayout.CENTER);
        add(buildPrice(flight, passengers, listener), BorderLayout.EAST);
    }

    private JPanel buildAirline(Flight flight) {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setPreferredSize(new Dimension(132, 0));

        GlyphBadge badge = new GlyphBadge(Formats.initials(flight.getAirline()),
                new Color(0xE7F1FC), Theme.PRIMARY, 42, false);
        badge.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(badge);
        panel.add(Box.createRigidArea(new Dimension(0, 8)));

        JLabel airline = Ui.label(flight.getAirline(), Theme.bold(11.5f), Theme.TEXT);
        airline.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(airline);
        JLabel number = Ui.label(flight.getFlightNumber(), Theme.regular(10.5f), Theme.MUTED);
        number.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(number);
        return panel;
    }

    private JPanel buildSchedule(Flight flight) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setOpaque(false);

        JPanel times = new JPanel();
        times.setOpaque(false);
        times.setLayout(new BoxLayout(times, BoxLayout.X_AXIS));

        times.add(timeBlock(flight.getDepartureTime() == null ? "--:--"
                        : Formats.time(flight.getDepartureTime()),
                flight.getOriginCode(), flight.getOriginCity(), "DEPART", SwingConstants.LEFT));

        JPanel middle = new JPanel();
        middle.setOpaque(false);
        middle.setLayout(new BoxLayout(middle, BoxLayout.Y_AXIS));
        middle.setBorder(new EmptyBorder(14, 0, 0, 0));
        JLabel duration = Ui.label(Formats.duration(flight.getDurationMinutes()),
                Theme.regular(10f), Theme.MUTED);
        duration.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel line = Ui.label("\u2014\u2014\u2014\u2014", Theme.regular(9f), new Color(0xC3D3E6));
        line.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel nonStop = Ui.label("Non-stop", Theme.bold(9.5f), Theme.SUCCESS);
        nonStop.setAlignmentX(Component.CENTER_ALIGNMENT);
        middle.add(line);
        middle.add(duration);
        middle.add(nonStop);
        middle.setPreferredSize(new Dimension(112, 60));
        middle.setMaximumSize(new Dimension(112, 60));
        times.add(middle);

        String arrival = flight.getArrivalTime() == null ? "--:--" : Formats.time(flight.getArrivalTime());
        times.add(timeBlock(arrival + (flight.arrivesNextDay() ? " +1" : ""),
                flight.getDestinationCode(), flight.getDestinationCity(), "ARRIVE", SwingConstants.RIGHT));
        panel.add(times, BorderLayout.CENTER);

        JPanel note = new JPanel(new BorderLayout());
        note.setOpaque(false);
        note.setBorder(new EmptyBorder(4, 0, 0, 0));
        JLabel cancellation = Ui.label("Free cancellation up to 2 hours before departure",
                Theme.regular(9.5f), Theme.SUBTLE);
        note.add(cancellation, BorderLayout.WEST);
        panel.add(note, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel timeBlock(String time, String code, String city, String caption, int align) {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        JLabel captionLabel = Ui.label(caption, Theme.bold(8.5f), Theme.SUBTLE);
        JLabel timeLabel = Ui.label(time, Theme.bold(21f), Theme.TEXT);
        JLabel codeLabel = Ui.label(code, Theme.bold(11f), Theme.PRIMARY);
        JLabel cityLabel = Ui.label(city, Theme.regular(9.5f), Theme.MUTED);
        JLabel[] labels = {captionLabel, timeLabel, codeLabel, cityLabel};
        for (JLabel label : labels) {
            label.setAlignmentX(align == SwingConstants.RIGHT
                    ? Component.RIGHT_ALIGNMENT : Component.LEFT_ALIGNMENT);
            panel.add(label);
        }
        panel.setPreferredSize(new Dimension(104, 96));
        panel.setMaximumSize(new Dimension(104, 96));
        return panel;
    }

    private JPanel buildPrice(Flight flight, int passengers, Listener listener) {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setPreferredSize(new Dimension(150, 0));

        JLabel price = Ui.label(Formats.money(flight.getBasePrice()), Theme.bold(20f), Theme.PRIMARY);
        price.setAlignmentX(Component.RIGHT_ALIGNMENT);
        JLabel per = Ui.label("per passenger", Theme.regular(9.5f), Theme.MUTED);
        per.setAlignmentX(Component.RIGHT_ALIGNMENT);
        panel.add(price);
        panel.add(per);
        panel.add(Box.createRigidArea(new Dimension(0, 5)));

        boolean hasSeats = flight.getAvailableSeats() >= passengers && flight.isBookable();
        Color badgeFg = hasSeats ? Theme.SUCCESS : Theme.DANGER;
        Color badgeBg = hasSeats ? Theme.SUCCESS_BG : Theme.DANGER_BG;
        String seatText = hasSeats
                ? (flight.isLowAvailability()
                ? "Only " + flight.getAvailableSeats() + " seats left"
                : flight.getAvailableSeats() + " seats available")
                : "Not enough seats";
        PillLabel seats = new PillLabel(seatText, badgeFg, badgeBg);
        seats.setFont(Theme.bold(9f));
        seats.setAlignmentX(Component.RIGHT_ALIGNMENT);
        panel.add(seats);
        panel.add(Box.createRigidArea(new Dimension(0, 7)));

        JButton select = Ui.primaryButton("Select");
        select.setFont(Theme.bold(12f));
        select.setBorder(new EmptyBorder(8, 20, 8, 20));
        select.setAlignmentX(Component.RIGHT_ALIGNMENT);
        select.setEnabled(hasSeats);
        select.addActionListener(e -> listener.onSelect(flight));
        panel.add(select);
        return panel;
    }
}
