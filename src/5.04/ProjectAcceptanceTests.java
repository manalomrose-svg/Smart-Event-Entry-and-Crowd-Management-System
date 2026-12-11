import java.time.LocalDate;
import java.time.LocalTime;

/** Runnable acceptance and rule tests for Tasks 3–6. */
public class ProjectAcceptanceTests {
    private static int passed = 0;
    public static void main(String[] args) {
        testParticipantHierarchyAndOverrides();
        testCapacityPolicyVariants();
        testQueuePolicyVariants();
        testIntegratedCapacityAndQueue();
        testAppFacadeAndStaffDashboard();
        testRuleExceptionsAndExtension();
        testFullMainWorkflow();
        System.out.println("\nRESULT: " + passed + " checks passed.");
    }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("FAILED: " + message);
        passed++; System.out.println("PASS: " + message);
    }
    private static void testParticipantHierarchyAndOverrides() {
        EventParticipant[] people = { new Customer("Customer A", "Dasmarinas", 20, "09123456789"),
            new Staff("ST-01", "Staff A"), new Guest("Guest A"), new PriorityGuest("Guest B") };
        check(people[0].getParticipantType().equals("Customer"), "Customer overrides participant type");
        check(people[1].getParticipantType().equals("Staff"), "Staff overrides participant type");
        check(people[2].getParticipantType().equals("Guest"), "Guest overrides participant type");
        check(people[3].getParticipantType().equals("Priority guest"), "PriorityGuest overrides participant type");
        check(people[3].getQueuePriority() > people[2].getQueuePriority(), "PriorityGuest overrides queue priority");
        for (EventParticipant person : people) check(person.describeParticipant().contains(person.getName()),
            "Polymorphic description works for " + person.getParticipantType());
    }
    private static void testCapacityPolicyVariants() {
        Event event = futureEvent(30);
        CapacityPolicy expected = new ExpectedPopulationCapacityPolicy();
        CapacityPolicy capped = new CappedCapacityPolicy(25);
        check(expected.getLimit(event) == 30, "Expected-population capacity policy");
        check(capped.getLimit(event) == 25, "Venue-cap capacity policy");
        check(!expected.getPolicyName().equals(capped.getPolicyName()), "Capacity variants have distinct names");
    }
    private static void testQueuePolicyVariants() {
        Guest standard = new Guest("Standard"), priority = new PriorityGuest("Priority");
        EntryQueue fifo = new EntryQueue(new FifoQueuePolicy()); fifo.enqueue(standard); fifo.enqueue(priority);
        check(fifo.dequeue() == standard, "FIFO serves first queued guest first");
        EntryQueue prioritized = new EntryQueue(new PriorityQueuePolicy()); prioritized.enqueue(standard); prioritized.enqueue(priority);
        check(prioritized.dequeue() == priority, "Priority policy serves priority guest first");
    }
    private static void testIntegratedCapacityAndQueue() {
        GuestList list = new GuestList(); list.addGuest("First"); list.addGuest("Second", true);
        EntryController c = new EntryController(new Staff("ST-02", "Tester"), list, new CrowdControl(), 1, new PriorityQueuePolicy());
        Guest first = list.findGuest("First"), second = list.findGuest("Second");
        check(c.requestEntry(first), "Guest enters while capacity is available");
        check(!c.requestEntry(second), "Guest is queued when capacity is full");
        check(c.getEntryQueue().size() == 1, "Queue stores waiting guest");
        c.processExit(first);
        check(second.getStatus() == Status.REGISTERED, "Next queued guest is admitted after exit");
        check(c.getCrowdCounter().getCurrentCount() == 1, "Crowd count remains accurate after queue admission");
    }
    private static void testAppFacadeAndStaffDashboard() {
        SmartEventApp app = new SmartEventApp(); GuestList list = app.createGuestList();
        list.addGuest("A"); list.addGuest("B");
        EntryController c = app.createEntryController(new Staff("ST-03", "Admin"), list, 2, new FifoQueuePolicy());
        app.requestEntry(c, list.findGuest("A"));
        String dashboard = app.buildStaffDashboard(c);
        check(dashboard.contains("Inside: 1 / 2"), "Staff dashboard shows current capacity usage");
        check(dashboard.contains("A | REGISTERED"), "Staff dashboard reads live guest status");
        check(app.compileReport(c, futureEvent(25)) != null, "App facade compiles the event report");
    }
    private static void testRuleExceptionsAndExtension() {
        SmartEventApp app = new SmartEventApp(); GuestList list = app.createGuestList(); list.addGuest("Duplicate");
        boolean duplicateRejected = false;
        try { app.addGuest(list, "Duplicate", false); } catch (EventRuleException ex) { duplicateRejected = ex.getMessage().contains("already on the list"); }
        check(duplicateRejected, "Duplicate guest produces a meaningful domain exception");
        CapacityPolicy custom = new CapacityPolicy() {
            public int getLimit(Event event) { return Math.max(1, event.getExpectedPopulation() - 5); }
            public String getPolicyName() { return "Five-below-expected extension"; }
        };
        check(custom.getLimit(futureEvent(30)) == 25, "New capacity rule plugs in without changing existing policy classes");
    }

    private static void testFullMainWorkflow() {
        SmartEventApp app = new SmartEventApp();
        Customer customer = app.createCustomer("Test Customer", "Bulan", 21, "09123456789");
        Event event = futureEvent(25);
        GuestList list = app.createGuestList();
        for (int i = 1; i <= 25; i++) app.addGuest(list, "Guest" + i, i == 25);
        app.lockGuestList(list);
        Reservation reservation = app.confirmReservation(customer, event, list, app.getAvailabilityChecker());
        check(reservation != null && reservation.isConfirmed(), "Full workflow confirms a valid reservation");
        EntryController controller = app.createEntryController(new Staff("QA-01", "QA Staff"), list, 25, new FifoQueuePolicy());
        check(app.verifyReservation(controller, reservation, reservation.getReservationNumber()), "Staff verifies the reservation number");
        Guest guest = list.findGuest("Guest1");
        check(app.requestEntry(controller, guest), "Full workflow registers a listed guest");
        check(app.markGuestExit(controller, guest).getTimeOut() != null, "Full workflow records guest exit time");
        app.denyEntry(controller, new Guest("NotInvited"));
        check(controller.getDeniedEntries().size() == 1, "Full workflow records a denied entry");
        check(app.compileReport(controller, event).getNoShows() == 24, "Full workflow calculates no-shows in event report");
    }
    private static Event futureEvent(int population) { return new Event(LocalDate.now().plusDays(2), LocalTime.of(18,0), "Test Event", population); }
}
