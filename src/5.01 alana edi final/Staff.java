import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

public class Staff extends EventParticipant {
    private final String staffID;
    private String reservationNumber;
    private String guestName;
    private EntryController controller;
    private AvailabilityChecker availabilityChecker;

    public Staff(String staffID, String name) {
        super(name);
        this.staffID = validateStaffID(staffID);
    }

    static String validateStaffID(String staffID) {
        if (staffID == null || staffID.trim().isEmpty()) {
            throw new IllegalArgumentException("Staff ID cannot be null or empty.");
        }
        return staffID.trim();
    }

    @Override
    public String getParticipantType() { return "Staff"; }

    public String getStaffID() {
        return staffID;
    }


    public String getReservationNumber() {
        return reservationNumber;
    }

    public String getGuestName() {
        return guestName;
    }

    // Store the input; the controller will verify it in the next task.
    public void enterReservationNumber(String number) {
        if (number == null || number.trim().isEmpty()) {
            throw new IllegalArgumentException("Reservation number cannot be null or empty.");
        }
        if (!number.trim().matches("[A-Za-z0-9\\-]{3,36}")) {
            throw new IllegalArgumentException(
                "Reservation number must be 3-36 characters and contain only letters, digits or '-'.");
        }
        reservationNumber = number.trim();
        guestName = null;
    }

    public void enterGuestName(String name) {
        if (reservationNumber == null) {
            throw new IllegalStateException("Enter the reservation number before the guest name.");
        }
        guestName = EventParticipant.validateName(name);
    }

    // Called by EntryController so the staff member can reach the shared controller.
    void assignController(EntryController controller) {
        this.controller = controller;
    }

    // Gives the staff member access to the shared availability/booking checker.
    void assignAvailabilityChecker(AvailabilityChecker checker) {
        this.availabilityChecker = checker;
    }

    // Delegates exit processing to the entry controller; time out is recorded automatically.
    public EntryRecord markGuestExit(Guest guest) {
        if (guest == null) {
            throw new IllegalArgumentException("Guest cannot be null.");
        }
        requireController();
        return controller.processExit(guest);
    }

    // Reads the count from the shared CrowdControl object.
    public int viewLiveCrowdCounter() {
        requireController();
        return controller.getCrowdCounter().getCurrentCount();
    }

    // ---------- Booking approval ----------

    public String checkSlotAvailability(LocalDate date, LocalTime slot) {
        requireChecker();
        return availabilityChecker.getAvailabilityStatus(date, slot);
    }

    public List<AvailabilityChecker.BookingRequest> viewPendingRequests() {
        requireChecker();
        return availabilityChecker.getPendingRequests();
    }

    public AvailabilityChecker.BookingRequest approveBooking(AvailabilityChecker.BookingRequest request) {
        requireChecker();
        requireRequest(request);
        return availabilityChecker.approveRequest(request.getDate(), request.getSlot());
    }

    public AvailabilityChecker.BookingRequest declineBooking(AvailabilityChecker.BookingRequest request,
                                                             String reason) {
        requireChecker();
        requireRequest(request);
        return availabilityChecker.declineRequest(request.getDate(), request.getSlot(), reason);
    }

    // Verification during the event: the slot must be booked AND today must be the event date.
    public String verifyEventToday(LocalDate date, LocalTime slot) {
        requireChecker();
        return availabilityChecker.getEventVerificationMessage(date, slot);
    }

    private void requireController() {
        if (controller == null) {
            throw new IllegalStateException("Staff is not assigned to an entry controller.");
        }
    }

    private void requireChecker() {
        if (availabilityChecker == null) {
            throw new IllegalStateException("Staff is not assigned to an availability checker.");
        }
    }

    private void requireRequest(AvailabilityChecker.BookingRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Booking request cannot be null.");
        }
    }

    // ---------- Input prompts: each field retries on its own ----------

    private static String readStaffID(Scanner scanner) {
        while (true) {
            System.out.print("Enter staff ID: ");
            try {
                return validateStaffID(scanner.nextLine());
            } catch (IllegalArgumentException e) {
                System.out.println("Refused: " + e.getMessage() + "\n");
            }
        }
    }

    private static String readStaffName(Scanner scanner) {
        while (true) {
            System.out.print("Enter staff first and last name: ");
            String name = scanner.nextLine();
            try {
                // Reuses the name rules of EventParticipant without duplicating them here.
                new Staff("probe", name);
                return name;
            } catch (IllegalArgumentException e) {
                System.out.println("Refused: " + e.getMessage() + "\n");
            }
        }
    }

    static Staff createFromInput(Scanner scanner) {
        String id = readStaffID(scanner);
        String name = readStaffName(scanner);
        return new Staff(id, name);
    }

    private static void readReservationNumber(Scanner scanner, Staff staff) {
        while (true) {
            System.out.print("Enter reservation number: ");
            try {
                staff.enterReservationNumber(scanner.nextLine());
                System.out.println("Reservation number stored: " + staff.getReservationNumber());
                return;
            } catch (IllegalArgumentException e) {
                System.out.println("Refused: " + e.getMessage() + "\n");
            }
        }
    }

    private static void readGuestName(Scanner scanner, Staff staff) {
        if (staff.getReservationNumber() == null) {
            System.out.println("Refused: Enter the reservation number before the guest name.");
            return;
        }
        while (true) {
            System.out.print("Enter guest name: ");
            try {
                staff.enterGuestName(scanner.nextLine());
                System.out.println("Guest name stored: " + staff.getGuestName());
                return;
            } catch (IllegalArgumentException e) {
                System.out.println("Refused: " + e.getMessage() + "\n");
            }
        }
    }

    // ---------- Staff menu (shared by Staff.main and Main) ----------

    static void runMenu(Scanner scanner, Staff staff,
                        Map<AvailabilityChecker.BookingRequest, Customer> requesters) {
        boolean running = true;

        while (running) {
            System.out.println("\n===== STAFF MENU (" + staff.getName() + ") =====");
            System.out.println("1. Enter reservation number");
            System.out.println("2. Enter guest name");
            System.out.println("3. View current input");
            System.out.println("4. Check slot availability");
            System.out.println("5. View pending booking requests");
            System.out.println("6. Approve a booking request");
            System.out.println("7. Decline a booking request");
            System.out.println("8. Verify event is happening today");
            System.out.println("9. Back");
            System.out.print("Choose an option: ");
            String choice = scanner.nextLine().trim();

            try {
                switch (choice) {
                    case "1":
                        readReservationNumber(scanner, staff);
                        break;
                    case "2":
                        readGuestName(scanner, staff);
                        break;
                    case "3":
                        System.out.println("Reservation number: " + staff.getReservationNumber());
                        System.out.println("Guest name: " + staff.getGuestName());
                        break;
                    case "4":
                        System.out.println(staff.checkSlotAvailability(
                                InputHelper.readDate(scanner), InputHelper.readTime(scanner)));
                        break;
                    case "5":
                        showPending(staff.viewPendingRequests(), requesters);
                        break;
                    case "6":
                        decideRequest(scanner, staff, requesters, true);
                        break;
                    case "7":
                        decideRequest(scanner, staff, requesters, false);
                        break;
                    case "8":
                        System.out.println(staff.verifyEventToday(
                                InputHelper.readDate(scanner), InputHelper.readTime(scanner)));
                        break;
                    case "9":
                        running = false;
                        break;
                    default:
                        System.out.println("Invalid choice. Please enter 1 to 9.");
                }
            } catch (IllegalArgumentException | IllegalStateException e) {
                System.out.println("Refused: " + e.getMessage());
            }
        }
    }

    private static void showPending(List<AvailabilityChecker.BookingRequest> pending,
                                    Map<AvailabilityChecker.BookingRequest, Customer> requesters) {
        if (pending.isEmpty()) {
            System.out.println("No pending requests.");
            return;
        }
        System.out.println("\n===== PENDING REQUESTS (" + pending.size() + ") =====");
        for (int i = 0; i < pending.size(); i++) {
            AvailabilityChecker.BookingRequest r = pending.get(i);
            Customer c = requesters.get(r);
            System.out.println((i + 1) + ". " + r.getDate() + " " + r.getSlot()
                    + (c == null ? "" : " | requested by " + c.getName()));
        }
    }

    private static void decideRequest(Scanner scanner, Staff staff,
                                      Map<AvailabilityChecker.BookingRequest, Customer> requesters,
                                      boolean approve) {
        List<AvailabilityChecker.BookingRequest> pending = staff.viewPendingRequests();
        if (pending.isEmpty()) {
            System.out.println("No pending requests.");
            return;
        }
        showPending(pending, requesters);

        int index;
        while (true) {
            System.out.print("Enter request number: ");
            try {
                index = Integer.parseInt(scanner.nextLine().trim()) - 1;
                if (index >= 0 && index < pending.size()) {
                    break;
                }
                System.out.println("Refused: Choose a number from 1 to " + pending.size() + ".\n");
            } catch (NumberFormatException e) {
                System.out.println("Refused: Request number must be a whole number.\n");
            }
        }

        AvailabilityChecker.BookingRequest request = pending.get(index);
        AvailabilityChecker.BookingRequest result;
        if (approve) {
            result = staff.approveBooking(request);
        } else {
            System.out.print("Reason for declining (optional): ");
            result = staff.declineBooking(request, scanner.nextLine());
        }
        System.out.println("Result: " + result);
    }

    // Standalone testing only: this has its own checker, so there are no customer requests here.
    // Use Main for the full flow with customers.
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        Staff staff = createFromInput(scanner);
        staff.assignAvailabilityChecker(new AvailabilityChecker());

        runMenu(scanner, staff, new LinkedHashMap<>());

        System.out.println("Goodbye!");
        scanner.close();
    }
}