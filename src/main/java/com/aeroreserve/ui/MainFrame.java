package com.aeroreserve.ui;

import com.aeroreserve.AppContext;
import com.aeroreserve.model.User;
import com.aeroreserve.ui.components.Sidebar;

import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.util.List;

/**
 * Main passenger shell: persistent navigation rail plus the search and booking screens.
 */
public class MainFrame extends JFrame {

    public static final String SEARCH = "search";
    public static final String BOOKINGS = "bookings";

    private final AppContext context;
    private final User user;
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel content = new JPanel(cardLayout);
    private final Sidebar sidebar;
    private final SearchPanel searchPanel;
    private final MyBookingsPanel bookingsPanel;

    public MainFrame(AppContext context) {
        this.context = context;
        this.user = context.requireUser();
        setTitle("AeroReserve - Passenger Portal");
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1180, 760));
        setSize(1440, 900);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        content.setBackground(Theme.BG);
        searchPanel = new SearchPanel(context, this::onBookingChanged);
        bookingsPanel = new MyBookingsPanel(context);
        content.add(searchPanel, SEARCH);
        content.add(bookingsPanel, BOOKINGS);

        sidebar = new Sidebar(user, false, List.of(
                new Sidebar.NavItem(SEARCH, "Search flights", "\u2708"),
                new Sidebar.NavItem(BOOKINGS, "My bookings", "\u2630")
        ), this::navigate, this::logout);

        add(sidebar, BorderLayout.WEST);
        add(content, BorderLayout.CENTER);
        sidebar.select(SEARCH);
        bookingsPanel.refresh();
    }

    private void navigate(String key) {
        sidebar.select(key);
        cardLayout.show(content, key);
        if (BOOKINGS.equals(key)) {
            bookingsPanel.refresh();
        } else if (SEARCH.equals(key)) {
            searchPanel.refreshLocations();
        }
    }

    private void onBookingChanged() {
        bookingsPanel.refresh();
    }

    private void logout() {
        int choice = JOptionPane.showConfirmDialog(this,
                "Sign out of AeroReserve?", "Sign out",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) {
            return;
        }
        context.logout();
        dispose();
        LoginFrame.showLogin(context);
    }
}
