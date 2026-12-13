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
 * Staff entry point. Staff reviews the requests sent by customers: expected guest names,
 * capacity, kind of event, and whether the date/time is occupied or still available.
 * Available -> staff may approve (or decline). Occupied -> the request must be declined.
 *
 * A pending request whose event is now less than AvailabilityChecker.MIN_DAYS_BEFORE days
 * away is declined automatically when the staff opens it for review.
 */
public class StaffMain {
    private final SmartEventApp app;
    private final RequestStore store;
    private final Scanner scanner = new Scanner(System.in);

    public StaffMain(SmartEventApp app, RequestStore store) {
        this.app = app;
        this.store = store;
    }

    public static void main(String[] args) {
        SmartEventApp app = new SmartEventApp();
        RequestStore store = new RequestStore();

        // Load saved history so already-booked dates show as "Occupied".
        try {
            int restored = app.restoreBookedSlots(app.getCsvDataStorage().loadRecords());
            System.out.println("CSV history loaded. " + restored + " booked slot(s) restored.");
        } catch (IOException e) {
            System.out.println("Warning: saved CSV data could not be loaded: " + e.getMessage());
        }
        try {
            int restored = app.restoreBookedSlots(store.approvedSlotRows());
            System.out.println(restored + " approved request slot(s) restored.");
            for (String number : store.allReservationNumbers()) {
                Reservation.registerIssuedNumber(number); // never issue the same number twice
            }
        } catch (IOException e) {
            System.out.println("Warning: saved requests could not be loaded: " + e.getMessage());
        }

        try {
            new StaffMain(app, store).run();
        } catch (NoSuchElementException e) {
            System.out.println("\nInput closed. Goodbye.");
        }
    }

    // ---------------------------------------------------------------- menu

    public void run() {
        while (true) {
            System.out.println("\n===== STAFF PANEL =====");
            System.out.println("Pending requests: " + countByStatus(RequestStore.PENDING));
            System.out.println("1. View all requests");
            System.out.println("2. Review a request (approve / decline)");
            System.out.println("3. Check if a date and time is occupied");
            System.out.println("0. Exit");
            String choice = ask("Choose: ");

            switch (choice) {
                case "1": listRequests(); break;
                case "2": reviewMenu(); break;
                case "3": checkDate(); break;
                case "0": System.out.println("Goodbye."); return;
                default: System.out.println("Invalid choice.");
            }
        }
    }

    private void listRequests() {
        List<RequestStore.Entry> requests = loadRequests();
        if (requests.isEmpty()) {
            System.out.println("No requests yet.");
            return;
        }
        System.out.println("\n--- REQUESTS ---");
        for (RequestStore.Entry r : requests) {
            System.out.println("#" + r.id + " | " + r.customerName + " | " + r.eventType + " | "
                    + r.date + " " + r.time + " | Capacity: " + r.capacity + " | " + r.status);
        }
    }

    private void reviewMenu() {
        List<RequestStore.Entry> requests = loadRequests();
        if (requests.isEmpty()) {
            System.out.println("No requests to review.");
            return;
        }
        listRequests();
        RequestStore.Entry request = findRequest(requests, ask("Enter request number: "));
        if (request == null) {
            System.out.println("Request not found.");
            return;
        }
        review(request);
    }

    // -------------------------------------------------------------- review

    private void review(RequestStore.Entry r) {
        showDetails(r);

        if (!RequestStore.PENDING.equals(r.status)) {
            System.out.println("\nThis request was already " + r.status + ".");
            return;
        }

        // 3-day rule: the event is now too close, so it cannot be approved anymore.
        if (isTooLate(r)) {
            System.out.println("\nThe event is less than " + AvailabilityChecker.MIN_DAYS_BEFORE
                    + " days away, so this request is automatically declined.");
            decline(r, tooLateReason());
            return;
        }

        if (!isAvailable(r)) {
            String reason = unavailableReason(r);
            System.out.println("\nThis request cannot be approved: " + reason);
            if (ask("Decline this request? (y/n): ").equalsIgnoreCase("y")) {
                decline(r, reason);
            }
            return;
        }

        System.out.println("\nThis date and time is AVAILABLE.");
        System.out.println("1. Approve");
        System.out.println("2. Decline");
        System.out.println("0. Back");
        String choice = ask("Choose: ");
        if (choice.equals("1")) {
            approve(r);
        } else if (choice.equals("2")) {
            String reason = ask("Reason for declining: ");
            decline(r, reason.isEmpty() ? "Declined by staff." : reason);
        }
    }

    private void showDetails(RequestStore.Entry r) {
        System.out.println("\n===== REQUEST #" + r.id + " =====");
        System.out.println("Customer      : " + r.customerName + " (" + r.contact + ")");
        System.out.println("Kind of event : " + r.eventType);
        System.out.println("Date          : " + r.date);
        System.out.println("Time          : " + r.time);
        System.out.println("Capacity      : " + r.capacity + " (expected population)");
        System.out.println("Guests on list: " + r.guests.size());
        System.out.println("Availability  : " + availabilityMessage(r));
        System.out.println("Status        : " + r.status + (r.note.isEmpty() ? "" : " (" + r.note + ")"));
        if (RequestStore.APPROVED.equals(r.status)) {
            System.out.println("Customer reservation number: " + r.reservationNumber);
        }
        System.out.println("\nExpected guests:");
        for (int i = 0; i < r.guests.size(); i++) {
            String number = i < r.guestNumbers.size() ? "  " + r.guestNumbers.get(i) : "";
            System.out.println("  " + (i + 1) + ". " + r.guests.get(i) + number);
        }
        if (r.guests.isEmpty()) {
            System.out.println("  (no guests on the list)");
        }
    }

    private void approve(RequestStore.Entry r) {
        try {
            Customer customer = app.createCustomer(r.customerName, r.address, r.age, r.contact);
            Event event = app.createEvent(r.date, r.time, r.eventType, r.capacity);
            GuestList list = app.createGuestList();
            for (String guest : r.guests) {
                app.addGuest(list, guest, false);
            }
            app.lockGuestList(list);

            Reservation reservation = app.confirmReservation(customer, event, list, app.getAvailabilityChecker());
            if (reservation == null) {
                decline(r, "Date and time already occupied.");
                return;
            }

            r.status = RequestStore.APPROVED;
            r.note = "";
            r.reservationNumber = reservation.getReservationNumber();
            r.guests = new ArrayList<>(reservation.getGuestReservationNumbers().keySet());
            r.guestNumbers = new ArrayList<>(reservation.getGuestReservationNumbers().values());
            store.update(r);

            System.out.println("\nAPPROVED. Customer reservation number: " + r.reservationNumber);
            System.out.println(r.guestNumbers.size() + " guest reservation number(s) were issued.");
            System.out.println("The customer can now see them by checking request #" + r.id + ".");
        } catch (IOException e) {
            System.out.println("\nApproved in memory, but the request could not be saved: " + e.getMessage());
        } catch (RuntimeException e) {
            // e.g. guest count does not match the expected population
            System.out.println("\nCannot approve yet: " + e.getMessage());
            System.out.println("The request stays PENDING.");
        }
    }

    private void decline(RequestStore.Entry r, String reason) {
        r.status = RequestStore.DECLINED;
        r.note = reason;
        try {
            store.update(r);
            System.out.println("\nDECLINED. Reason: " + reason);
        } catch (IOException e) {
            System.out.println("\nThe decision could not be saved: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------- helpers

    private void checkDate() {
        try {
            LocalDate date = LocalDate.parse(ask("Date (YYYY-MM-DD): "));
            LocalTime time = LocalTime.parse(ask("Time (HH:MM): "));
            System.out.println(app.getAvailabilityChecker().getAvailabilityStatus(date, time));
        } catch (DateTimeParseException e) {
            System.out.println("Invalid date or time format.");
        } catch (IllegalArgumentException e) {
            System.out.println("Cannot check: " + e.getMessage());
        }
    }

    // True when the event is still in the future (or today) but closer than the minimum days.
    // Dates that already passed are handled separately by unavailableReason().
    private boolean isTooLate(RequestStore.Entry r) {
        if (r.date.isBefore(LocalDate.now())) {
            return false;
        }
        return ChronoUnit.DAYS.between(LocalDate.now(), r.date) < AvailabilityChecker.MIN_DAYS_BEFORE;
    }

    private String tooLateReason() {
        return "Auto-declined: bookings must be made at least "
                + AvailabilityChecker.MIN_DAYS_BEFORE + " days before the event.";
    }

    private boolean isAvailable(RequestStore.Entry r) {
        try {
            return app.getAvailabilityChecker().checkAvailability(r.date, r.time);
        } catch (IllegalArgumentException e) {
            return false; // e.g. date is in the past
        }
    }

    private String availabilityMessage(RequestStore.Entry r) {
        try {
            return app.getAvailabilityChecker().getAvailabilityStatus(r.date, r.time);
        } catch (IllegalArgumentException e) {
            return "Not available: " + e.getMessage() + ".";
        }
    }

    private String unavailableReason(RequestStore.Entry r) {
        return r.date.isBefore(LocalDate.now())
                ? "The date has already passed."
                : "Date and time already occupied.";
    }

    private List<RequestStore.Entry> loadRequests() {
        try {
            return store.loadAll();
        } catch (IOException e) {
            System.out.println("Could not read requests: " + e.getMessage());
            return new ArrayList<>();
        }
    }

    private RequestStore.Entry findRequest(List<RequestStore.Entry> requests, String input) {
        try {
            int id = Integer.parseInt(input.trim());
            for (RequestStore.Entry r : requests) {
                if (r.id == id) {
                    return r;
                }
            }
        } catch (NumberFormatException ignored) {
            // falls through to null
        }
        return null;
    }

    private int countByStatus(String status) {
        int count = 0;
        for (RequestStore.Entry r : loadRequests()) {
            if (status.equals(r.status)) {
                count++;
            }
        }
        return count;
    }

    private String ask(String prompt) {
        System.out.print(prompt);
        return scanner.nextLine().trim();
    }
}   