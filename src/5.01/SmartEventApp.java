import java.util.ArrayList;
import java.util.List;

/** Application facade: owns the main workflow operations and connects domain classes. */
public class SmartEventApp {
    private final AvailabilityChecker availabilityChecker = new AvailabilityChecker();
    private final CsvDataStorage csvDataStorage = new CsvDataStorage();

    public CsvDataStorage getCsvDataStorage() { return csvDataStorage; }
    public void saveCompletedEvent(Event event, Customer customer, Staff staff, EntryController controller) throws java.io.IOException {
        csvDataStorage.saveEvent(event, customer, staff, controller.getGuestList(), controller.getEntryRecords());
    }

    public AvailabilityChecker getAvailabilityChecker() { return availabilityChecker; }
    public Customer createCustomer(String name, String address, int age, String contact) {
        return new Customer(name, address, age, contact);
    }
    public Event createEvent(java.time.LocalDate date, java.time.LocalTime time, String type, int population) {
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
    public EntryRecord markGuestExit(EntryController controller, Guest guest) { return controller.processExit(guest); }
    public EventReport compileReport(EntryController controller, Event event) {
        EventReport report = new EventReport(event.getEventType());
        report.compile(controller.getGuestList(), controller.getEntryRecords());
        return report;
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
