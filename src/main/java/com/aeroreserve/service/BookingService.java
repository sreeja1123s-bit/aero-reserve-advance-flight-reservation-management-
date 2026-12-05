package com.aeroreserve.service;

import com.aeroreserve.config.AppConfig;
import com.aeroreserve.config.Database;
import com.aeroreserve.dao.AddOnDAO;
import com.aeroreserve.dao.BookingDAO;
import com.aeroreserve.dao.CancellationDAO;
import com.aeroreserve.dao.FlightDAO;
import com.aeroreserve.dao.SeatDAO;
import com.aeroreserve.model.AddOn;
import com.aeroreserve.model.Booking;
import com.aeroreserve.model.BookingAddOn;
import com.aeroreserve.model.BookingDraft;
import com.aeroreserve.model.BookingStatus;
import com.aeroreserve.model.Cancellation;
import com.aeroreserve.model.CancellationStatus;
import com.aeroreserve.model.Flight;
import com.aeroreserve.model.FlightStatus;
import com.aeroreserve.model.Passenger;
import com.aeroreserve.model.RefundQuote;
import com.aeroreserve.model.Seat;
import com.aeroreserve.model.User;
import com.aeroreserve.utils.AppException;
import com.aeroreserve.utils.Formats;
import com.aeroreserve.utils.ValidationException;
import com.aeroreserve.utils.Validators;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Booking lifecycle: create a pending reservation (holding seats), confirm after payment,
 * cancel with refund rules, and expire abandoned holds.
 *
 * <p>Seat claims and inventory updates occur in a single database transaction. A conditional
 * {@code UPDATE ... WHERE is_available = 1} guarantees the same seat cannot be sold twice even if
 * two users confirm simultaneously.</p>
 */
public class BookingService {

    private final BookingDAO bookingDAO;
    private final FlightDAO flightDAO;
    private final SeatDAO seatDAO;
    private final AddOnDAO addOnDAO;
    private final CancellationDAO cancellationDAO;

    public BookingService(BookingDAO bookingDAO, FlightDAO flightDAO, SeatDAO seatDAO,
                          AddOnDAO addOnDAO, CancellationDAO cancellationDAO) {
        this.bookingDAO = bookingDAO;
        this.flightDAO = flightDAO;
        this.seatDAO = seatDAO;
        this.addOnDAO = addOnDAO;
        this.cancellationDAO = cancellationDAO;
    }

    /**
     * Validates the draft, recalculates all prices from the database, claims seats and creates a
     * PENDING_PAYMENT booking. The PNR is assigned only after successful payment.
     */
    public Booking createPendingBooking(User user, BookingDraft draft) {
        if (user == null) {
            throw new ValidationException("Please sign in before booking.");
        }
        if (draft == null || draft.getFlight() == null) {
            throw new ValidationException("Select a flight before continuing.");
        }
        Flight flight = flightDAO.findById(draft.getFlight().getId())
                .orElseThrow(() -> new ValidationException("The selected flight no longer exists."));
        if (flight.getStatus() != FlightStatus.SCHEDULED) {
            throw new ValidationException("This flight is not open for booking.");
        }
        if (flight.getDepartureTime() == null || !flight.getDepartureTime().isAfter(LocalDateTime.now())) {
            throw new ValidationException("This flight has already departed.");
        }

        int passengerCount = Validators.passengers(draft.getPassengerCount());
        if (draft.getPassengers().size() != passengerCount) {
            throw new ValidationException("Passenger details are incomplete.");
        }

        List<Seat> selectedSeats = draft.getSelectedSeatList();
        Validators.seatCount(selectedSeats.size(), passengerCount);
        Set<Long> seatIds = new HashSet<>();
        List<Seat> canonicalSeats = new ArrayList<>();
        for (Seat selected : selectedSeats) {
            if (!seatIds.add(selected.getId())) {
                throw new ValidationException("The same seat was selected more than once.");
            }
            Seat seat = seatDAO.findById(selected.getId())
                    .orElseThrow(() -> new ValidationException("A selected seat no longer exists."));
            if (seat.getFlightId() != flight.getId()) {
                throw new ValidationException("A selected seat belongs to a different flight.");
            }
            if (!seat.isAvailable()) {
                throw new ValidationException("Seat " + seat.getSeatNumber()
                        + " was just taken. Please choose another seat.");
            }
            canonicalSeats.add(seat);
        }
        if (flight.getAvailableSeats() < passengerCount) {
            throw new ValidationException("Only " + flight.getAvailableSeats()
                    + " seats remain on this flight.");
        }

        List<BookingAddOn> bookingAddOns = new ArrayList<>();
        for (AddOn selected : draft.getSelectedAddOns()) {
            AddOn addOn = addOnDAO.findById(selected.getId())
                    .orElseThrow(() -> new ValidationException("A selected add-on is unavailable."));
            if (!addOn.isActive()) {
                throw new ValidationException(addOn.getName() + " is no longer available.");
            }
            int quantity = addOn.quantityFor(passengerCount);
            bookingAddOns.add(new BookingAddOn(addOn.getId(), addOn.getName(),
                    quantity, addOn.getPrice()));
        }

        List<Passenger> passengers = draft.getPassengers();
        for (int i = 0; i < passengers.size(); i++) {
            Passenger passenger = passengers.get(i);
            passenger.setFullName(Validators.personName(passenger.getFullName(),
                    "Passenger " + (i + 1) + " name"));
            passenger.setAge(Validators.age(passenger.getAge()));
            passenger.setEmail(Validators.email(passenger.getEmail()));
            passenger.setPhone(Validators.phone(passenger.getPhone()));
            passenger.setPassportNumber(Validators.optionalText(passenger.getPassportNumber(),
                    "Passport / ID number", 24));
            passenger.setGender(passenger.getGender() == null
                    ? com.aeroreserve.model.Gender.OTHER : passenger.getGender());

            Seat seat = canonicalSeats.get(i);
            passenger.setSeatId(seat.getId());
            passenger.setSeatNumber(seat.getSeatNumber());
            passenger.setSeatClass(seat.getSeatClass());
            passenger.setTicketPrice(seat.getPrice());
        }

        BigDecimal baseFare = canonicalSeats.stream().map(Seat::getPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        BigDecimal taxes = baseFare.multiply(BigDecimal.valueOf(AppConfig.taxRate()))
                .add(AppConfig.airportFee().multiply(BigDecimal.valueOf(passengerCount)))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal addOnTotal = bookingAddOns.stream().map(BookingAddOn::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = baseFare.add(taxes).add(addOnTotal).setScale(2, RoundingMode.HALF_UP);

        String contactEmail = Validators.email(
                draft.getContactEmail() == null || draft.getContactEmail().isBlank()
                        ? passengers.get(0).getEmail() : draft.getContactEmail());
        String contactPhone = Validators.phone(
                draft.getContactPhone() == null || draft.getContactPhone().isBlank()
                        ? passengers.get(0).getPhone() : draft.getContactPhone());

        Booking booking = new Booking();
        booking.setUserId(user.getId());
        booking.setFlightId(flight.getId());
        booking.setStatus(BookingStatus.PENDING_PAYMENT);
        booking.setBaseFare(baseFare);
        booking.setTaxes(taxes);
        booking.setAddOnTotal(addOnTotal);
        booking.setTotalAmount(total);
        booking.setPassengerCount(passengerCount);
        booking.setContactEmail(contactEmail);
        booking.setContactPhone(contactPhone);
        booking.setFlight(flight);

        long bookingId = Database.inTransaction(connection -> {
            for (Seat seat : canonicalSeats) {
                if (!seatDAO.occupy(connection, seat.getId(), flight.getId())) {
                    throw new ValidationException("Seat " + seat.getSeatNumber()
                            + " was just taken. Please choose another seat.");
                }
            }
            if (!flightDAO.decrementSeats(connection, flight.getId(), passengerCount)) {
                throw new ValidationException("The flight sold out while you were booking. Please search again.");
            }
            return bookingDAO.insert(connection, booking, passengers, bookingAddOns);
        });

        return bookingDAO.findById(bookingId)
                .orElseThrow(() -> new AppException("Booking was created but could not be reloaded."));
    }

    public Booking getBooking(long bookingId) {
        return bookingDAO.findById(bookingId)
                .orElseThrow(() -> new ValidationException("Booking not found."));
    }

    public Booking getBookingForUser(long bookingId, User user, boolean admin) {
        Booking booking = getBooking(bookingId);
        if (!admin && booking.getUserId() != user.getId()) {
            throw new ValidationException("Booking not found.");
        }
        return booking;
    }

    public Booking findByPnr(String pnr, User user, boolean admin) {
        if (pnr == null || pnr.isBlank()) {
            throw new ValidationException("Enter a PNR to search.");
        }
        Booking booking = bookingDAO.findByPnr(pnr)
                .orElseThrow(() -> new ValidationException("No booking found for PNR " + pnr.toUpperCase() + "."));
        if (!admin && booking.getUserId() != user.getId()) {
            throw new ValidationException("No booking found for PNR " + pnr.toUpperCase() + ".");
        }
        return booking;
    }

    public List<Booking> getUserBookings(long userId) {
        return bookingDAO.findByUserId(userId);
    }

    public List<Booking> getAllBookings() {
        return bookingDAO.findAll();
    }

    public List<Booking> getRecentBookings(int limit) {
        return bookingDAO.findRecent(limit);
    }

    /**
     * Calculates the refund for a confirmed booking based on the time remaining before departure:
     * 90% (7+ days), 75% (2-7 days), 50% (2-48 hours). Cancellation closes two hours before departure.
     */
    public RefundQuote previewCancellation(Booking booking) {
        if (booking == null) {
            return new RefundQuote(false, BigDecimal.ZERO, BigDecimal.ZERO, 0,
                    "Booking not found.");
        }
        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            return new RefundQuote(false, BigDecimal.ZERO, BigDecimal.ZERO, 0,
                    "Only confirmed bookings can be refunded.");
        }
        LocalDateTime departure = booking.getDepartureTime();
        if (departure == null) {
            return new RefundQuote(false, BigDecimal.ZERO, BigDecimal.ZERO, 0,
                    "Flight information is unavailable.");
        }
        LocalDateTime now = LocalDateTime.now();
        if (!departure.isAfter(now.plusHours(2))) {
            return new RefundQuote(false, BigDecimal.ZERO, BigDecimal.ZERO, 0,
                    "Cancellation closes 2 hours before departure.");
        }
        long hours = Duration.between(now, departure).toHours();
        double rate = hours >= 168 ? 0.90 : hours >= 48 ? 0.75 : 0.50;
        BigDecimal refund = booking.getTotalAmount()
                .multiply(BigDecimal.valueOf(rate))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal fee = booking.getTotalAmount().subtract(refund).setScale(2, RoundingMode.HALF_UP);
        String message = "Refund of " + Formats.money(refund) + " ("
                + Math.round(rate * 100) + "%) will be processed to the original payment method. "
                + "Cancellation fee: " + Formats.money(fee) + ".";
        return new RefundQuote(true, refund, fee, rate, message);
    }

    /**
     * Cancels a pending or confirmed booking. Pending bookings release their seat hold without a
     * refund record; confirmed bookings receive a documented refund and cancellation audit row.
     */
    public Booking cancelBooking(long bookingId, User actor, String reason, boolean admin) {
        Booking booking = getBookingForUser(bookingId, actor, admin);
        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw new ValidationException("This booking is already cancelled.");
        }
        if (booking.getStatus() == BookingStatus.EXPIRED) {
            throw new ValidationException("This booking already expired.");
        }

        if (booking.isPending()) {
            Database.inTransaction(connection -> {
                if (!bookingDAO.updateStatus(connection, bookingId,
                        BookingStatus.PENDING_PAYMENT, BookingStatus.CANCELLED)) {
                    throw new ValidationException("This booking has already been processed.");
                }
                seatDAO.releaseByBooking(connection, bookingId, booking.getFlightId());
                return null;
            });
            return getBooking(bookingId);
        }

        RefundQuote quote = previewCancellation(booking);
        if (!quote.allowed()) {
            throw new ValidationException(quote.message());
        }

        LocalDateTime now = LocalDateTime.now();
        Cancellation cancellation = new Cancellation();
        cancellation.setBookingId(bookingId);
        cancellation.setStatus(CancellationStatus.PROCESSED);
        cancellation.setRefundAmount(quote.refundAmount());
        cancellation.setCancellationFee(quote.cancellationFee());
        cancellation.setReason(reason == null || reason.isBlank() ? "Cancelled by passenger" : reason.trim());
        cancellation.setRequestedAt(now);
        cancellation.setProcessedAt(now);

        Database.inTransaction(connection -> {
            if (!bookingDAO.updateStatus(connection, bookingId,
                    BookingStatus.CONFIRMED, BookingStatus.CANCELLED)) {
                throw new ValidationException("This booking has already been processed.");
            }
            seatDAO.releaseByBooking(connection, bookingId, booking.getFlightId());
            cancellationDAO.insert(connection, cancellation);
            return null;
        });
        return getBooking(bookingId);
    }

    /**
     * Expires abandoned PENDING_PAYMENT bookings older than the configured hold window and frees
     * their seats. Called at startup and periodically by the UI.
     */
    public int expirePendingBookings() {
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(AppConfig.pendingHoldMinutes());
        List<Booking> stale = bookingDAO.findPendingCreatedBefore(cutoff);
        int expired = 0;
        for (Booking booking : stale) {
            try {
                boolean changed = Database.inTransaction(connection -> {
                    boolean updated = bookingDAO.updateStatus(connection, booking.getId(),
                            BookingStatus.PENDING_PAYMENT, BookingStatus.EXPIRED);
                    if (updated) {
                        seatDAO.releaseByBooking(connection, booking.getId(), booking.getFlightId());
                    }
                    return updated;
                });
                if (changed) {
                    expired++;
                }
            } catch (RuntimeException e) {
                System.err.println("Could not expire booking " + booking.getId() + ": " + e.getMessage());
            }
        }
        return expired;
    }

    public void reconcileInventory() {
        seatDAO.reconcileInventory();
    }
}
