import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Application facade: owns the main workflow operations and connects domain classes. */
public class SmartEventApp {
    private final AvailabilityChecker availabilityChecker = new AvailabilityChecker();
    private final CsvDataStorage csvDataStorage = new CsvDataStorage();

    // Guests currently inside, so the same guest cannot be entered twice.
    private final Set<String> guestsInside = new HashSet<>();

    public CsvDataStorage getCsvDataStorage() { return csvDataStorage; }
    public void saveCompletedEvent(Event event, Customer customer, Staff staff, EntryController controller) throws java.io.IOException {
        csvDataStorage.saveEvent(event, customer, staff, controller.getGuestList(), controller.getEntryRecords());
    }

    public AvailabilityChecker getAvailabilityChecker() { return availabilityChecker; }
    public Customer createCustomer(String name, String address, int age, String contact) {
        return new Customer(name, address, age, contact);
    }
    public Event createEvent(LocalDate date, LocalTime time, String type, int population) {
        return new Event(date, time, type, population);
    }
    public GuestList createGuestList() { return new GuestList(); }
    public String getGuestAddError(GuestList list, String name) { return list.getAddGuestError(name); }
    public boolean isGuestOnList(EntryController controller, String name) { return controller.checkGuestName(name); }
    public CapacityPolicy createCapacityPolicy(Event event, String choice, Integer venueCap) {
        if ("2".equals(choice)) {
            if (venueCap == null || venueCap < 25 || venueCap > 50)
                throw new EventRuleException("Venue cap must be 25 to 50.");
            return new CappedCapacityPolicy(venueCap);
        }
        return new ExpectedPopulationCapacityPolicy();
    }
    public QueuePolicy createQueuePolicy(String choice) {
        return "1".equals(choice) ? new FifoQueuePolicy() : new PriorityQueuePolicy();
    }
    public void addGuest(GuestList list, String name, boolean priority) {
        String error = list.getAddGuestError(name);
        if (error != null) throw new EventRuleException(error);
        list.addGuest(name, priority);
    }
    public void lockGuestList(GuestList list) {
        if (!list.lockGuestList()) throw new IllegalStateException("Guest list must contain 25 to 50 guests before locking.");
    }
    public boolean isAvailable(AvailabilityChecker checker, Event event) {
        return checker.checkAvailability(event.getDate(), event.getTime());
    }
    public Reservation confirmReservation(Customer customer, Event event, GuestList list, AvailabilityChecker checker) {
        Reservation reservation = new Reservation(customer, event, list);
        return reservation.confirmReservation(checker) ? reservation : null;
    }
    public EntryController createEntryController(Staff staff, GuestList list, int limit, QueuePolicy policy) {
        return new EntryController(staff, list, new CrowdControl(), limit, policy);
    }
    public boolean verifyReservation(EntryController controller, Reservation reservation, String number) {
        return controller.verifyReservationNumber(reservation, number);
    }
    public boolean requestEntry(EntryController controller, Guest guest) { return controller.requestEntry(guest); }
    public void denyEntry(EntryController controller, Guest guest) { controller.denyEntry(guest); }

    public EntryRecord markGuestExit(EntryController controller, Guest guest) {
        guestsInside.remove(guest.getName().trim().toLowerCase());
        return controller.processExit(guest);
    }

    public EventReport compileReport(EntryController controller, Event event) {
        EventReport report = new EventReport(event.getEventType());
        report.compile(controller.getGuestList(), controller.getEntryRecords());
        return report;
    }

    /** Tells the user if the date and time they entered is occupied or not. */
    public String getAvailabilityMessage(Event event) {
        return availabilityChecker.getAvailabilityStatus(event.getDate(), event.getTime());
    }

    /** Reservation number check with a reason (wrong format vs. wrong number). */
    public String getReservationNumberMessage(Reservation reservation, String number) {
        if (!Reservation.isValidReservationNumber(number)) {
            return "Invalid format. Reservation numbers look like RSV-12345678.";
        }
        if (!reservation.verifyReservationNumber(number)) {
            return "Reservation number does not match this reservation.";
        }
        return "Reservation number verified.";
    }

    /** Verification during the event: booked slot AND event date is today. */
    public String verifyEventInProgress(Event event) {
        return availabilityChecker.getEventVerificationMessage(event.getDate(), event.getTime());
    }

    /**
     * Entry with a message. Refuses if the event is not in progress, and does not
     * duplicate the entry if the guest is already inside.
     */
    public String requestEntryWithMessage(EntryController controller, Event event, Guest guest) {
        if (!availabilityChecker.verifyEventInProgress(event.getDate(), event.getTime())) {
            return "Entry refused: " + verifyEventInProgress(event);
        }
        String key = guest.getName().trim().toLowerCase();
        if (guestsInside.contains(key)) {
            return "Guest '" + guest.getName() + "' has already entered. Entry was not duplicated.";
        }
        if (controller.requestEntry(guest)) {
            guestsInside.add(key);
            return "Guest '" + guest.getName() + "' entered.";
        }
        return "Guest '" + guest.getName() + "' was not admitted (queued or denied).";
    }

    /** Restores booked slots from saved CSV rows (row[0] = date, row[1] = time). */
    public int restoreBookedSlots(List<String[]> savedRecords) {
        int restored = 0;
        for (String[] row : savedRecords) {
            try {
                LocalDate date = LocalDate.parse(row[0].trim());
                LocalTime time = LocalTime.parse(row[1].trim());
                if (availabilityChecker.checkAvailability(date, time)) {
                    availabilityChecker.blockSlot(date, time);
                    restored++;
                }
            } catch (RuntimeException e) {
                // Past dates or unreadable rows are skipped on purpose.
            }
        }
        return restored;
    }

    /** Read-only staff/admin summary built from the same live domain objects. */
    public String buildStaffDashboard(EntryController controller) {
        StringBuilder out = new StringBuilder("\n===== STAFF DASHBOARD =====\n");
        out.append("Inside: ").append(controller.getCrowdCounter().getCurrentCount())
           .append(" / ").append(controller.getLimit()).append('\n');
        out.append("Waiting queue: ").append(controller.getEntryQueue().getQueuedGuestNames()).append('\n');
        out.append("Denied names: ").append(controller.getDeniedEntries().size()).append('\n');
        out.append("Guest statuses:\n");
        for (Guest guest : controller.getGuestList().getGuests()) {
            out.append("- ").append(guest.getName()).append(" | ").append(guest.getStatus()).append('\n');
        }
        return out.toString();
    }
}
