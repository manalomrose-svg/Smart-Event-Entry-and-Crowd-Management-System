import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;
import java.util.Set;

public class Main {
    private enum BookingStatus {
        PENDING, APPROVED, DECLINED
    }

    private static final class Booking {
        private final int requestNumber;
        private final Customer customer;
        private final Event event;
        private final GuestList guestList;
        private BookingStatus status;
        private String decisionNote = "";
        private Reservation reservation;
        private EntryController entryController;

        private Booking(int requestNumber, Customer customer, Event event, GuestList guestList,
                        BookingStatus status, String decisionNote) {
            this.requestNumber = requestNumber;
            this.customer = customer;
            this.event = event;
            this.guestList = guestList;
            this.status = status;
            this.decisionNote = decisionNote;
        }
    }

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        AvailabilityChecker checker = new AvailabilityChecker();
        List<Customer> customers = new ArrayList<>();
        List<Booking> bookings = new ArrayList<>();
        Staff staff = null;
        boolean running = true;

        while (running) {
            System.out.println("\n===== EVENT BOOKING SYSTEM =====");
            System.out.println("1. Customer menu");
            System.out.println("2. Staff menu");
            System.out.println("3. Exit");
            String choice = ask(scanner, "Choose an option: ");

            switch (choice) {
                case "1":
                    runCustomerMenu(scanner, checker, customers, bookings);
                    break;
                case "2":
                    if (staff == null) {
                        System.out.println("\nPlease enter staff details.");
                        staff = Staff.createFromInput(scanner);
                        staff.assignAvailabilityChecker(checker);
                    }
                    runStaffMenu(scanner, checker, staff, bookings);
                    break;
                case "3":
                    running = false;
                    break;
                default:
                    System.out.println("Invalid choice. Please enter 1, 2, or 3.");
            }
        }

        printFinalSummary(customers, bookings);
        System.out.println("Goodbye!");
        scanner.close();
    }

    private static void runCustomerMenu(Scanner scanner, AvailabilityChecker checker,
                                        List<Customer> customers, List<Booking> bookings) {
        boolean running = true;
        while (running) {
            System.out.println("\n===== CUSTOMER MENU =====");
            System.out.println("1. Submit a reservation request");
            System.out.println("2. Check request status");
            System.out.println("3. Check date and time availability");
            System.out.println("4. Back");
            String choice = ask(scanner, "Choose an option: ");

            switch (choice) {
                case "1":
                    submitRequest(scanner, checker, customers, bookings);
                    break;
                case "2":
                    showCustomerRequest(scanner, bookings);
                    break;
                case "3":
                    checkAvailability(scanner, checker);
                    break;
                case "4":
                    running = false;
                    break;
                default:
                    System.out.println("Invalid choice. Please enter 1 to 4.");
            }
        }
    }

    private static void submitRequest(Scanner scanner, AvailabilityChecker checker,
                                     List<Customer> customers, List<Booking> bookings) {
        Customer customer = readCustomer(scanner);
        Event event = readEvent(scanner);

        GuestList guestList = new GuestList();
        BookingStatus status = BookingStatus.PENDING;
        String note = "";

        long daysUntilEvent = ChronoUnit.DAYS.between(LocalDate.now(), event.getDate());
        if (daysUntilEvent < AvailabilityChecker.MIN_DAYS_BEFORE) {
            status = BookingStatus.DECLINED;
            note = "Bookings must be made at least "
                    + AvailabilityChecker.MIN_DAYS_BEFORE + " days before the event.";
        } else if (!checker.checkAvailability(event.getDate(), event.getTime())) {
            status = BookingStatus.DECLINED;
            note = "The date and time are already booked.";
        } else if (hasPendingRequestForSlot(bookings, event)) {
            System.out.println("A pending request already exists for that date and time.");
            return;
        }

        if (status == BookingStatus.PENDING) {
            collectGuestList(scanner, event, guestList, customer.getName());
        }

        Booking booking = new Booking(bookings.size() + 1, customer, event, guestList, status, note);
        customers.add(customer);
        bookings.add(booking);

        if (status == BookingStatus.PENDING) {
            System.out.println("\nReservation request #" + booking.requestNumber
                    + " sent to staff. Status: PENDING.");
            System.out.println("The booking is not final until staff approves it.");
        } else {
            System.out.println("\nRequest #" + booking.requestNumber + " was declined: " + note);
        }
    }

    private static Customer readCustomer(Scanner scanner) {
        while (true) {
            try {
                String name = readFullName(scanner, "Enter customer first and last name: ");
                String address = Customer.validateAddress(ask(scanner, "Enter address: "));
                int age = readInteger(scanner, "Enter age: ", 0, 150);
                String contact = readContactNumber(scanner);
                return new Customer(name, address, age, contact);
            } catch (IllegalArgumentException e) {
                System.out.println("Refused: " + e.getMessage());
            }
        }
    }

    private static Event readEvent(Scanner scanner) {
        while (true) {
            try {
                LocalDate date = readDate(scanner, "Enter event date (yyyy-MM-dd): ");
                LocalTime time = readTime(scanner, "Enter event time (HH:mm): ");
                String eventType = ask(scanner, "Enter event type: ");
                int expectedPopulation = readInteger(
                        scanner, "Expected guest count (25 to 50): ", 25, 50);
                return new Event(date, time, eventType, expectedPopulation);
            } catch (IllegalArgumentException e) {
                System.out.println("Refused: " + e.getMessage());
                System.out.println("Please enter the event details again.");
            }
        }
    }

    private static void collectGuestList(Scanner scanner, Event event, GuestList guestList,
                                        String customerName) {
        Set<String> normalizedNames = new HashSet<>();
        String customerKey = customerName.toLowerCase(Locale.ROOT);
        System.out.println("\nEnter " + event.getExpectedPopulation()
                + " guest names. Enter each guest's first and last name on one line.");

        while (guestList.getGuestCount() < event.getExpectedPopulation()) {
            int guestNumber = guestList.getGuestCount() + 1;
            String name;
            try {
                name = readFullName(scanner, "Guest " + guestNumber + " of "
                        + event.getExpectedPopulation() + ": ");
            } catch (IllegalArgumentException e) {
                System.out.println("Refused: " + e.getMessage());
                continue;
            }

            String key = name.toLowerCase(Locale.ROOT);
            if (key.equals(customerKey)) {
                System.out.println("Refused: the customer who booked the event cannot be added as a guest.");
                continue;
            }
            if (!normalizedNames.add(key)) {
                System.out.println("Refused: " + name + " is already on this guest list.");
                continue;
            }

            String guestType = readOption(scanner, "Guest type (1 = Standard, 2 = Priority): ", "1", "2");
            boolean priority = guestType.equals("2");
            if (!guestList.addGuest(name, priority)) {
                normalizedNames.remove(key);
                System.out.println("Refused: " + guestList.getAddGuestError(name));
            }
        }

        if (!guestList.lockGuestList()) {
            throw new IllegalStateException("The guest list could not be locked.");
        }
        System.out.println("Guest list complete and locked.");
    }

    private static void showCustomerRequest(Scanner scanner, List<Booking> bookings) {
        int requestNumber = readInteger(scanner, "Enter request number: ", 1, Integer.MAX_VALUE);
        Booking booking = findBooking(bookings, requestNumber);
        if (booking == null) {
            System.out.println("No request found with that number.");
            return;
        }

        System.out.println("\n===== REQUEST #" + booking.requestNumber + " =====");
        System.out.println("Customer: " + booking.customer.getName());
        System.out.println("Event: " + booking.event.getEventType());
        System.out.println("Date/time: " + booking.event.getDate() + " " + booking.event.getTime());
        System.out.println("Expected guests: " + booking.event.getExpectedPopulation());
        System.out.println("Status: " + booking.status);
        if (!booking.decisionNote.isEmpty()) {
            System.out.println("Note: " + booking.decisionNote);
        }
        if (booking.status == BookingStatus.APPROVED) {
            System.out.println("Reservation number: " + booking.reservation.getReservationNumber());
            System.out.println("Guest reservation numbers:");
            for (java.util.Map.Entry<String, String> entry
                    : booking.reservation.getGuestReservationNumbers().entrySet()) {
                System.out.println("  " + entry.getKey() + " -> " + entry.getValue());
            }
        }
    }

    private static void checkAvailability(Scanner scanner, AvailabilityChecker checker) {
        try {
            LocalDate date = readDate(scanner, "Enter date (yyyy-MM-dd): ");
            LocalTime time = readTime(scanner, "Enter time (HH:mm): ");
            System.out.println(checker.getAvailabilityStatus(date, time));
        } catch (IllegalArgumentException e) {
            System.out.println("Refused: " + e.getMessage());
        }
    }

    private static void runStaffMenu(Scanner scanner, AvailabilityChecker checker, Staff staff,
                                     List<Booking> bookings) {
        boolean running = true;
        while (running) {
            System.out.println("\n===== STAFF MENU (" + staff.getName() + ") =====");
            System.out.println("1. View booking requests");
            System.out.println("2. Review a pending request");
            System.out.println("3. Start or continue event monitoring");
            System.out.println("4. Back");
            String choice = ask(scanner, "Choose an option: ");

            switch (choice) {
                case "1":
                    showBookings(bookings);
                    break;
                case "2":
                    reviewRequest(scanner, checker, bookings);
                    break;
                case "3":
                    startMonitoring(scanner, checker, staff, bookings);
                    break;
                case "4":
                    running = false;
                    break;
                default:
                    System.out.println("Invalid choice. Please enter 1 to 4.");
            }
        }
    }

    private static void showBookings(List<Booking> bookings) {
        if (bookings.isEmpty()) {
            System.out.println("No booking requests yet.");
            return;
        }
        System.out.println("\n===== BOOKING REQUESTS =====");
        for (Booking booking : bookings) {
            System.out.println("#" + booking.requestNumber + " | " + booking.customer.getName()
                    + " | " + booking.event.getEventType() + " | " + booking.event.getDate()
                    + " " + booking.event.getTime() + " | " + booking.status);
        }
    }

    private static void reviewRequest(Scanner scanner, AvailabilityChecker checker,
                                      List<Booking> bookings) {
        List<Booking> pending = new ArrayList<>();
        for (Booking booking : bookings) {
            if (booking.status == BookingStatus.PENDING) {
                pending.add(booking);
            }
        }
        if (pending.isEmpty()) {
            System.out.println("There are no pending requests.");
            return;
        }

        showBookings(bookings);
        int requestNumber = readInteger(scanner, "Enter pending request number: ", 1, Integer.MAX_VALUE);
        Booking booking = findBooking(bookings, requestNumber);
        if (booking == null || booking.status != BookingStatus.PENDING) {
            System.out.println("That request is not pending.");
            return;
        }

        showBookingDetails(booking);
        if (ChronoUnit.DAYS.between(LocalDate.now(), booking.event.getDate())
                < AvailabilityChecker.MIN_DAYS_BEFORE) {
            decline(booking, "The event is now less than "
                    + AvailabilityChecker.MIN_DAYS_BEFORE + " days away.");
            return;
        }
        if (!checker.checkAvailability(booking.event.getDate(), booking.event.getTime())) {
            decline(booking, "The date and time are no longer available.");
            return;
        }

        String decision = readOption(scanner, "1. Approve  2. Decline  0. Back: ", "0", "1", "2");
        if (decision.equals("1")) {
            approve(booking, checker);
        } else if (decision.equals("2")) {
            String reason = ask(scanner, "Reason for declining (optional): ");
            decline(booking, reason.isEmpty() ? "Declined by staff." : reason);
        }
    }

    private static void showBookingDetails(Booking booking) {
        System.out.println("\n===== REQUEST #" + booking.requestNumber + " =====");
        System.out.println("Customer: " + booking.customer.provideCustomerDetails());
        System.out.println("Event: " + booking.event.getEventType());
        System.out.println("Date/time: " + booking.event.getDate() + " " + booking.event.getTime());
        System.out.println("Expected population: " + booking.event.getExpectedPopulation());
        System.out.println("Guest list:");
        int number = 1;
        for (Guest guest : booking.guestList.getGuests()) {
            System.out.println("  " + number++ + ". " + guest.getName()
                    + " (" + guest.getParticipantType() + ")");
        }
    }

    private static void approve(Booking booking, AvailabilityChecker checker) {
        try {
            Reservation reservation = new Reservation(
                    booking.customer, booking.event, booking.guestList);
            if (!reservation.confirmReservation(checker)) {
                decline(booking, "The date and time are no longer available.");
                return;
            }
            booking.reservation = reservation;
            booking.status = BookingStatus.APPROVED;
            System.out.println("\nRequest approved.");
            System.out.println("Customer reservation number: " + reservation.getReservationNumber());
            System.out.println("Guest reservation numbers were issued. The customer can view them by request number.");
        } catch (RuntimeException e) {
            System.out.println("Request could not be approved: " + e.getMessage());
        }
    }

    private static void decline(Booking booking, String reason) {
        booking.status = BookingStatus.DECLINED;
        booking.decisionNote = reason;
        System.out.println("Request declined: " + reason);
    }

    private static void startMonitoring(Scanner scanner, AvailabilityChecker checker, Staff staff,
                                        List<Booking> bookings) {
        List<Booking> approved = new ArrayList<>();
        for (Booking booking : bookings) {
            if (booking.status == BookingStatus.APPROVED) {
                approved.add(booking);
            }
        }
        if (approved.isEmpty()) {
            System.out.println("There are no approved bookings to monitor.");
            return;
        }

        showBookings(bookings);
        int requestNumber = readInteger(scanner, "Enter approved request number: ", 1, Integer.MAX_VALUE);
        Booking booking = findBooking(bookings, requestNumber);
        if (booking == null || booking.status != BookingStatus.APPROVED) {
            System.out.println("That request is not approved.");
            return;
        }

        String verification = checker.getEventVerificationMessage(
                booking.event.getDate(), booking.event.getTime());
        if (!checker.verifyEventInProgress(booking.event.getDate(), booking.event.getTime())) {
            System.out.println("Monitoring cannot start: " + verification);
            return;
        }

        if (booking.entryController == null) {
            if (!verifyReservation(scanner, staff, booking.reservation)) {
                return;
            }
            int limit = chooseCapacityLimit(scanner, booking.event);
            QueuePolicy queuePolicy = readOption(scanner,
                    "Queue policy (1 = FIFO, 2 = Priority guests first): ", "1", "2").equals("1")
                    ? new FifoQueuePolicy() : new PriorityQueuePolicy();
            booking.entryController = new EntryController(
                    staff, booking.guestList, new CrowdControl(), limit, queuePolicy);
            System.out.println("Reservation verified. Event monitoring is now open.");
        }

        runMonitoringMenu(scanner, booking);
    }

    private static boolean verifyReservation(Scanner scanner, Staff staff, Reservation reservation) {
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                staff.enterReservationNumber(ask(scanner, "Enter customer reservation number: "));
                if (reservation.getReservationNumber().equalsIgnoreCase(staff.getReservationNumber())) {
                    return true;
                }
                System.out.println("Refused: reservation number does not match.");
            } catch (IllegalArgumentException e) {
                System.out.println("Refused: " + e.getMessage());
            }
        }
        System.out.println("Too many incorrect attempts. Monitoring was not opened.");
        return false;
    }

    private static int chooseCapacityLimit(Scanner scanner, Event event) {
        String choice = readOption(scanner,
                "Capacity rule (1 = expected population, 2 = venue cap): ", "1", "2");
        if (choice.equals("1")) {
            return new ExpectedPopulationCapacityPolicy().getLimit(event);
        }
        int venueCap = readInteger(scanner, "Enter venue cap (25 to 50): ", 25, 50);
        return new CappedCapacityPolicy(venueCap).getLimit(event);
    }

    private static void runMonitoringMenu(Scanner scanner, Booking booking) {
        EntryController controller = booking.entryController;
        boolean running = true;
        while (running) {
            System.out.println("\n===== EVENT MONITORING =====");
            System.out.println("Event: " + booking.event.getEventType() + " | "
                    + booking.event.getDate() + " " + booking.event.getTime());
            System.out.println("1. Register guest entry");
            System.out.println("2. Record guest leaving");
            System.out.println("3. View live crowd counter and queue");
            System.out.println("4. View denied entries");
            System.out.println("5. Finish monitoring and show report");
            String choice = readOption(scanner, "Choose an option: ", "1", "2", "3", "4", "5");

            switch (choice) {
                case "1":
                    registerGuest(scanner, controller);
                    break;
                case "2":
                    recordGuestExit(scanner, controller);
                    break;
                case "3":
                    System.out.println("Guests inside: " + controller.getCrowdCounter().getCurrentCount()
                            + " / " + controller.getLimit());
                    System.out.println("Waiting queue: "
                            + controller.getEntryQueue().getQueuedGuestNames());
                    controller.getCrowdCounter().showAlert();
                    break;
                case "4":
                    System.out.println(DeniedEntry.provideDeniedEntryList(controller.getDeniedEntries()));
                    break;
                case "5":
                    showEventReport(booking, controller);
                    running = false;
                    break;
                default:
                    throw new IllegalStateException("Unexpected monitoring menu choice.");
            }
        }
    }

    private static void registerGuest(Scanner scanner, EntryController controller) {
        String name;
        try {
            name = readFullName(scanner, "Enter guest first and last name: ");
        } catch (IllegalArgumentException e) {
            System.out.println("Refused: " + e.getMessage());
            return;
        }

        Guest guest = controller.getGuestList().findGuest(name);
        if (guest == null) {
            controller.denyEntry(new Guest(name));
            System.out.println("Entry denied: " + name + " is not on the guest list.");
            return;
        }

        try {
            if (controller.requestEntry(guest)) {
                System.out.println("Entry allowed: " + guest.getName());
                System.out.println("Time in: "
                        + controller.getEntryRecord().getTimeIn().withNano(0));
            } else {
                System.out.println("Capacity reached. " + guest.getName() + " was added to the queue.");
                System.out.println("Queue: " + controller.getEntryQueue().getQueuedGuestNames());
            }
            controller.getCrowdCounter().showAlert();
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.out.println("Refused: " + e.getMessage());
        }
    }

    private static void recordGuestExit(Scanner scanner, EntryController controller) {
        String name;
        try {
            name = readFullName(scanner, "Enter leaving guest's first and last name: ");
        } catch (IllegalArgumentException e) {
            System.out.println("Refused: " + e.getMessage());
            return;
        }

        Guest guest = controller.getGuestList().findGuest(name);
        if (guest == null) {
            System.out.println("Refused: " + name + " is not on the guest list.");
            return;
        }
        try {
            EntryRecord record = controller.processExit(guest);
            System.out.println("Exit recorded: " + guest.getName());
            System.out.println("Time out: " + record.getTimeOut().withNano(0));
            System.out.println("Stay time: " + record.provideStayTime() + " minute(s)");
            System.out.println("Guests inside: " + controller.getCrowdCounter().getCurrentCount()
                    + " / " + controller.getLimit());
            System.out.println("Waiting queue: " + controller.getEntryQueue().getQueuedGuestNames());
            controller.getCrowdCounter().showAlert();
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.out.println("Refused: " + e.getMessage());
        }
    }

    private static void showEventReport(Booking booking, EntryController controller) {
        EventReport report = new EventReport(booking.event.getEventType());
        report.compile(booking.guestList, controller.getEntryRecords());
        System.out.println("\n===== EVENT REPORT =====");
        System.out.println("Event: " + report.getEvent());
        System.out.println("Guests inside now: " + controller.getCrowdCounter().getCurrentCount());
        System.out.println("No-shows: " + report.getNoShows());
        System.out.println("Peak hour: " + report.getPeakHours() + ":00");
        System.out.println("Average stay: " + report.getAverageStay() + " minute(s)");
        System.out.println(DeniedEntry.provideDeniedEntryList(controller.getDeniedEntries()));
        for (Guest guest : booking.guestList.getGuests()) {
            System.out.println(guest.getName() + " | " + guest.getStatus());
        }
    }

    private static void printFinalSummary(List<Customer> customers, List<Booking> bookings) {
        System.out.println("\n===== CUSTOMERS (" + customers.size() + ") =====");
        for (Customer customer : customers) {
            System.out.println(customer.provideCustomerDetails());
        }
        System.out.println("\n===== BOOKINGS =====");
        if (bookings.isEmpty()) {
            System.out.println("No booking requests.");
        }
        for (Booking booking : bookings) {
            System.out.println("#" + booking.requestNumber + " | "
                    + booking.customer.getName() + " | " + booking.status);
        }
    }

    private static boolean hasPendingRequestForSlot(List<Booking> bookings, Event event) {
        for (Booking booking : bookings) {
            if (booking.status == BookingStatus.PENDING
                    && booking.event.getDate().equals(event.getDate())
                    && booking.event.getTime().equals(event.getTime())) {
                return true;
            }
        }
        return false;
    }

    private static Booking findBooking(List<Booking> bookings, int requestNumber) {
        for (Booking booking : bookings) {
            if (booking.requestNumber == requestNumber) {
                return booking;
            }
        }
        return null;
    }

    private static String readFullName(Scanner scanner, String prompt) {
        return EventParticipant.validateName(ask(scanner, prompt));
    }

    private static String readContactNumber(Scanner scanner) {
        while (true) {
            try {
                return Customer.validateContactNumber(
                        ask(scanner, "Enter contact number (11 digits, starting with 09): "));
            } catch (IllegalArgumentException e) {
                System.out.println("Refused: " + e.getMessage());
            }
        }
    }

    private static LocalDate readDate(Scanner scanner, String prompt) {
        while (true) {
            try {
                return LocalDate.parse(ask(scanner, prompt));
            } catch (DateTimeParseException e) {
                System.out.println("Refused: Use the format yyyy-MM-dd.");
            }
        }
    }

    private static LocalTime readTime(Scanner scanner, String prompt) {
        while (true) {
            try {
                return LocalTime.parse(ask(scanner, prompt));
            } catch (DateTimeParseException e) {
                System.out.println("Refused: Use the format HH:mm.");
            }
        }
    }

    private static int readInteger(Scanner scanner, String prompt, int minimum, int maximum) {
        while (true) {
            try {
                int value = Integer.parseInt(ask(scanner, prompt));
                if (value >= minimum && value <= maximum) {
                    return value;
                }
                System.out.println("Enter a number from " + minimum + " to " + maximum + ".");
            } catch (NumberFormatException e) {
                System.out.println("Refused: Enter a whole number.");
            }
        }
    }

    private static String readOption(Scanner scanner, String prompt, String... options) {
        while (true) {
            String choice = ask(scanner, prompt);
            for (String option : options) {
                if (option.equals(choice)) {
                    return choice;
                }
            }
            System.out.println("Invalid choice.");
        }
    }

    private static String ask(Scanner scanner, String prompt) {
        System.out.print(prompt);
        return scanner.nextLine().trim();
    }
}
