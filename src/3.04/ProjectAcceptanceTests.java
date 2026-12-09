import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;

/** Runnable acceptance tests for Tasks 3.04 and 4.04. */
public class ProjectAcceptanceTests {
    private static int passed = 0;

    public static void main(String[] args) {
        testParticipantHierarchyAndOverrides();
        testCapacityPolicyVariants();
        testQueuePolicyVariants();
        testIntegratedCapacityAndQueue();
        System.out.println("\nRESULT: " + passed + " checks passed.");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError("FAILED: " + message);
        passed++;
        System.out.println("PASS: " + message);
    }

    private static void testParticipantHierarchyAndOverrides() {
        EventParticipant[] people = {
            new Customer("Customer A", "Dasmarinas", 20, "09123456789"),
            new Staff("ST-01", "Staff A"),
            new Guest("Guest A"),
            new PriorityGuest("Guest B")
        };
        check(people[0].getParticipantType().equals("Customer"), "Customer overrides participant type");
        check(people[1].getParticipantType().equals("Staff"), "Staff overrides participant type");
        check(people[2].getParticipantType().equals("Guest"), "Guest overrides participant type");
        check(people[3].getParticipantType().equals("Priority guest"), "PriorityGuest overrides participant type");
        check(people[3].getQueuePriority() > people[2].getQueuePriority(),
                "PriorityGuest overrides queue priority");
        for (EventParticipant person : people) {
            check(person.describeParticipant().contains(person.getName()),
                    "Shared polymorphic description works for " + person.getParticipantType());
        }
    }

    private static void testCapacityPolicyVariants() {
        Event event = new Event(LocalDate.now().plusDays(1), LocalTime.of(18, 0), "Concert", 30);
        CapacityPolicy expected = new ExpectedPopulationCapacityPolicy();
        CapacityPolicy capped = new CappedCapacityPolicy(25);
        check(expected.getLimit(event) == 30, "Expected population capacity policy returns event population");
        check(capped.getLimit(event) == 25, "Capped capacity policy applies venue cap");
        check(!expected.getPolicyName().equals(capped.getPolicyName()),
                "Capacity variants are independently selectable");
    }

    private static void testQueuePolicyVariants() {
        Guest standard = new Guest("Standard");
        Guest priority = new PriorityGuest("Priority");
        EntryQueue fifo = new EntryQueue(new FifoQueuePolicy());
        fifo.enqueue(standard); fifo.enqueue(priority);
        check(fifo.dequeue() == standard, "FIFO policy serves first queued guest first");

        EntryQueue prioritized = new EntryQueue(new PriorityQueuePolicy());
        prioritized.enqueue(standard); prioritized.enqueue(priority);
        check(prioritized.dequeue() == priority, "Priority policy serves higher-priority guest first");
    }

    private static void testIntegratedCapacityAndQueue() {
        GuestList list = new GuestList();
        list.addGuest("First");
        list.addGuest("Second", true);
        EntryController controller = new EntryController(
                new Staff("ST-02", "Tester"), list, new CrowdControl(), 1, new PriorityQueuePolicy());
        Guest first = list.findGuest("First");
        Guest second = list.findGuest("Second");
        check(controller.requestEntry(first), "First guest enters while capacity is available");
        check(!controller.requestEntry(second), "Second guest is queued when capacity is full");
        check(controller.getEntryQueue().size() == 1, "Queue stores the waiting guest");
        controller.processExit(first);
        check(second.getStatus() == Status.REGISTERED, "Next queued guest is admitted automatically after exit");
        check(controller.getCrowdCounter().getCurrentCount() == 1,
                "Crowd counter remains accurate after automatic queue admission");
    }
}
