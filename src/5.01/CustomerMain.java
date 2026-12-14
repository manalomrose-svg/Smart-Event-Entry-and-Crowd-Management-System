import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Scanner;

/**
 * Customer entry point. The customer enters the date and time, kind of event, capacity and
 * the names of the expected guests, then waits for the staff. Once the staff approves,
 * the customer sees a reservation number for every guest. If the date and time is occupied,
 * the staff declines and the customer sees the reason.
 *
 * A request made less than AvailabilityChecker.MIN_DAYS_BEFORE days before the event is
 * declined automatically (and saved as DECLINED so the customer can still see the result).
 */
public class CustomerMain {
    private final SmartEventApp app;
    private final RequestStore store;
    private final Scanner scanner = new Scanner(System.in);

    public CustomerMain(SmartEventApp app, RequestStore store) {
        this.app = app;
        this.store = store;
    }

    public static void main(String[] args) {
        SmartEventApp app = new SmartEventApp();
        RequestStore store = new RequestStore();

        // Load booked slots so the customer gets an early hint if a date is taken.
        try {
            app.restoreBookedSlots(app.getCsvDataStorage().loadRecords());
        } catch (IOException e) {
            System.out.println("Warning: saved history could not be loaded.");
        }
        try {
            app.restoreBookedSlots(store.approvedSlotRows());
        } catch (IOException e) {
            System.out.println("Warning: approved requests could not be loaded.");
        }

        try {
            new CustomerMain(app, store).run();
        } catch (NoSuchElementException e) {
            System.out.println("\nInput closed. Goodbye.");
        }
    }

    // ---------------------------------------------------------------- menu

    public void run() {
        while (true) {
            System.out.println("\n===== EVENT RESERVATION (CUSTOMER) =====");
            System.out.println("1. Send a new reservation request");
            System.out.println("2. Check the status of my request");
            System.out.println("3. Check if a date and time is available");
            System.out.println("0. Exit");
            String choice = ask("Choose: ");

            switch (choice) {
                case "1": submitRequest(); break;
                case "2": checkStatus(); break;
                case "3": checkDate(); break;
                case "0": System.out.println("Goodbye."); return;
                default: System.out.println("Invalid choice.");
            }
        }
    }

    // ------------------------------------------------------------- request

    private void submitRequest() {
        System.out.println("\n--- NEW RESERVATION REQUEST ---");
        System.out.println("Note: requests must be made at least "
                + AvailabilityChecker.MIN_DAYS_BEFORE + " days before the event.");
        String name = askRequired("Your first and last name: ");
        String address = askRequired("Address: ");
        int age = askInt("Age: ", 1, 120);
        String contact = askRequired("Contact number (11 digits, starting with 09): ");

        try {
            app.createCustomer(name, address, age, contact); // uses the system's own validation
        } catch (RuntimeException e) {
            System.out.println("Invalid customer details: " + e.getMessage());
            return;
        }

        String eventType = askEventType();
        LocalDate date = askDate();
        LocalTime time = askTime();

        // 3-day rule: too late -> declined automatically, no need to enter capacity or guests.
        if (isTooLate(date)) {
            autoDeclineRequest(name, address, age, contact, eventType, date, time);
            return;
        }

        if (!confirmDespiteHint(date, time)) {
            System.out.println("Request cancelled.");
            return;
        }

        int capacity = askInt("Capacity (number of expected guests, 25 to 50): ", 25, 50);
        try {
            app.createEvent(date, time, eventType, capacity);
        } catch (RuntimeException e) {
            System.out.println("Invalid event details: " + e.getMessage());
            return;
        }

        List<String> guests = askGuests(capacity);
        if (guests == null) {
            System.out.println("Request cancelled.");
            return;
        }

        RequestStore.Entry entry = new RequestStore.Entry();
        entry.customerName = name;
        entry.address = address;
        entry.age = age;
        entry.contact = contact;
        entry.eventType = eventType;
        entry.date = date;
        entry.time = time;
        entry.capacity = capacity;
        entry.guests = guests;

        try {
            store.add(entry);
        } catch (IOException e) {
            System.out.println("Could not send the request: " + e.getMessage());
            return;
        }

        System.out.println("\nRequest sent to the staff. Your request number is #" + entry.id + ".");
        System.out.println("Please wait for the staff to approve or decline it.");
        System.out.println("Choose option 2 and enter your request number to see the result.");
    }

    // Saves the request as DECLINED so it shows up under "Check the status of my request".
    private void autoDeclineRequest(String name, String address, int age, String contact,
                                    String eventType, LocalDate date, LocalTime time) {
        String reason = tooLateReason();

        RequestStore.Entry entry = new RequestStore.Entry();
        entry.customerName = name;
        entry.address = address;
        entry.age = age;
        entry.contact = contact;
        entry.eventType = eventType;
        entry.date = date;
        entry.time = time;
        entry.capacity = 0; // not asked: the request was declined before this step
        entry.status = RequestStore.DECLINED;
        entry.note = reason;

        System.out.println("\nSorry, your request was AUTOMATICALLY DECLINED.");
        System.out.println("Reason: " + reason);
        try {
            store.add(entry);
            System.out.println("Your request number is #" + entry.id
                    + ". You can see this result again with option 2.");
        } catch (IOException e) {
            System.out.println("(The result could not be saved: " + e.getMessage() + ")");
        }
        System.out.println("Please send a new request with a later date.");
    }

    // Collects exactly "capacity" valid guest names. Several names may be typed per line, separated by commas.
    private List<String> askGuests(int capacity) {
        GuestList checkList = app.createGuestList(); // only used to validate names
        List<String> guests = new ArrayList<>();
        System.out.println("\nEnter the names of the " + capacity + " expected guests.");
        System.out.println("You may type several names on one line, separated by commas. Type CANCEL to stop.");

        while (guests.size() < capacity) {
            String line = ask("Guest " + (guests.size() + 1) + " of " + capacity + ": ");
            if (line.equalsIgnoreCase("cancel")) {
                return null;
            }
            for (String raw : line.split(",")) {
                String guest = raw.trim();
                if (guest.isEmpty()) {
                    continue;
                }
                if (guests.size() >= capacity) {
                    System.out.println("  Capacity reached. Ignored: " + guest);
                    break;
                }
                try {
                    String error = app.getGuestAddError(checkList, guest);
                    if (error != null) {
                        System.out.println("  Skipped '" + guest + "': " + error);
                        continue;
                    }
                    app.addGuest(checkList, guest, false);
                    guests.add(guest);
                } catch (RuntimeException e) {
                    System.out.println("  Skipped '" + guest + "': " + e.getMessage());
                }
            }
        }
        System.out.println("Guest list complete (" + guests.size() + " guests).");
        return guests;
    }

    // Shows an early hint. The staff still makes the final decision.
    private boolean confirmDespiteHint(LocalDate date, LocalTime time) {
        try {
            System.out.println(app.getAvailabilityChecker().getAvailabilityStatus(date, time));
            if (!app.getAvailabilityChecker().checkAvailability(date, time)) {
                return ask("The staff will most likely decline this. Send the request anyway? (y/n): ")
                        .equalsIgnoreCase("y");
            }
        } catch (IllegalArgumentException e) {
            System.out.println("Cannot check: " + e.getMessage());
            return false;
        }
        return true;
    }

    // -------------------------------------------------------------- status

    private void checkStatus() {
        int id = askInt("Request number: ", 1, Integer.MAX_VALUE);
        String name = askRequired("Your name (as written in the request): ");

        RequestStore.Entry r;
        try {
            r = store.find(id);
        } catch (IOException e) {
            System.out.println("Could not read requests: " + e.getMessage());
            return;
        }
        if (r == null || !r.customerName.equalsIgnoreCase(name.trim())) {
            System.out.println("No request found with that number and name.");
            return;
        }

        System.out.println("\n===== REQUEST #" + r.id + " =====");
        System.out.println("Kind of event: " + r.eventType);
        System.out.println("Date and time: " + r.date + " " + r.time);
        if (r.capacity > 0) {
            System.out.println("Capacity     : " + r.capacity);
        }
        System.out.println("Status       : " + r.status);

        switch (r.status) {
            case RequestStore.PENDING:
                System.out.println("\nStill waiting for the staff. Please check again later.");
                break;
            case RequestStore.APPROVED:
                System.out.println("\nYour reservation is APPROVED.");
                System.out.println("Your reservation number: " + r.reservationNumber);
                System.out.println("\nReservation number per guest (each guest must present their own):");
                for (int i = 0; i < r.guests.size(); i++) {
                    String number = i < r.guestNumbers.size() ? r.guestNumbers.get(i) : "(none)";
                    System.out.println("  " + (i + 1) + ". " + r.guests.get(i) + " -> " + number);
                }
                break;
            case RequestStore.DECLINED:
                System.out.println("\nSorry, your reservation was DECLINED.");
                System.out.println("Reason: " + (r.note.isEmpty() ? "Not specified." : r.note));
                System.out.println("You may send a new request with a different date or time.");
                break;
            default:
                break;
        }
    }

    private void checkDate() {
        LocalDate date = askDate();
        if (isTooLate(date)) {
            System.out.println("Bookings must be made at least " + AvailabilityChecker.MIN_DAYS_BEFORE
                    + " days before the event, so a request for this date will be auto-declined.");
            return;
        }
        LocalTime time = askTime();
        try {
            System.out.println(app.getAvailabilityChecker().getAvailabilityStatus(date, time));
        } catch (IllegalArgumentException e) {
            System.out.println("Cannot check: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------- helpers

    // True when the event is closer than the minimum number of days.
    private boolean isTooLate(LocalDate date) {
        return ChronoUnit.DAYS.between(LocalDate.now(), date) < AvailabilityChecker.MIN_DAYS_BEFORE;
    }

    private String tooLateReason() {
        return "Auto-declined: bookings must be made at least "
                + AvailabilityChecker.MIN_DAYS_BEFORE + " days before the event.";
    }

    private LocalDate askDate() {
        while (true) {
            String input = ask("Date of the event (YYYY-MM-DD): ");
            try {
                LocalDate date = LocalDate.parse(input);
                if (date.isBefore(LocalDate.now())) {
                    System.out.println("The date cannot be in the past.");
                    continue;
                }
                return date;
            } catch (DateTimeParseException e) {
                System.out.println("Invalid date. Example: 2027-01-15");
            }
        }
    }

    private LocalTime askTime() {
        while (true) {
            String input = ask("Time of the event (HH:MM, 24-hour, e.g. 18:00): ");
            try {
                return LocalTime.parse(input);
            } catch (DateTimeParseException e) {
                System.out.println("Invalid time. Example: 18:00");
            }
        }
    }

    private int askInt(String prompt, int min, int max) {
        while (true) {
            String input = ask(prompt);
            try {
                int value = Integer.parseInt(input);
                if (value >= min && value <= max) {
                    return value;
                }
            } catch (NumberFormatException ignored) {
                // falls through to the message below
            }
            System.out.println("Please enter a whole number" + (max == Integer.MAX_VALUE
                    ? " of at least " + min + "." : " from " + min + " to " + max + "."));
        }
    }

    private String askRequired(String prompt) {
        while (true) {
            String input = ask(prompt);
            if (!input.isEmpty()) {
                return input;
            }
            System.out.println("This cannot be empty.");
        }
    }

    private String askEventType() {
        while (true) {
            String input = askRequired("Kind of event (e.g. Wedding, Conference): ");
            try {
                return Event.validateEventType(input);
            } catch (IllegalArgumentException e) {
                System.out.println("Refused: " + e.getMessage());
            }
        }
    }

    private String ask(String prompt) {
        System.out.print(prompt);
        return scanner.nextLine().trim();
    }
}