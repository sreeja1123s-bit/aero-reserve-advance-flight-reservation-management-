package com.aeroreserve.ui;

import com.aeroreserve.AppContext;
import com.aeroreserve.model.User;
import com.aeroreserve.ui.admin.AdminBookingsPanel;
import com.aeroreserve.ui.admin.AdminCancellationsPanel;
import com.aeroreserve.ui.admin.AdminFlightsPanel;
import com.aeroreserve.ui.admin.AdminPassengersPanel;
import com.aeroreserve.ui.admin.CatalogAdminPanel;
import com.aeroreserve.ui.admin.DashboardPanel;
import com.aeroreserve.ui.components.Sidebar;

import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Administrator shell: dashboard, flight inventory, bookings, passenger register,
 * cancellation audit and reference-data management.
 */
public class AdminFrame extends JFrame {

    private static final String DASHBOARD = "dashboard";
    private static final String FLIGHTS = "flights";
    private static final String BOOKINGS = "bookings";
    private static final String PASSENGERS = "passengers";
    private static final String CANCELLATIONS = "cancellations";
    private static final String CATALOG = "catalog";

    private final AppContext context;
    private final User admin;
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel content = new JPanel(cardLayout);
    private final Sidebar sidebar;
    private final Map<String, JPanel> panels = new LinkedHashMap<>();

    public AdminFrame(AppContext context) {
        this.context = context;
        this.admin = context.requireUser();
        if (!admin.isAdmin()) {
            throw new IllegalStateException("Administrator access is required.");
        }
        setTitle("AeroReserve - Administrator Console");
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1220, 780));
        setSize(1480, 920);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        content.setBackground(Theme.BG);
        register(DASHBOARD, new DashboardPanel(context, this::navigate));
        register(FLIGHTS, new AdminFlightsPanel(context));
        register(BOOKINGS, new AdminBookingsPanel(context));
        register(PASSENGERS, new AdminPassengersPanel(context));
        register(CANCELLATIONS, new AdminCancellationsPanel(context));
        register(CATALOG, new CatalogAdminPanel(context));

        sidebar = new Sidebar(admin, true, List.of(
                new Sidebar.NavItem(DASHBOARD, "Dashboard", "\u25A6"),
                new Sidebar.NavItem(FLIGHTS, "Flights & capacity", "\u2708"),
                new Sidebar.NavItem(BOOKINGS, "Bookings", "\u2630"),
                new Sidebar.NavItem(PASSENGERS, "Passengers", "\u263A"),
                new Sidebar.NavItem(CANCELLATIONS, "Cancellations", "\u2716"),
                new Sidebar.NavItem(CATALOG, "Airports & extras", "\u2699")
        ), this::navigate, this::logout);

        add(sidebar, BorderLayout.WEST);
        add(content, BorderLayout.CENTER);
        navigate(DASHBOARD);
    }

    private void register(String key, JPanel panel) {
        panels.put(key, panel);
        content.add(panel, key);
    }

    public void navigate(String key) {
        sidebar.select(key);
        cardLayout.show(content, key);
        JPanel panel = panels.get(key);
        if (panel instanceof Refreshable refreshable) {
            refreshable.refresh();
        }
    }

    private void logout() {
        int choice = JOptionPane.showConfirmDialog(this,
                "Sign out of the administrator console?", "Sign out",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) {
            return;
        }
        context.logout();
        dispose();
        LoginFrame.showLogin(context);
    }
}
