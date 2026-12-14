import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

public class Customer extends EventParticipant {
    private static final int MAX_AGE = 150;

    private final String address;
    private final int age;
    private final String contactNumber;

    public Customer(String name, String address, int age, String contactNumber) {
        super(name);
        this.address = validateAddress(address);
        this.age = validateAge(age);
        this.contactNumber = validateContactNumber(contactNumber);
    }

    // ---------- Field validation (used by the constructor AND the input prompts) ----------

    static String validateAddress(String address) {
        if (address == null || address.trim().isEmpty()) {
            throw new IllegalArgumentException("Address cannot be null or empty.");
        }
        return address.trim();
    }

    static int validateAge(int age) {
        if (age < 0) {
            throw new IllegalArgumentException("Age cannot be negative.");
        }
        if (age == 0) {
            throw new IllegalArgumentException("Age must be greater than zero.");
        }
        if (age > MAX_AGE) {
            throw new IllegalArgumentException("Age cannot be greater than " + MAX_AGE + ".");
        }
        return age;
    }

    static String validateContactNumber(String contactNumber) {
        if (contactNumber == null || contactNumber.trim().isEmpty()) {
            throw new IllegalArgumentException("Contact number cannot be null or empty.");
        }
        String normalized = contactNumber.trim();
        if (!normalized.matches("09[0-9]{9}")) {
            throw new IllegalArgumentException(
                "Invalid contact number. It must be exactly 11 digits, starting with 09.");
        }
        return normalized;
    }

    public String getAddress() {
        return address;
    }

    public int getAge() {
        return age;
    }

    public String getContactNumber() {
        return contactNumber;
    }

    @Override
    public String getParticipantType() { return "Customer"; }

    public String provideCustomerDetails() {
        return getName() + " | " + address + " | " + age + " | " + contactNumber;
    }

    // ---------- Input prompts: each field retries on its own ----------

    private static String readName(Scanner scanner) {
        while (true) {
            System.out.print("Enter first and last name: ");
            String name = scanner.nextLine();
            try {
                return EventParticipant.validateName(name);
            } catch (IllegalArgumentException e) {
                System.out.println("Refused: " + e.getMessage() + "\n");
            }
        }
    }

    private static String readAddress(Scanner scanner) {
        while (true) {
            System.out.print("Enter address: ");
            try {
                return validateAddress(scanner.nextLine());
            } catch (IllegalArgumentException e) {
                System.out.println("Refused: " + e.getMessage() + "\n");
            }
        }
    }

    private static int readAge(Scanner scanner) {
        while (true) {
            System.out.print("Enter age: ");
            try {
                return validateAge(Integer.parseInt(scanner.nextLine().trim()));
            } catch (NumberFormatException e) {
                System.out.println("Refused: Age must be a whole number.\n");
            } catch (IllegalArgumentException e) {
                System.out.println("Refused: " + e.getMessage() + "\n");
            }
        }
    }

    private static String readContactNumber(Scanner scanner) {
        while (true) {
            System.out.print("Enter contact number (11 digits, starting with 09): ");
            try {
                return validateContactNumber(scanner.nextLine());
            } catch (IllegalArgumentException e) {
                System.out.println("Refused: " + e.getMessage() + "\n");
            }
        }
    }

    static Customer createFromInput(Scanner scanner) {
        String name = readName(scanner);
        String address = readAddress(scanner);
        int age = readAge(scanner);
        String contactNumber = readContactNumber(scanner);
        return new Customer(name, address, age, contactNumber);
    }

    // ---------- Customer menu (shared by Customer.main and Main) ----------

    static void runMenu(Scanner scanner, AvailabilityChecker checker, List<Customer> customers,
                        Map<AvailabilityChecker.BookingRequest, Customer> requesters) {
        boolean running = true;

        while (running) {
            System.out.println("\n===== CUSTOMER MENU =====");
            System.out.println("1. Add a customer");
            System.out.println("2. Check slot availability");
            System.out.println("3. Request a booking (must be at least "
                    + AvailabilityChecker.MIN_DAYS_BEFORE + " days before the event)");
            System.out.println("4. View booking requests and their status");
            System.out.println("5. Back");
            System.out.print("Choose an option: ");
            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1":
                    Customer customer = createFromInput(scanner);
                    customers.add(customer);
                    System.out.println("\nCustomer accepted:");
                    System.out.println(customer.provideCustomerDetails());
                    break;
                case "2":
                    checkAvailability(scanner, checker);
                    break;
                case "3":
                    requestBooking(scanner, customers, checker, requesters);
                    break;
                case "4":
                    viewRequests(requesters);
                    break;
                case "5":
                    running = false;
                    break;
                default:
                    System.out.println("Invalid choice. Please enter 1 to 5.");
            }
        }
    }

    private static void checkAvailability(Scanner scanner, AvailabilityChecker checker) {
        LocalDate date = InputHelper.readDate(scanner);
        LocalTime time = InputHelper.readTime(scanner);
        try {
            System.out.println(checker.getAvailabilityStatus(date, time));
        } catch (IllegalArgumentException e) {
            System.out.println("Refused: " + e.getMessage());
        }
    }

    private static void requestBooking(Scanner scanner, List<Customer> customers,
                                       AvailabilityChecker checker,
                                       Map<AvailabilityChecker.BookingRequest, Customer> requesters) {
        Customer customer = pickCustomer(scanner, customers);
        if (customer == null) {
            return;
        }
        LocalDate date = InputHelper.readDate(scanner);
        LocalTime time = InputHelper.readTime(scanner);

        try {
            AvailabilityChecker.BookingRequest request = checker.requestBooking(date, time);
            requesters.put(request, customer);
            System.out.println("\nRequest by " + customer.getName() + ": " + request);
            if (request.getStatus() == AvailabilityChecker.BookingStatus.PENDING) {
                System.out.println("Waiting for staff approval.");
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.out.println("Refused: " + e.getMessage());
        }
    }

    private static void viewRequests(Map<AvailabilityChecker.BookingRequest, Customer> requesters) {
        if (requesters.isEmpty()) {
            System.out.println("No booking requests yet.");
            return;
        }
        System.out.println("\n===== BOOKING REQUESTS (" + requesters.size() + ") =====");
        for (Map.Entry<AvailabilityChecker.BookingRequest, Customer> entry : requesters.entrySet()) {
            System.out.println(entry.getValue().getName() + " -> " + entry.getKey());
        }
    }

    private static Customer pickCustomer(Scanner scanner, List<Customer> customers) {
        if (customers.isEmpty()) {
            System.out.println("Add a customer first (option 1).");
            return null;
        }
        System.out.println("\nSelect customer:");
        for (int i = 0; i < customers.size(); i++) {
            System.out.println((i + 1) + ". " + customers.get(i).getName());
        }

        while (true) {
            System.out.print("Enter customer number: ");
            try {
                int index = Integer.parseInt(scanner.nextLine().trim()) - 1;
                if (index >= 0 && index < customers.size()) {
                    return customers.get(index);
                }
                System.out.println("Refused: Choose a number from 1 to " + customers.size() + ".\n");
            } catch (NumberFormatException e) {
                System.out.println("Refused: Customer number must be a whole number.\n");
            }
        }
    }

    // Standalone testing only: this has its own checker, so nobody can approve requests here.
    // Use Main for the full flow with staff.
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        List<Customer> customers = new ArrayList<>();
        Map<AvailabilityChecker.BookingRequest, Customer> requesters = new LinkedHashMap<>();

        runMenu(scanner, new AvailabilityChecker(), customers, requesters);

        System.out.println("\n===== CUSTOMERS ADDED (" + customers.size() + ") =====");
        for (Customer c : customers) {
            System.out.println(c.provideCustomerDetails());
        }
        System.out.println("Goodbye!");
        scanner.close();
    }
}