package com.aeroreserve.utils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Reusable input validation rules shared by services and the UI.
 *
 * <p>All methods throw {@link ValidationException} with a user-friendly message so screens can
 * display the first problem without duplicating validation logic.</p>
 */
public final class Validators {

    private static final Pattern EMAIL = Pattern.compile(
            "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE = Pattern.compile("^\\+?[0-9]{10,15}$");
    private static final Pattern UPI = Pattern.compile(
            "^[A-Za-z0-9._-]{2,}@[A-Za-z]{2,}$");
    private static final Pattern FLIGHT_NUMBER = Pattern.compile("^[A-Za-z0-9]{2,10}$");
    private static final Pattern AIRPORT_CODE = Pattern.compile("^[A-Za-z]{3}$");
    private static final Pattern NAME = Pattern.compile("^[\\p{L} .'-]{2,80}$");

    private Validators() {
    }

    public static String requireText(String value, String label) {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.isEmpty()) {
            throw new ValidationException(label + " is required.");
        }
        return trimmed;
    }

    public static String optionalText(String value, String label, int maxLength) {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.length() > maxLength) {
            throw new ValidationException(label + " must be at most " + maxLength + " characters.");
        }
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static String personName(String value, String label) {
        String name = requireText(value, label);
        if (!NAME.matcher(name).matches()) {
            throw new ValidationException(label + " may only contain letters, spaces, apostrophes and hyphens.");
        }
        return name;
    }

    public static String email(String value) {
        String email = requireText(value, "Email").toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(email).matches()) {
            throw new ValidationException("Enter a valid email address, for example name@example.com.");
        }
        return email;
    }

    public static String phone(String value) {
        String phone = requireText(value, "Phone number").replaceAll("[\\s()-]", "");
        if (!PHONE.matcher(phone).matches()) {
            throw new ValidationException("Enter a valid phone number with 10 to 15 digits.");
        }
        return phone;
    }

    /**
     * Enforces at least eight characters with upper-case, lower-case, digit and special character.
     */
    public static void password(char[] password) {
        if (password == null || password.length < 8) {
            throw new ValidationException("Password must be at least 8 characters long.");
        }
        boolean upper = false;
        boolean lower = false;
        boolean digit = false;
        boolean special = false;
        for (char c : password) {
            if (Character.isUpperCase(c)) upper = true;
            else if (Character.isLowerCase(c)) lower = true;
            else if (Character.isDigit(c)) digit = true;
            else special = true;
        }
        if (!(upper && lower && digit && special)) {
            throw new ValidationException(
                    "Password must include an upper-case letter, a lower-case letter, a digit and a special character.");
        }
    }

    public static void confirmPassword(char[] password, char[] confirmation) {
        if (password == null || confirmation == null
                || !java.util.Arrays.equals(password, confirmation)) {
            throw new ValidationException("Passwords do not match.");
        }
    }

    public static int age(Integer age) {
        if (age == null || age < 1 || age > 120) {
            throw new ValidationException("Age must be between 1 and 120.");
        }
        return age;
    }

    public static String flightNumber(String value) {
        String number = requireText(value, "Flight number").toUpperCase(Locale.ROOT);
        if (!FLIGHT_NUMBER.matcher(number).matches()) {
            throw new ValidationException("Flight number must be 2-10 letters or digits (e.g. AR101).");
        }
        return number;
    }

    public static String airportCode(String value) {
        String code = requireText(value, "Airport code").toUpperCase(Locale.ROOT);
        if (!AIRPORT_CODE.matcher(code).matches()) {
            throw new ValidationException("Airport code must contain exactly three letters (e.g. DEL).");
        }
        return code;
    }

    public static BigDecimal positiveMoney(String value, String label) {
        try {
            BigDecimal amount = new BigDecimal(requireText(value, label));
            if (amount.signum() <= 0) {
                throw new ValidationException(label + " must be greater than zero.");
            }
            return amount.setScale(2, java.math.RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            throw new ValidationException("Enter a valid amount for " + label + ".");
        }
    }

    public static int positiveInt(String value, String label, int min, int max) {
        try {
            int number = Integer.parseInt(requireText(value, label));
            if (number < min || number > max) {
                throw new ValidationException(label + " must be between " + min + " and " + max + ".");
            }
            return number;
        } catch (NumberFormatException e) {
            throw new ValidationException("Enter a valid number for " + label + ".");
        }
    }

    public static String cardNumber(String value) {
        String digits = requireText(value, "Card number").replaceAll("\\s+", "");
        if (!digits.matches("\\d{15,19}")) {
            throw new ValidationException("Card number must contain 15 to 19 digits.");
        }
        if (!luhnValid(digits)) {
            throw new ValidationException("Card number failed the checksum validation.");
        }
        return digits;
    }

    public static String cardHolder(String value) {
        return personName(value, "Card holder name");
    }

    public static YearMonth expiry(String value) {
        String expiry = requireText(value, "Expiry date").replace("/", "").replace("-", "");
        if (!expiry.matches("\\d{4}")) {
            throw new ValidationException("Expiry must use the MM/YY format.");
        }
        int month = Integer.parseInt(expiry.substring(0, 2));
        int year = 2000 + Integer.parseInt(expiry.substring(2, 4));
        if (month < 1 || month > 12) {
            throw new ValidationException("Expiry month must be between 01 and 12.");
        }
        YearMonth result = YearMonth.of(year, month);
        if (result.isBefore(YearMonth.now())) {
            throw new ValidationException("This card has expired.");
        }
        return result;
    }

    public static String cvv(String value) {
        String cvv = requireText(value, "CVV");
        if (!cvv.matches("\\d{3,4}")) {
            throw new ValidationException("CVV must be 3 or 4 digits.");
        }
        return cvv;
    }

    public static String netBankingUser(String value) {
        String user = requireText(value, "Net banking user ID");
        if (user.length() < 4) {
            throw new ValidationException("Net banking user ID must be at least 4 characters.");
        }
        return user;
    }

    public static String upiId(String value) {
        String upi = requireText(value, "UPI ID");
        if (!UPI.matcher(upi).matches()) {
            throw new ValidationException("Enter a valid UPI ID, for example name@upi.");
        }
        return upi;
    }

    public static void seatCount(int selectedSeats, int passengerCount) {
        if (selectedSeats != passengerCount) {
            throw new ValidationException("Select exactly " + passengerCount + " seat"
                    + (passengerCount == 1 ? "" : "s") + " for this booking.");
        }
    }

    public static LocalDate travelDate(LocalDate date) {
        if (date == null) {
            throw new ValidationException("Select a travel date.");
        }
        if (date.isBefore(LocalDate.now())) {
            throw new ValidationException("Travel date cannot be in the past.");
        }
        return date;
    }

    public static int passengers(int count) {
        if (count < 1 || count > com.aeroreserve.config.AppConfig.maxPassengersPerBooking()) {
            throw new ValidationException("Passengers must be between 1 and "
                    + com.aeroreserve.config.AppConfig.maxPassengersPerBooking() + ".");
        }
        return count;
    }

    public static boolean luhnValid(String digits) {
        int sum = 0;
        boolean doubleDigit = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int digit = digits.charAt(i) - '0';
            if (doubleDigit) {
                digit *= 2;
                if (digit > 9) {
                    digit -= 9;
                }
            }
            sum += digit;
            doubleDigit = !doubleDigit;
        }
        return sum % 10 == 0;
    }

    public static String cardBrand(String digits) {
        if (digits == null) return "Card";
        if (digits.startsWith("4")) return "Visa";
        if (digits.matches("^5[1-5].*") || digits.matches("^2[2-7].*")) return "Mastercard";
        if (digits.matches("^3[47].*")) return "American Express";
        if (digits.startsWith("6")) return "RuPay / Discover";
        return "Card";
    }

    public static String lastFour(String digits) {
        if (digits == null || digits.length() < 4) {
            return "****";
        }
        return digits.substring(digits.length() - 4);
    }

    public static String parseCardExpiry(YearMonth expiry) {
        return expiry.format(DateTimeFormatter.ofPattern("MM/yy"));
    }

    public static void notBlank(Object value, String message) {
        if (value == null) {
            throw new ValidationException(message);
        }
    }

    public static void dateTimeNotPast(LocalDateTime value, String message) {
        if (value == null || value.isBefore(LocalDateTime.now().minusMinutes(1))) {
            throw new ValidationException(message);
        }
    }

    public static boolean isEmail(String value) {
        return value != null && EMAIL.matcher(value.trim()).matches();
    }

    public static boolean isUpi(String value) {
        return value != null && UPI.matcher(value.trim()).matches();
    }

    public static LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new ValidationException("Enter a valid date.");
        }
    }
}
