import java.security.SecureRandom;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public class Reservation {
    // Restriction: exactly 5 digits followed by exactly 2 uppercase letters.
    private static final Pattern RESERVATION_NUMBER_PATTERN = Pattern.compile("^[0-9]{5}[A-Z]{2}$");
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Set<String> ISSUED_NUMBERS = new HashSet<>();

    private final String reservationNumber;            // the customer's own number
    private final Map<String, String> guestNumbers = new LinkedHashMap<>(); // guest name -> number
    private final Customer customer;
    private final Event event;
    private final GuestList guestList;
    private boolean confirmed;
    private AvailabilityChecker checker; // set once the reservation is confirmed

    // Attendance tracking
    private boolean customerPresent;
    private final Set<String> presentGuests = new HashSet<>();

    public Reservation(Customer customer, Event event, GuestList guestList) {
        if (customer == null) {
            throw new NullPointerException("Customer cannot be null.");
        }
        this.customer = customer;
        if (event == null) {
            throw new NullPointerException("Event cannot be null.");
        }
        this.event = event;
        if (guestList == null) {
            throw new NullPointerException("Guest list cannot be null.");
        }
        this.guestList = guestList;

        String number = generateReservationNumber();
        if (!isValidReservationNumber(number)) {
            throw new IllegalStateException("Reservation number could not be generated.");
        }
        this.reservationNumber = number;
    }

    // Generates a unique number in the format 12345AB.
    public String generateReservationNumber() {
        synchronized (ISSUED_NUMBERS) {
            String number;
            do {
                int digits = RANDOM.nextInt(100_000);
                char firstLetter = (char) ('A' + RANDOM.nextInt(26));
                char secondLetter = (char) ('A' + RANDOM.nextInt(26));
                number = String.format("%05d%c%c", digits, firstLetter, secondLetter);
            } while (!ISSUED_NUMBERS.add(number));
            return number;
        }
    }

    // Marks a number from saved data as used, so it is never generated again.
    public static void registerIssuedNumber(String number) {
        if (isValidReservationNumber(number)) {
            synchronized (ISSUED_NUMBERS) {
                ISSUED_NUMBERS.add(number);
            }
        }
    }

    // Restriction check: exactly 5 digits followed by exactly 2 uppercase letters.
    public static boolean isValidReservationNumber(String number) {
        return number != null && RESERVATION_NUMBER_PATTERN.matcher(number).matches();
    }

    private boolean isCustomerNumber(String presentedNumber) {
        return isValidReservationNumber(presentedNumber) && reservationNumber.equals(presentedNumber);
    }

    // True for this reservation's own number or the number of any of its guests.
    public boolean verifyReservationNumber(String presentedNumber) {
        if (!isValidReservationNumber(presentedNumber)) {
            return false;
        }
        return reservationNumber.equals(presentedNumber) || guestNumbers.containsValue(presentedNumber);
    }

    // A guest must present the number that was given to that guest.
    public boolean verifyGuestNumber(String guestName, String presentedNumber) {
        if (guestName == null || !isValidReservationNumber(presentedNumber)) {
            return false;
        }
        for (Map.Entry<String, String> entry : guestNumbers.entrySet()) {
            if (entry.getKey().trim().equalsIgnoreCase(guestName.trim())
                    && entry.getValue().equals(presentedNumber)) {
                return true;
            }
        }
        return false;
    }

    // Each expected guest gets a different reservation number once the reservation is confirmed.
    public Map<String, String> getGuestReservationNumbers() {
        return Collections.unmodifiableMap(guestNumbers);
    }

    private void issueGuestNumbers() {
        guestNumbers.clear();
        for (Guest guest : guestList.getGuests()) {
            guestNumbers.put(guest.getName(), generateReservationNumber());
        }
    }

    // ---------- Attendance ----------

    public String checkInCustomer(String presentedNumber) {
        String problem = entryProblem(isCustomerNumber(presentedNumber));
        if (problem != null) {
            return problem;
        }
        if (customerPresent) {
            return "Customer has already entered. Entry was not duplicated.";
        }
        customerPresent = true;
        return "Customer checked in.";
    }

    public String checkInGuest(String guestName, String presentedNumber) {
        if (guestName == null || guestName.trim().isEmpty()) {
            throw new IllegalArgumentException("Guest name cannot be empty.");
        }
        String problem = entryProblem(verifyGuestNumber(guestName, presentedNumber));
        if (problem != null) {
            return problem;
        }
        String key = guestName.trim().toLowerCase();
        if (presentGuests.contains(key)) {
            return "Guest '" + guestName.trim() + "' has already entered. Entry was not duplicated.";
        }
        if (presentGuests.size() >= guestList.getGuestCount()) {
            return "Entry refused: all expected guests are already present.";
        }
        presentGuests.add(key);
        return "Guest '" + guestName.trim() + "' checked in.";
    }

    // Returns a refusal message, or null if entry may proceed.
    private String entryProblem(boolean numberValid) {
        if (!confirmed) {
            return "Entry refused: the reservation is not confirmed.";
        }
        if (!numberValid) {
            return "Entry refused: invalid reservation number.";
        }
        if (!checker.verifyEventInProgress(event.getDate(), event.getTime())) {
            return "Entry refused: " + checker.getEventVerificationMessage(event.getDate(), event.getTime());
        }
        return null;
    }

    public boolean isCustomerPresent() {
        return customerPresent;
    }

    public boolean isGuestPresent(String guestName) {
        return guestName != null && presentGuests.contains(guestName.trim().toLowerCase());
    }

    public int getPresentGuestCount() {
        return presentGuests.size();
    }

    // ---------- Existing members ----------

    public String getReservationNumber() {
        return reservationNumber;
    }

    public Customer getCustomer() {
        return customer;
    }

    public Event getEvent() {
        return event;
    }

    public boolean isConfirmed() {
        return confirmed;
    }

    public GuestList getGuestList() {
        return guestList;
    }

    public String getReservationDetails() {
        return reservationNumber + " | " + event.getEventType() + " | "
                + event.getDate() + " " + event.getTime() + " | "
                + guestList.getGuestCount() + " guests | "
                + presentGuests.size() + " present";
    }

    public boolean hasValidGuestList() {
        if (!guestList.validateGuestCount()) {
            return false;
        }
        int actualCount = guestList.getGuestCount();
        int expectedCount = event.getExpectedPopulation();
        return actualCount == expectedCount;
    }

    // Returns false when the date and time are already booked.
    public boolean confirmReservation(AvailabilityChecker checker) {
        if (checker == null) {
            throw new NullPointerException("Availability checker cannot be null.");
        }
        if (!guestList.validateGuestCount()) {
            throw new IllegalStateException(
                    "Reservation refused: the guest list has an invalid number of guests.");
        }
        if (!hasValidGuestList()) {
            throw new IllegalStateException(
                    "Reservation refused: the guest count (" + guestList.getGuestCount()
                    + ") does not match the expected population (" + event.getExpectedPopulation() + ").");
        }

        if (!checker.checkAvailability(event.getDate(), event.getTime())) {
            return false;
        }
        checker.blockSlot(event.getDate(), event.getTime());
        this.checker = checker;
        issueGuestNumbers();
        confirmed = true;
        return true;
    }
}