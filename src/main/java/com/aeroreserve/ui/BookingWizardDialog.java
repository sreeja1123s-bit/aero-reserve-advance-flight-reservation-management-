package com.aeroreserve.ui;

import com.aeroreserve.AppContext;
import com.aeroreserve.controller.BookingController;
import com.aeroreserve.model.AddOn;
import com.aeroreserve.model.Booking;
import com.aeroreserve.model.BookingDraft;
import com.aeroreserve.model.Flight;
import com.aeroreserve.model.Gender;
import com.aeroreserve.model.Passenger;
import com.aeroreserve.model.PaymentMethod;
import com.aeroreserve.model.PaymentRequest;
import com.aeroreserve.model.PaymentResult;
import com.aeroreserve.model.Seat;
import com.aeroreserve.model.User;
import com.aeroreserve.ui.components.GlyphBadge;
import com.aeroreserve.ui.components.GradientPanel;
import com.aeroreserve.ui.components.PillLabel;
import com.aeroreserve.ui.components.RoundedPanel;
import com.aeroreserve.ui.components.SeatButton;
import com.aeroreserve.ui.components.StepIndicator;
import com.aeroreserve.ui.components.SuccessIcon;
import com.aeroreserve.utils.AppException;
import com.aeroreserve.utils.Formats;
import com.aeroreserve.utils.ValidationException;
import com.aeroreserve.utils.Validators;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextPane;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;
import javax.swing.text.html.HTMLEditorKit;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Five-step booking wizard: passengers, seats, extras, review and simulated payment.
 */
public class BookingWizardDialog extends JDialog {

    private static final String[] STEP_NAMES = {
            "Passengers", "Seats", "Extras", "Review", "Payment"
    };

    private final AppContext context;
    private final BookingController controller;
    private final User user;
    private final Flight flight;
    private final int passengerCount;
    private final Runnable onComplete;

    private final BookingDraft draft;
    private final CardLayout stepLayout = new CardLayout();
    private final JPanel stepPanel = new JPanel(stepLayout);
    private final StepIndicator stepIndicator = new StepIndicator(STEP_NAMES);
    private final JButton backButton = Ui.ghostButton("Back");
    private final JButton nextButton = Ui.primaryButton("Continue");
    private final JLabel errorLabel = Ui.errorLabel();
    private final JPanel footer = new JPanel(new BorderLayout());

    private final List<PassengerForm> forms = new ArrayList<>();
    private JTextField contactEmailField;
    private JTextField contactPhoneField;

    private final JPanel seatRows = new JPanel();
    private final JLabel seatCounter = Ui.label("0 seats selected", Theme.bold(12), Theme.PRIMARY);
    private List<Seat> seatCache = new ArrayList<>();
    private boolean updatingSeats;

    private final JPanel addOnList = new JPanel();
    private final JPanel extrasSummary = new JPanel();
    private final List<AddOn> addOns = new ArrayList<>();
    private final Map<Long, JCheckBox> addOnChecks = new LinkedHashMap<>();

    private final JPanel reviewPanel = new JPanel(new BorderLayout());
    private JTextPane reviewPane;

    private final JComboBox<PaymentMethod> methodCombo = new JComboBox<>(PaymentMethod.values());
    private final CardLayout paymentFieldsLayout = new CardLayout();
    private final JPanel paymentFields = new JPanel(paymentFieldsLayout);
    private final JTextField cardNumber = Ui.textField("4111 1111 1111 1111");
    private final JTextField cardHolder = Ui.textField("Name on card");
    private final JTextField expiry = Ui.textField("MM/YY");
    private final JTextField cvv = Ui.textField("CVV");
    private final JComboBox<String> bankCombo = Ui.combo();
    private final JTextField netBankingUser = Ui.textField("Net banking user ID");
    private final JTextField upiField = Ui.textField("name@upi");
    private final JButton payButton = Ui.primaryButton("Pay securely");
    private final JLabel payAmountLabel = Ui.label("", Theme.bold(24), Theme.PRIMARY);

    private int step;
    private Booking pendingBooking;
    private boolean completed;
    private boolean completionNotified;

    public BookingWizardDialog(Window owner, AppContext context, Flight flight,
                               int passengerCount, Runnable onComplete) {
        super(owner, "Book " + flight.getRouteCodes(), ModalityType.APPLICATION_MODAL);
        this.context = context;
        this.controller = context.getBookingController();
        this.user = context.requireUser();
        this.flight = flight;
        this.passengerCount = passengerCount;
        this.onComplete = onComplete;
        this.draft = new BookingDraft(flight, passengerCount);

        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setSize(1120, 830);
        setMinimumSize(new Dimension(980, 720));
        setLocationRelativeTo(owner);
        setLayout(new BorderLayout());
        getContentPane().setBackground(Theme.BG);

        add(buildHeader(), BorderLayout.NORTH);
        buildStepPanel();
        add(stepPanel, BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                handleClose();
            }
        });

        showStep(0);
    }

    // ------------------------------------------------------------------ header

    private JPanel buildHeader() {
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(false);

        GradientPanel header = GradientPanel.hero(new BorderLayout());
        header.setBorder(new EmptyBorder(18, 24, 18, 24));

        JPanel routeBox = new JPanel();
        routeBox.setOpaque(false);
        routeBox.setLayout(new BoxLayout(routeBox, BoxLayout.Y_AXIS));
        JLabel caption = Ui.label("BOOKING WIZARD", Theme.bold(9.5f), new Color(0xB9D9F7));
        JLabel route = Ui.label(flight.getOriginCity() + "  \u2192  " + flight.getDestinationCity(),
                Theme.bold(25), Color.WHITE);
        JLabel detail = Ui.label(flight.getFlightNumber() + "  \u00B7  " + flight.getAirline()
                        + "  \u00B7  " + Formats.dateWithDay(flight.getDepartureTime())
                        + "  \u00B7  " + Formats.time(flight.getDepartureTime()),
                Theme.regular(11.5f), new Color(0xD7E9FA));
        caption.setAlignmentX(Component.LEFT_ALIGNMENT);
        route.setAlignmentX(Component.LEFT_ALIGNMENT);
        detail.setAlignmentX(Component.LEFT_ALIGNMENT);
        routeBox.add(caption);
        routeBox.add(Box.createRigidArea(new Dimension(0, 4)));
        routeBox.add(route);
        routeBox.add(Box.createRigidArea(new Dimension(0, 4)));
        routeBox.add(detail);
        header.add(routeBox, BorderLayout.WEST);

        JPanel right = new JPanel();
        right.setOpaque(false);
        right.setLayout(new BoxLayout(right, BoxLayout.Y_AXIS));
        PillLabel passengers = new PillLabel(passengerCount + " passenger"
                + (passengerCount == 1 ? "" : "s"),
                new Color(0xB9E6FF), new Color(255, 255, 255, 24));
        JLabel price = Ui.label(Formats.money(flight.getBasePrice()) + " onwards",
                Theme.bold(12), Color.WHITE);
        JButton close = new JButton("\u2715");
        close.setFont(Theme.bold(15));
        close.setForeground(new Color(0xD7E9FA));
        close.setContentAreaFilled(false);
        close.setBorder(new EmptyBorder(2, 8, 2, 2));
        close.setFocusPainted(false);
        close.setAlignmentX(Component.RIGHT_ALIGNMENT);
        close.addActionListener(e -> handleClose());
        passengers.setAlignmentX(Component.RIGHT_ALIGNMENT);
        price.setAlignmentX(Component.RIGHT_ALIGNMENT);
        right.add(passengers);
        right.add(Box.createRigidArea(new Dimension(0, 6)));
        right.add(price);
        right.add(Box.createRigidArea(new Dimension(0, 4)));
        right.add(close);
        header.add(right, BorderLayout.EAST);

        wrapper.add(header, BorderLayout.NORTH);

        JPanel indicator = new JPanel(new BorderLayout());
        indicator.setBackground(Color.WHITE);
        indicator.setBorder(new EmptyBorder(8, 34, 4, 34));
        indicator.add(stepIndicator, BorderLayout.CENTER);
        wrapper.add(indicator, BorderLayout.SOUTH);
        return wrapper;
    }

    // ------------------------------------------------------------------ steps

    private void buildStepPanel() {
        stepPanel.setOpaque(false);
        stepPanel.setBorder(new EmptyBorder(6, 24, 4, 24));
        stepPanel.add(wrapScroll(buildPassengerStep()), "step0");
        stepPanel.add(buildSeatStep(), "step1");
        stepPanel.add(buildExtrasStep(), "step2");
        stepPanel.add(buildReviewStep(), "step3");
        stepPanel.add(buildPaymentStep(), "step4");
    }

    private JScrollPane wrapScroll(JPanel content) {
        content.setOpaque(false);
        JPanel viewport = new JPanel(new BorderLayout());
        viewport.setOpaque(false);
        viewport.add(content, BorderLayout.NORTH);
        return Ui.scroll(viewport);
    }

    // Step 1: passenger details ------------------------------------------------

    private JPanel buildPassengerStep() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(new EmptyBorder(4, 6, 12, 6));

        RoundedPanel contact = new RoundedPanel(new BorderLayout(), Color.WHITE, 16, true);
        contact.setBorder(new EmptyBorder(16, 18, 16, 18));
        contact.setAlignmentX(Component.LEFT_ALIGNMENT);
        contact.setMaximumSize(new Dimension(Integer.MAX_VALUE, 116));
        JPanel contactText = new JPanel();
        contactText.setOpaque(false);
        contactText.setLayout(new BoxLayout(contactText, BoxLayout.Y_AXIS));
        JLabel title = Ui.subheading("Contact details");
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel hint = Ui.small("We will send the confirmation and e-ticket to this address.");
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        contactText.add(title);
        contactText.add(Box.createRigidArea(new Dimension(0, 3)));
        contactText.add(hint);
        contact.add(contactText, BorderLayout.NORTH);

        JPanel contactFields = new JPanel(new GridBagLayout());
        contactFields.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 0, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1;
        contactEmailField = Ui.textField("you@example.com");
        contactEmailField.setText(user.getEmail());
        contactPhoneField = Ui.textField("10-digit mobile number");
        contactPhoneField.setText(user.getPhone());
        contactFields.add(Ui.labeled("Email address", contactEmailField), gbc);
        gbc.gridx = 1;
        contactFields.add(Ui.labeled("Mobile number", contactPhoneField), gbc);
        contact.add(contactFields, BorderLayout.CENTER);
        panel.add(contact);
        panel.add(Box.createRigidArea(new Dimension(0, 14)));

        for (int i = 0; i < passengerCount; i++) {
            PassengerForm form = new PassengerForm(i, draft.getPassenger(i));
            forms.add(form);
            form.card.setAlignmentX(Component.LEFT_ALIGNMENT);
            panel.add(form.card);
            panel.add(Box.createRigidArea(new Dimension(0, 12)));
        }
        return panel;
    }

    private final class PassengerForm {

        private final RoundedPanel card = new RoundedPanel(new BorderLayout(), Color.WHITE, 16, true);
        private final JTextField name = Ui.textField("Full name as per ID");
        private final JSpinner age = new JSpinner(new SpinnerNumberModel(30, 1, 120, 1));
        private final JComboBox<Gender> gender = new JComboBox<>(Gender.values());
        private final JTextField email = Ui.textField("passenger@example.com");
        private final JTextField phone = Ui.textField("10-digit mobile number");
        private final JTextField passport = Ui.textField("Optional");

        PassengerForm(int index, Passenger initial) {
            card.setBorder(new EmptyBorder(16, 18, 16, 18));
            card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 238));

            JPanel heading = new JPanel(new BorderLayout());
            heading.setOpaque(false);
            JPanel titleBox = new JPanel();
            titleBox.setOpaque(false);
            titleBox.setLayout(new BoxLayout(titleBox, BoxLayout.X_AXIS));
            GlyphBadge badge = new GlyphBadge(String.valueOf(index + 1),
                    Theme.SOFT_BLUE, Theme.PRIMARY, 30, true);
            titleBox.add(badge);
            titleBox.add(Box.createRigidArea(new Dimension(10, 0)));
            JLabel title = Ui.subheading("Passenger " + (index + 1));
            titleBox.add(title);
            heading.add(titleBox, BorderLayout.WEST);
            PillLabel seatClass = new PillLabel("Economy or Business seat",
                    Theme.MUTED, new Color(0xF1F5F9));
            heading.add(seatClass, BorderLayout.EAST);
            card.add(heading, BorderLayout.NORTH);

            age.setPreferredSize(new Dimension(90, 40));
            age.setFont(Theme.regular(13f));
            gender.setPreferredSize(new Dimension(140, 40));

            JPanel fields = new JPanel(new GridBagLayout());
            fields.setOpaque(false);
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.insets = new Insets(6, 6, 0, 6);
            gbc.fill = GridBagConstraints.HORIZONTAL;

            gbc.gridx = 0;
            gbc.gridy = 0;
            gbc.gridwidth = 2;
            gbc.weightx = 1;
            fields.add(Ui.labeled("Full name", name), gbc);

            gbc.gridy = 1;
            gbc.gridwidth = 1;
            gbc.gridx = 0;
            fields.add(Ui.labeled("Age", age), gbc);
            gbc.gridx = 1;
            fields.add(Ui.labeled("Gender", gender), gbc);

            gbc.gridy = 2;
            gbc.gridx = 0;
            fields.add(Ui.labeled("Email address", email), gbc);
            gbc.gridx = 1;
            fields.add(Ui.labeled("Mobile number", phone), gbc);

            gbc.gridy = 3;
            gbc.gridx = 0;
            fields.add(Ui.labeled("Passport / ID number (optional)", passport), gbc);
            card.add(fields, BorderLayout.CENTER);

            if (index == 0) {
                name.setText(user.getFullName());
                email.setText(user.getEmail());
                phone.setText(user.getPhone());
            }
            if (initial != null) {
                if (initial.getFullName() != null) name.setText(initial.getFullName());
                if (initial.getEmail() != null) email.setText(initial.getEmail());
                if (initial.getPhone() != null) phone.setText(initial.getPhone());
                if (initial.getPassportNumber() != null) passport.setText(initial.getPassportNumber());
                if (initial.getAge() > 0) age.setValue(initial.getAge());
                if (initial.getGender() != null) gender.setSelectedItem(initial.getGender());
            }
            name.setPreferredSize(new Dimension(330, 40));
        }

        Passenger applyTo(Passenger passenger) {
            passenger.setFullName(Validators.personName(name.getText(),
                    "Passenger " + (index() + 1) + " name"));
            passenger.setAge(Validators.age((Integer) age.getValue()));
            passenger.setGender((Gender) gender.getSelectedItem());
            passenger.setEmail(Validators.email(email.getText()));
            passenger.setPhone(Validators.phone(phone.getText()));
            passenger.setPassportNumber(Validators.optionalText(passport.getText(),
                    "Passport / ID number", 24));
            name.setText(passenger.getFullName());
            email.setText(passenger.getEmail());
            phone.setText(passenger.getPhone());
            return passenger;
        }

        private int index() {
            return forms.indexOf(this);
        }
    }

    // Step 2: seats -------------------------------------------------------------

    private JPanel buildSeatStep() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setOpaque(false);
        panel.setBorder(new EmptyBorder(6, 6, 12, 6));

        RoundedPanel header = new RoundedPanel(new BorderLayout(), Color.WHITE, 16, true);
        header.setBorder(new EmptyBorder(14, 18, 14, 18));

        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        JLabel title = Ui.subheading("Choose your seats");
        JLabel hint = Ui.small("Select exactly " + passengerCount + " seat"
                + (passengerCount == 1 ? "" : "s") + ". Business seats include extra legroom.");
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        text.add(title);
        text.add(Box.createRigidArea(new Dimension(0, 3)));
        text.add(hint);
        header.add(text, BorderLayout.WEST);

        JPanel right = new JPanel();
        right.setOpaque(false);
        right.setLayout(new BoxLayout(right, BoxLayout.X_AXIS));
        seatCounter.setBorder(new EmptyBorder(0, 0, 0, 12));
        JButton auto = Ui.secondaryButton("Auto-select");
        auto.addActionListener(e -> autoSelectSeats());
        right.add(seatCounter);
        right.add(auto);
        header.add(right, BorderLayout.EAST);
        panel.add(header, BorderLayout.NORTH);

        RoundedPanel legend = new RoundedPanel(new FlowLayout(FlowLayout.LEFT, 14, 3),
                new Color(0xF8FAFD), 12, false);
        legend.setBorder(new EmptyBorder(6, 8, 6, 8));
        legend.add(legendItem("Available", Color.WHITE, new Color(0xC9D8EA)));
        legend.add(legendItem("Selected", Theme.PRIMARY, Theme.PRIMARY));
        legend.add(legendItem("Business", Theme.GOLD_BG, new Color(0xE7C878)));
        legend.add(legendItem("Occupied", new Color(0xE9EEF5), new Color(0xE2E8F0)));
        panel.add(legend, BorderLayout.SOUTH);

        seatRows.setOpaque(false);
        seatRows.setLayout(new BoxLayout(seatRows, BoxLayout.Y_AXIS));
        seatRows.setBorder(new EmptyBorder(4, 4, 12, 4));
        seatRows.add(new JLabel("Loading seat map..."));
        JPanel viewport = new JPanel(new BorderLayout());
        viewport.setOpaque(false);
        viewport.add(seatRows, BorderLayout.NORTH);
        JScrollPane scroll = Ui.scroll(viewport);
        scroll.getViewport().setBackground(new Color(0xF8FAFD));
        RoundedPanel mapCard = new RoundedPanel(new BorderLayout(), Color.WHITE, 16, true);
        mapCard.setBorder(new EmptyBorder(12, 12, 12, 12));
        mapCard.add(scroll, BorderLayout.CENTER);
        panel.add(mapCard, BorderLayout.CENTER);
        return panel;
    }

    private JPanel legendItem(String label, Color fill, Color border) {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        JPanel swatch = new JPanel();
        swatch.setPreferredSize(new Dimension(16, 16));
        swatch.setBackground(fill);
        swatch.setBorder(javax.swing.BorderFactory.createLineBorder(border, 1));
        panel.add(swatch);
        panel.add(Ui.small(" " + label));
        return panel;
    }

    private void refreshSeatMap() {
        try {
            seatCache = context.getFlightSearchController().seatMap(flight.getId());
            // Drop selections that were taken by another booking in the meantime.
            for (Seat seat : new ArrayList<>(draft.getSelectedSeatList())) {
                boolean stillAvailable = seatCache.stream()
                        .anyMatch(current -> current.getId() == seat.getId() && current.isAvailable());
                if (!stillAvailable) {
                    draft.removeSeat(seat.getId());
                }
            }
            renderSeatRows();
        } catch (RuntimeException e) {
            seatRows.removeAll();
            seatRows.add(Ui.label("Could not load the seat map: " + e.getMessage(),
                    Theme.regular(12), Theme.DANGER));
            seatRows.revalidate();
            seatRows.repaint();
        }
    }

    private void renderSeatRows() {
        updatingSeats = true;
        seatRows.removeAll();
        Map<Integer, List<Seat>> businessRows = groupRows(seatCache, true);
        Map<Integer, List<Seat>> economyRows = groupRows(seatCache, false);

        addCabinHeader("Business class", "Extra legroom \u00B7 " + Formats.money(
                flight.getBasePrice().multiply(com.aeroreserve.config.AppConfig.businessMultiplier())),
                Theme.GOLD);
        for (Map.Entry<Integer, List<Seat>> entry : businessRows.entrySet()) {
            seatRows.add(buildSeatRow(entry.getKey(), entry.getValue()));
        }
        seatRows.add(Box.createRigidArea(new Dimension(0, 14)));

        addCabinHeader("Economy class", "Best value \u00B7 " + Formats.money(flight.getBasePrice()),
                Theme.PRIMARY);
        for (Map.Entry<Integer, List<Seat>> entry : economyRows.entrySet()) {
            seatRows.add(buildSeatRow(entry.getKey(), entry.getValue()));
        }
        updatingSeats = false;
        updateSeatCounter();
        seatRows.revalidate();
        seatRows.repaint();
    }

    private Map<Integer, List<Seat>> groupRows(List<Seat> seats, boolean business) {
        Map<Integer, List<Seat>> rows = new LinkedHashMap<>();
        seats.stream()
                .filter(seat -> seat.isBusiness() == business)
                .sorted((left, right) -> {
                    int byRow = Integer.compare(left.getRow(), right.getRow());
                    return byRow != 0 ? byRow : left.getColumn().compareTo(right.getColumn());
                })
                .forEach(seat -> rows.computeIfAbsent(seat.getRow(), key -> new ArrayList<>()).add(seat));
        return rows;
    }

    private void addCabinHeader(String title, String subtitle, Color color) {
        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.X_AXIS));
        header.setBorder(new EmptyBorder(8, 6, 8, 6));
        JLabel label = Ui.label(title, Theme.bold(13), color);
        header.add(label);
        header.add(Box.createRigidArea(new Dimension(10, 0)));
        header.add(Ui.small(subtitle));
        header.add(Box.createHorizontalGlue());
        header.setAlignmentX(Component.LEFT_ALIGNMENT);
        seatRows.add(header);
    }

    private JPanel buildSeatRow(int rowNumber, List<Seat> seats) {
        JPanel row = new JPanel();
        row.setOpaque(false);
        row.setLayout(new BoxLayout(row, BoxLayout.X_AXIS));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setBorder(new EmptyBorder(2, 4, 2, 4));

        JLabel number = Ui.label(String.valueOf(rowNumber), Theme.bold(10.5f), Theme.SUBTLE);
        number.setPreferredSize(new Dimension(26, 34));
        number.setHorizontalAlignment(SwingConstants.CENTER);
        row.add(number);
        row.add(Box.createRigidArea(new Dimension(20, 0)));

        for (Seat seat : seats) {
            SeatButton button = new SeatButton(seat);
            if (draft.isSeatSelected(seat.getId())) {
                button.setSelected(true);
            }
            button.addActionListener(e -> handleSeatToggle(button));
            row.add(button);
            String column = seat.getColumn();
            row.add(Box.createRigidArea(new Dimension("C".equals(column) ? 22 : 5, 0)));
        }
        row.add(Box.createHorizontalGlue());
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        return row;
    }

    private void handleSeatToggle(SeatButton button) {
        if (updatingSeats) {
            return;
        }
        Seat seat = button.getSeat();
        if (button.isSelected()) {
            if (draft.isSeatSelected(seat.getId())) {
                return;
            }
            if (!draft.addSeat(seat)) {
                updatingSeats = true;
                button.setSelected(false);
                updatingSeats = false;
                Ui.showError(errorLabel, "You can select exactly " + passengerCount
                        + " seat" + (passengerCount == 1 ? "" : "s") + ".");
                return;
            }
            Ui.clearError(errorLabel);
        } else {
            draft.removeSeat(seat.getId());
        }
        updateSeatCounter();
    }

    private void autoSelectSeats() {
        draft.clearSeats();
        // Prefer economy, then business, so the suggested seats are the best value.
        List<Seat> ordered = seatCache.stream()
                .filter(Seat::isAvailable)
                .sorted((left, right) -> Boolean.compare(left.isBusiness(), right.isBusiness()))
                .toList();
        for (Seat seat : ordered) {
            if (draft.addSeat(seat) && draft.getSelectedSeatList().size() == passengerCount) {
                break;
            }
        }
        renderSeatRows();
        Ui.clearError(errorLabel);
    }

    private void updateSeatCounter() {
        int selected = draft.getSelectedSeatList().size();
        seatCounter.setText(selected + " of " + passengerCount + " selected");
    }

    // Step 3: extras ------------------------------------------------------------

    private JPanel buildExtrasStep() {
        JPanel panel = new JPanel(new BorderLayout(14, 0));
        panel.setOpaque(false);
        panel.setBorder(new EmptyBorder(6, 6, 12, 6));

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));

        RoundedPanel intro = new RoundedPanel(new BorderLayout(), Color.WHITE, 16, true);
        intro.setBorder(new EmptyBorder(14, 18, 14, 18));
        intro.setMaximumSize(new Dimension(Integer.MAX_VALUE, 78));
        JPanel introText = new JPanel();
        introText.setOpaque(false);
        introText.setLayout(new BoxLayout(introText, BoxLayout.Y_AXIS));
        JLabel title = Ui.subheading("Make your journey comfortable");
        JLabel hint = Ui.small("Optional services can make your trip easier. Prices update instantly.");
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        introText.add(title);
        introText.add(Box.createRigidArea(new Dimension(0, 3)));
        introText.add(hint);
        intro.add(introText, BorderLayout.CENTER);
        left.add(intro);
        left.add(Box.createRigidArea(new Dimension(0, 12)));

        addOnList.setOpaque(false);
        addOnList.setLayout(new BoxLayout(addOnList, BoxLayout.Y_AXIS));
        addOns.addAll(context.getFlightSearchController().addOns());
        for (AddOn addOn : addOns) {
            addOnList.add(buildAddOnCard(addOn));
            addOnList.add(Box.createRigidArea(new Dimension(0, 10)));
        }
        left.add(addOnList);
        left.add(Box.createVerticalGlue());

        JPanel viewport = new JPanel(new BorderLayout());
        viewport.setOpaque(false);
        viewport.add(left, BorderLayout.NORTH);
        JScrollPane scroll = Ui.scroll(viewport);
        panel.add(scroll, BorderLayout.CENTER);

        RoundedPanel summary = new RoundedPanel(new BorderLayout(), Color.WHITE, 16, true);
        summary.setBorder(new EmptyBorder(16, 18, 16, 18));
        summary.setPreferredSize(new Dimension(300, 0));
        extrasSummary.setOpaque(false);
        extrasSummary.setLayout(new BoxLayout(extrasSummary, BoxLayout.Y_AXIS));
        summary.add(extrasSummary, BorderLayout.NORTH);
        panel.add(summary, BorderLayout.EAST);
        updateExtrasSummary();
        return panel;
    }

    private JPanel buildAddOnCard(AddOn addOn) {
        RoundedPanel card = new RoundedPanel(new BorderLayout(12, 0), Color.WHITE, 14, true);
        card.setBorder(new EmptyBorder(14, 16, 14, 16));
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 82));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);

        GlyphBadge badge = new GlyphBadge(glyphFor(addOn), Theme.SOFT_BLUE,
                Theme.PRIMARY, 38, false);
        card.add(badge, BorderLayout.WEST);

        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        JLabel name = Ui.label(addOn.getName(), Theme.bold(12.5f), Theme.TEXT);
        JLabel description = Ui.label(addOn.getDescription(), Theme.regular(10.5f), Theme.MUTED);
        JLabel price = Ui.label(addOn.getPriceLabel(), Theme.bold(10.5f), Theme.PRIMARY);
        name.setAlignmentX(Component.LEFT_ALIGNMENT);
        description.setAlignmentX(Component.LEFT_ALIGNMENT);
        price.setAlignmentX(Component.LEFT_ALIGNMENT);
        text.add(name);
        text.add(Box.createRigidArea(new Dimension(0, 2)));
        text.add(description);
        text.add(Box.createRigidArea(new Dimension(0, 2)));
        text.add(price);
        card.add(text, BorderLayout.CENTER);

        JCheckBox check = new JCheckBox();
        check.setOpaque(false);
        check.setSelected(draft.isAddOnSelected(addOn.getId()));
        check.addActionListener(e -> {
            draft.setAddOn(addOn, check.isSelected());
            updateExtrasSummary();
        });
        addOnChecks.put(addOn.getId(), check);
        card.add(check, BorderLayout.EAST);
        return card;
    }

    private String glyphFor(AddOn addOn) {
        String code = addOn.getCode() == null ? "" : addOn.getCode().toUpperCase(Locale.ROOT);
        if (code.contains("BAG")) return "\u2691";
        if (code.contains("MEAL")) return "\u2615";
        if (code.contains("INSUR")) return "\u26E8";
        if (code.contains("PRIOR")) return "\u2B50";
        if (code.contains("LOUNGE")) return "\u2302";
        return "\u2726";
    }

    private void updateExtrasSummary() {
        extrasSummary.removeAll();
        JLabel title = Ui.subheading("Fare summary");
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        extrasSummary.add(title);
        extrasSummary.add(Box.createRigidArea(new Dimension(0, 12)));
        extrasSummary.add(summaryRow("Seats", Formats.money(draft.getBaseFare()), false));
        extrasSummary.add(summaryRow("Taxes & fees", Formats.money(draft.getTaxes()), false));
        extrasSummary.add(summaryRow("Extras", Formats.money(draft.getAddOnTotal()), false));
        extrasSummary.add(Box.createRigidArea(new Dimension(0, 6)));
        extrasSummary.add(divider());
        extrasSummary.add(Box.createRigidArea(new Dimension(0, 6)));
        extrasSummary.add(summaryRow("Total", Formats.money(draft.getTotalAmount()), true));
        extrasSummary.add(Box.createRigidArea(new Dimension(0, 12)));
        JLabel note = Ui.small("<html>Fares are recalculated from the database when you pay.</html>");
        note.setAlignmentX(Component.LEFT_ALIGNMENT);
        extrasSummary.add(note);
        extrasSummary.revalidate();
        extrasSummary.repaint();
    }

    // Step 4: review ------------------------------------------------------------

    private JPanel buildReviewStep() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setOpaque(false);
        panel.setBorder(new EmptyBorder(6, 6, 12, 6));

        RoundedPanel card = new RoundedPanel(new BorderLayout(), Color.WHITE, 16, true);
        card.setBorder(new EmptyBorder(18, 22, 18, 22));
        reviewPane = new JTextPane();
        reviewPane.setEditable(false);
        reviewPane.setOpaque(false);
        reviewPane.setEditorKit(new HTMLEditorKit());
        card.add(Ui.scroll(reviewPane), BorderLayout.CENTER);
        panel.add(card, BorderLayout.CENTER);
        reviewPanel.add(panel, BorderLayout.CENTER);
        return reviewPanel;
    }

    private void rebuildReview() {
        draft.assignSeatsToPassengers();
        reviewPane.setText(buildReviewHtml());
        reviewPane.setCaretPosition(0);
    }

    private String buildReviewHtml() {
        StringBuilder html = new StringBuilder();
        html.append("<html><head><style>")
                .append("body{font-family:'Segoe UI',Arial,sans-serif;color:#0f172a;font-size:12px;}")
                .append("h2{color:#0b3c7a;font-size:18px;margin:0 0 4px 0;}")
                .append("h3{color:#0b3c7a;font-size:13px;margin:18px 0 6px 0;}")
                .append("table{width:100%;border-collapse:collapse;}")
                .append("td{padding:5px 4px;border-bottom:1px solid #eef2f7;}")
                .append(".muted{color:#64748b;}")
                .append(".right{text-align:right;}")
                .append(".total{font-size:15px;font-weight:bold;color:#0b3c7a;}")
                .append(".box{background:#eaf2fc;border-radius:10px;padding:12px;}")
                .append("</style></head><body>");
        html.append("<h2>Review your booking</h2>")
                .append("<div class='muted'>Check every detail before proceeding to payment.</div>");
        html.append("<div class='box' style='margin-top:12px'>")
                .append("<b>").append(escape(flight.getOriginCity())).append(" \u2192 ")
                .append(escape(flight.getDestinationCity())).append("</b><br>")
                .append(escape(flight.getAirline())).append(" \u00B7 ")
                .append(escape(flight.getFlightNumber())).append(" \u00B7 ")
                .append(Formats.dateWithDay(flight.getDepartureTime())).append(" \u00B7 ")
                .append(Formats.time(flight.getDepartureTime())).append(" - ")
                .append(Formats.time(flight.getArrivalTime()))
                .append(flight.arrivesNextDay() ? " (+1 day)" : "")
                .append("<br><span class='muted'>").append(passengerCount)
                .append(" passenger").append(passengerCount == 1 ? "" : "s")
                .append(" \u00B7 ").append(escape(flight.getRouteCodes())).append("</span></div>");

        html.append("<h3>Passengers & seats</h3><table>")
                .append("<tr class='muted'><td>Name</td><td>Age</td><td>Seat</td><td>Cabin</td>")
                .append("<td class='right'>Fare</td></tr>");
        for (Passenger passenger : draft.getPassengers()) {
            html.append("<tr><td><b>").append(escape(passenger.getFullName())).append("</b><br>")
                    .append("<span class='muted'>").append(escape(passenger.getEmail())).append("</span></td>")
                    .append("<td>").append(passenger.getAge()).append("</td>")
                    .append("<td>").append(escape(passenger.getSeatNumber() == null
                            ? "-" : passenger.getSeatNumber())).append("</td>")
                    .append("<td>").append(passenger.getSeatClass() == null ? "-"
                            : escape(passenger.getSeatClass().getLabel())).append("</td>")
                    .append("<td class='right'>").append(Formats.money(passenger.getTicketPrice()))
                    .append("</td></tr>");
        }
        html.append("</table>");

        html.append("<h3>Additional services</h3>");
        if (draft.getSelectedAddOns().isEmpty()) {
            html.append("<div class='muted'>No optional services selected.</div>");
        } else {
            html.append("<table>");
            for (AddOn addOn : draft.getSelectedAddOns()) {
                html.append("<tr><td>").append(escape(addOn.getName())).append(" <span class='muted'>x")
                        .append(draft.quantityFor(addOn)).append("</span></td>")
                        .append("<td class='right'>")
                        .append(Formats.money(addOn.getPrice()
                                .multiply(java.math.BigDecimal.valueOf(draft.quantityFor(addOn)))))
                        .append("</td></tr>");
            }
            html.append("</table>");
        }

        html.append("<h3>Fare breakdown</h3><table>");
        html.append(reviewRow("Base fare", Formats.money(draft.getBaseFare())));
        html.append(reviewRow("Taxes, fees &amp; surcharges", Formats.money(draft.getTaxes())));
        html.append(reviewRow("Additional services", Formats.money(draft.getAddOnTotal())));
        html.append("<tr><td><b>Total payable</b></td><td class='right total'>")
                .append(Formats.money(draft.getTotalAmount())).append("</td></tr></table>");
        html.append("<div class='muted' style='margin-top:10px'>Contact: ")
                .append(escape(draft.getContactEmail())).append(" \u00B7 ")
                .append(escape(draft.getContactPhone())).append("</div>");
        html.append("</body></html>");
        return html.toString();
    }

    private String reviewRow(String label, String value) {
        return "<tr><td class='muted'>" + label + "</td><td class='right'>"
                + value + "</td></tr>";
    }

    // Step 5: payment -----------------------------------------------------------

    private JPanel buildPaymentStep() {
        JPanel panel = new JPanel(new BorderLayout(16, 0));
        panel.setOpaque(false);
        panel.setBorder(new EmptyBorder(6, 6, 12, 6));

        RoundedPanel card = new RoundedPanel(new BorderLayout(), Color.WHITE, 16, true);
        card.setBorder(new EmptyBorder(18, 22, 18, 22));
        card.setPreferredSize(new Dimension(430, 0));

        JPanel heading = new JPanel();
        heading.setOpaque(false);
        heading.setLayout(new BoxLayout(heading, BoxLayout.Y_AXIS));
        JLabel title = Ui.subheading("Secure simulated checkout");
        JLabel hint = Ui.small("Choose a payment method. No real money is charged.");
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        heading.add(title);
        heading.add(Box.createRigidArea(new Dimension(0, 3)));
        heading.add(hint);
        heading.add(Box.createRigidArea(new Dimension(0, 14)));
        card.add(heading, BorderLayout.NORTH);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

        methodCombo.setPreferredSize(new Dimension(300, 40));
        methodCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        methodCombo.setFont(Theme.regular(13f));
        body.add(Ui.labeled("Payment method", methodCombo));
        body.add(Box.createRigidArea(new Dimension(0, 12)));

        cardNumber.setText("4111 1111 1111 1111");
        cardHolder.setText(user.getFullName());
        expiry.setText("12/30");
        cvv.setText("123");
        bankCombo.addItem("HDFC Bank");
        bankCombo.addItem("ICICI Bank");
        bankCombo.addItem("State Bank of India");
        bankCombo.addItem("Axis Bank");
        bankCombo.addItem("Kotak Mahindra Bank");
        netBankingUser.setText("demo_user");
        upiField.setText("demo@upi");

        paymentFields.setOpaque(false);
        paymentFields.add(buildCardFields(), "CARD");
        paymentFields.add(buildNetBankingFields(), "BANK");
        paymentFields.add(buildUpiFields(), "UPI");
        body.add(paymentFields);
        body.add(Box.createRigidArea(new Dimension(0, 12)));

        RoundedPanel note = new RoundedPanel(new BorderLayout(), Theme.SOFT_BLUE, 10, false);
        note.setBorder(new EmptyBorder(10, 12, 10, 12));
        note.setMaximumSize(new Dimension(Integer.MAX_VALUE, 66));
        JLabel noteText = Ui.small("<html>Demo: success card <b>4111 1111 1111 1111</b>. "
                + "To simulate a decline use a card ending <b>0002</b>, UPI <b>fail@upi</b> "
                + "or net-banking user <b>failuser</b>.</html>");
        note.add(noteText, BorderLayout.CENTER);
        body.add(note);
        card.add(body, BorderLayout.CENTER);

        panel.add(card, BorderLayout.WEST);

        RoundedPanel summary = new RoundedPanel(new BorderLayout(), Color.WHITE, 16, true);
        summary.setBorder(new EmptyBorder(18, 22, 18, 22));
        JPanel summaryText = new JPanel();
        summaryText.setOpaque(false);
        summaryText.setLayout(new BoxLayout(summaryText, BoxLayout.Y_AXIS));
        JLabel payTitle = Ui.subheading("Amount payable");
        JLabel route = Ui.label(flight.getRouteCodes(), Theme.regular(12), Theme.MUTED);
        payTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        route.setAlignmentX(Component.LEFT_ALIGNMENT);
        summaryText.add(payTitle);
        summaryText.add(Box.createRigidArea(new Dimension(0, 4)));
        summaryText.add(route);
        summaryText.add(Box.createRigidArea(new Dimension(0, 12)));
        payAmountLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        summaryText.add(payAmountLabel);
        summaryText.add(Box.createRigidArea(new Dimension(0, 6)));
        summaryText.add(Ui.small("Includes taxes, airport fees and selected extras."));
        summaryText.add(Box.createRigidArea(new Dimension(0, 18)));
        summaryText.add(summaryRow("Passengers", String.valueOf(passengerCount), false));
        summaryText.add(summaryRow("Seats", escape(draft.getSelectedSeatList().stream()
                .map(Seat::getSeatNumber).sorted().collect(Collectors.joining(", "))), false));
        summaryText.add(Box.createRigidArea(new Dimension(0, 16)));
        summaryText.add(divider());
        summaryText.add(Box.createRigidArea(new Dimension(0, 14)));
        payButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        payButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
        payButton.setPreferredSize(new Dimension(320, 46));
        payButton.addActionListener(e -> startPayment());
        summaryText.add(payButton);
        summaryText.add(Box.createRigidArea(new Dimension(0, 8)));
        JLabel security = Ui.small("\uD83D\uDD12  Payment is simulated for this academic project.");
        security.setAlignmentX(Component.LEFT_ALIGNMENT);
        summaryText.add(security);
        summary.add(summaryText, BorderLayout.NORTH);
        panel.add(summary, BorderLayout.CENTER);

        methodCombo.addActionListener(e -> updatePaymentFields());
        updatePaymentFields();
        return panel;
    }

    private JPanel buildCardFields() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1;

        cardNumber.setPreferredSize(new Dimension(300, 40));
        cardHolder.setPreferredSize(new Dimension(300, 40));
        expiry.setPreferredSize(new Dimension(140, 40));
        cvv.setPreferredSize(new Dimension(120, 40));

        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;
        panel.add(Ui.labeled("Card number", cardNumber), gbc);
        gbc.gridy = 1;
        panel.add(Ui.labeled("Name on card", cardHolder), gbc);
        gbc.gridy = 2;
        gbc.gridwidth = 1;
        panel.add(Ui.labeled("Expiry", expiry), gbc);
        gbc.gridx = 1;
        panel.add(Ui.labeled("CVV", cvv), gbc);
        return panel;
    }

    private JPanel buildNetBankingFields() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        bankCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        netBankingUser.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        panel.add(Ui.labeled("Bank", bankCombo));
        panel.add(Box.createRigidArea(new Dimension(0, 8)));
        panel.add(Ui.labeled("Net banking user ID", netBankingUser));
        return panel;
    }

    private JPanel buildUpiFields() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        upiField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        panel.add(Ui.labeled("UPI ID", upiField));
        panel.add(Box.createRigidArea(new Dimension(0, 8)));
        panel.add(Ui.small("Example: yourname@upi or name@okhdfcbank"));
        return panel;
    }

    private void updatePaymentFields() {
        PaymentMethod method = (PaymentMethod) methodCombo.getSelectedItem();
        if (method == null) {
            return;
        }
        paymentFieldsLayout.show(paymentFields, method.isCard() ? "CARD"
                : method == PaymentMethod.NET_BANKING ? "BANK" : "UPI");
    }

    private PaymentRequest buildPaymentRequest() {
        PaymentMethod method = (PaymentMethod) methodCombo.getSelectedItem();
        if (method == null) {
            throw new ValidationException("Select a payment method.");
        }
        return switch (method) {
            case CREDIT_CARD, DEBIT_CARD -> {
                String digits = Validators.cardNumber(cardNumber.getText());
                Validators.cardHolder(cardHolder.getText());
                Validators.expiry(expiry.getText());
                Validators.cvv(cvv.getText());
                yield PaymentRequest.card(method, digits, cardHolder.getText().trim(),
                        expiry.getText().trim(), cvv.getText().trim());
            }
            case NET_BANKING -> {
                String bank = Validators.requireText((String) bankCombo.getSelectedItem(), "Bank");
                Validators.netBankingUser(netBankingUser.getText());
                yield PaymentRequest.netBanking(bank, netBankingUser.getText().trim());
            }
            case UPI -> PaymentRequest.upi(Validators.upiId(upiField.getText()));
        };
    }

    private void startPayment() {
        final PaymentRequest request;
        try {
            request = buildPaymentRequest();
        } catch (ValidationException e) {
            Ui.showError(errorLabel, e.getMessage());
            return;
        }
        Ui.clearError(errorLabel);
        payButton.setEnabled(false);
        payButton.setText("Processing payment...");
        setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.WAIT_CURSOR));

        new SwingWorker<PaymentResult, Void>() {
            @Override
            protected PaymentResult doInBackground() throws Exception {
                Booking booking = pendingBooking;
                if (booking == null) {
                    booking = controller.createPendingBooking(user, draft);
                    pendingBooking = booking;
                    backButton.setEnabled(false);
                }
                Thread.sleep(650);
                return controller.pay(booking.getId(), request);
            }

            @Override
            protected void done() {
                setCursor(java.awt.Cursor.getDefaultCursor());
                try {
                    PaymentResult result = get();
                    if (result.success()) {
                        completed = true;
                        pendingBooking = result.booking();
                        showConfirmation(result.booking());
                    } else {
                        Ui.showError(errorLabel, result.message());
                        payButton.setEnabled(true);
                        payButton.setText("Retry payment");
                    }
                } catch (Exception e) {
                    Throwable cause = e.getCause() == null ? e : e.getCause();
                    String message = cause.getMessage() == null
                            ? "The payment could not be completed." : cause.getMessage();
                    Ui.showError(errorLabel, message);
                    payButton.setEnabled(true);
                    payButton.setText(pendingBooking == null ? "Pay securely" : "Retry payment");
                }
            }
        }.execute();
    }

    // ------------------------------------------------------------------ footer

    private JPanel buildFooter() {
        footer.setOpaque(false);
        footer.setBorder(new EmptyBorder(4, 30, 18, 30));

        errorLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        footer.add(errorLabel, BorderLayout.CENTER);

        JPanel actions = new JPanel();
        actions.setOpaque(false);
        actions.setLayout(new BoxLayout(actions, BoxLayout.X_AXIS));
        backButton.addActionListener(e -> goBack());
        nextButton.addActionListener(e -> goNext());
        actions.add(backButton);
        actions.add(Box.createRigidArea(new Dimension(8, 0)));
        actions.add(nextButton);
        footer.add(actions, BorderLayout.EAST);
        return footer;
    }

    private void showStep(int index) {
        this.step = index;
        stepIndicator.setCurrentStep(index);
        stepLayout.show(stepPanel, "step" + index);

        if (index == 1) {
            refreshSeatMap();
        } else if (index == 2) {
            updateExtrasSummary();
        } else if (index == 3) {
            rebuildReview();
        } else if (index == 4) {
            payAmountLabel.setText(Formats.money(draft.getTotalAmount()));
        }

        backButton.setVisible(index > 0);
        backButton.setEnabled(pendingBooking == null);
        nextButton.setVisible(index < 4);
        nextButton.setText(index == 3 ? "Proceed to payment" : "Continue");
        Ui.clearError(errorLabel);
        stepPanel.revalidate();
        stepPanel.repaint();
    }

    private void goNext() {
        if (step == 0) {
            if (validatePassengers()) {
                showStep(1);
            }
        } else if (step == 1) {
            if (draft.getSelectedSeatList().size() != passengerCount) {
                Ui.showError(errorLabel, "Select exactly " + passengerCount + " seat"
                        + (passengerCount == 1 ? "" : "s") + " to continue.");
                return;
            }
            draft.assignSeatsToPassengers();
            showStep(2);
        } else if (step == 2) {
            showStep(3);
        } else if (step == 3) {
            showStep(4);
        }
    }

    private void goBack() {
        if (pendingBooking != null) {
            Ui.showInfo(this, "Payment has been initiated for this booking. "
                    + "Please complete or close the payment window.");
            return;
        }
        if (step > 0) {
            showStep(step - 1);
        }
    }

    private boolean validatePassengers() {
        Ui.clearError(errorLabel);
        try {
            for (PassengerForm form : forms) {
                form.applyTo(draft.getPassengers().get(forms.indexOf(form)));
            }
            String email = Validators.email(contactEmailField.getText());
            String phone = Validators.phone(contactPhoneField.getText());
            draft.setContactEmail(email);
            draft.setContactPhone(phone);
            contactEmailField.setText(email);
            contactPhoneField.setText(phone);
            return true;
        } catch (ValidationException e) {
            Ui.showError(errorLabel, e.getMessage());
            return false;
        }
    }

    // ------------------------------------------------------------------ confirmation

    private void showConfirmation(Booking booking) {
        JPanel done = buildConfirmation(booking);
        stepPanel.add(done, "done");
        stepLayout.show(stepPanel, "done");
        stepIndicator.setCurrentStep(STEP_NAMES.length);
        footer.setVisible(false);
        stepPanel.revalidate();
        stepPanel.repaint();
    }

    private JPanel buildConfirmation(Booking booking) {
        JPanel outer = new JPanel(new BorderLayout());
        outer.setOpaque(false);
        outer.setBorder(new EmptyBorder(6, 6, 12, 6));

        RoundedPanel card = new RoundedPanel(new BorderLayout(), Color.WHITE, 20, true);
        card.setBorder(new EmptyBorder(26, 34, 26, 34));

        JPanel content = new JPanel();
        content.setOpaque(false);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBorder(new EmptyBorder(4, 0, 4, 0));

        SuccessIcon icon = new SuccessIcon();
        icon.setAlignmentX(Component.CENTER_ALIGNMENT);
        content.add(icon);
        content.add(Box.createRigidArea(new Dimension(0, 8)));

        JLabel title = Ui.label("Booking confirmed!", Theme.bold(25), Theme.TEXT);
        title.setAlignmentX(Component.CENTER_ALIGNMENT);
        content.add(title);
        content.add(Box.createRigidArea(new Dimension(0, 6)));
        JLabel subtitle = Ui.label("Your e-ticket is ready. A confirmation has been written to the outbox.",
                Theme.regular(12.5f), Theme.MUTED);
        subtitle.setAlignmentX(Component.CENTER_ALIGNMENT);
        content.add(subtitle);
        content.add(Box.createRigidArea(new Dimension(0, 18)));

        RoundedPanel pnrCard = new RoundedPanel(new BorderLayout(), Theme.SOFT_BLUE, 14, false);
        pnrCard.setBorder(new EmptyBorder(14, 20, 14, 20));
        pnrCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 100));
        JPanel pnrBox = new JPanel();
        pnrBox.setOpaque(false);
        pnrBox.setLayout(new BoxLayout(pnrBox, BoxLayout.Y_AXIS));
        JLabel caption = Ui.label("BOOKING REFERENCE / PNR", Theme.bold(9.5f), Theme.MUTED);
        JLabel pnr = Ui.label(booking.getPnr(), Theme.bold(30), Theme.PRIMARY);
        JLabel route = Ui.label(booking.getRoute() + "  \u00B7  " + booking.getFlightNumber()
                + "  \u00B7  " + Formats.dateWithDay(booking.getDepartureTime()),
                Theme.regular(12), Theme.MUTED);
        caption.setAlignmentX(Component.CENTER_ALIGNMENT);
        pnr.setAlignmentX(Component.CENTER_ALIGNMENT);
        route.setAlignmentX(Component.CENTER_ALIGNMENT);
        pnrBox.add(caption);
        pnrBox.add(Box.createRigidArea(new Dimension(0, 3)));
        pnrBox.add(pnr);
        pnrBox.add(Box.createRigidArea(new Dimension(0, 3)));
        pnrBox.add(route);
        pnrCard.add(pnrBox, BorderLayout.CENTER);
        content.add(pnrCard);
        content.add(Box.createRigidArea(new Dimension(0, 16)));

        JPanel facts = new JPanel(new FlowLayout(FlowLayout.CENTER, 26, 4));
        facts.setOpaque(false);
        facts.add(fact("Passengers", String.valueOf(booking.getPassengerCount())));
        facts.add(fact("Seats", booking.getSeatNumbers()));
        facts.add(fact("Amount paid", Formats.money(booking.getTotalAmount())));
        content.add(facts);
        content.add(Box.createRigidArea(new Dimension(0, 18)));

        Path ticketPath = null;
        try {
            ticketPath = controller.generateTicket(booking);
        } catch (AppException e) {
            System.err.println("Could not generate the ticket PDF: " + e.getMessage());
        }
        try {
            controller.sendConfirmation(booking);
        } catch (AppException e) {
            System.err.println("Could not write the confirmation notification: " + e.getMessage());
        }
        if (ticketPath != null) {
            JLabel saved = Ui.small("E-ticket saved to " + ticketPath.toAbsolutePath());
            saved.setAlignmentX(Component.CENTER_ALIGNMENT);
            content.add(saved);
            content.add(Box.createRigidArea(new Dimension(0, 14)));
        }

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        actions.setOpaque(false);
        Path finalTicketPath = ticketPath;
        JButton open = Ui.secondaryButton("Open e-ticket");
        open.setEnabled(ticketPath != null);
        open.addActionListener(e -> Ui.openPath(this, finalTicketPath));
        JButton view = Ui.secondaryButton("My bookings");
        view.addActionListener(e -> {
            notifyCompletion();
            dispose();
        });
        JButton done = Ui.primaryButton("Done");
        done.addActionListener(e -> {
            notifyCompletion();
            dispose();
        });
        actions.add(open);
        actions.add(view);
        actions.add(done);
        content.add(actions);
        card.add(content, BorderLayout.CENTER);

        outer.add(card, BorderLayout.CENTER);
        return outer;
    }

    private JPanel fact(String label, String value) {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        JLabel caption = Ui.label(label.toUpperCase(Locale.ROOT), Theme.bold(9f), Theme.SUBTLE);
        JLabel text = Ui.label(value, Theme.bold(13), Theme.TEXT);
        caption.setAlignmentX(Component.CENTER_ALIGNMENT);
        text.setAlignmentX(Component.CENTER_ALIGNMENT);
        panel.add(caption);
        panel.add(Box.createRigidArea(new Dimension(0, 3)));
        panel.add(text);
        return panel;
    }

    // ------------------------------------------------------------------ helpers

    private JPanel summaryRow(String label, String value, boolean total) {
        JPanel row = new JPanel(new BorderLayout());
        row.setOpaque(false);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, total ? 32 : 26));
        JLabel left = Ui.label(label, total ? Theme.bold(13) : Theme.regular(12),
                total ? Theme.TEXT : Theme.MUTED);
        JLabel right = Ui.label(value, total ? Theme.bold(16) : Theme.regular(12),
                total ? Theme.PRIMARY : Theme.TEXT);
        row.add(left, BorderLayout.WEST);
        row.add(right, BorderLayout.EAST);
        return row;
    }

    private JPanel divider() {
        JPanel line = new JPanel();
        line.setBackground(new Color(0xE2E8F0));
        line.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        line.setPreferredSize(new Dimension(0, 1));
        return line;
    }

    private String escape(String value) {
        if (value == null) return "-";
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    // ------------------------------------------------------------------ close

    private void handleClose() {
        if (completed) {
            notifyCompletion();
            dispose();
            return;
        }
        if (pendingBooking != null) {
            boolean release = Ui.confirm(this, "Payment not completed",
                    "Your seats are being held for " + com.aeroreserve.config.AppConfig.pendingHoldMinutes()
                            + " minutes. Release them now and exit?");
            if (!release) {
                return;
            }
            try {
                controller.cancel(pendingBooking.getId(), user, "Payment abandoned", false);
            } catch (RuntimeException ignored) {
                // The hold will expire automatically.
            }
        }
        dispose();
    }

    private void notifyCompletion() {
        if (!completionNotified && onComplete != null) {
            completionNotified = true;
            SwingUtilities.invokeLater(onComplete);
        }
    }
}
