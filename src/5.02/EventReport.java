import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Scanner;

public class EventReport {
    private final String event;
    private int noShows;
    private int peakHours;
    private int averageStay;
    private final List<EntryRecord> records = new ArrayList<>();

    public EventReport(String event) {
        if (event == null || event.trim().isEmpty()) {
            throw new IllegalArgumentException("Event cannot be null or empty.");
        }
        this.event = event.trim();
        noShows = 0;
        peakHours = 0;
        averageStay = 0;
    }

    public String getEvent() {
        return event;
    }

    public int getNoShows() {
        return noShows;
    }

    public int getPeakHours() {
        return peakHours;
    }

    public int getAverageStay() {
        return averageStay;
    }

    // No-shows = guests never registered. Peak hour = hour with most time-ins.
    // Average stay = average whole minutes of guests who already exited.
    public void compile(GuestList guestList, Collection<EntryRecord> entryRecords) {
        if (guestList == null || entryRecords == null) {
            throw new IllegalArgumentException("Guest list and entry records are required.");
        }
        records.clear();
        records.addAll(entryRecords);

        int absent = 0;
        for (Guest g : guestList.getGuests()) {
            if (g.getStatus() == Status.NOT_REGISTERED) {
                absent++;
            }
        }

        int[] perHour = new int[24];
        long totalMinutes = 0;
        int finished = 0;
        for (EntryRecord r : records) {
            perHour[r.getTimeIn().getHour()]++;
            if (r.provideStayTime() >= 0) {
                totalMinutes += r.provideStayTime();
                finished++;
            }
        }
        int peak = 0;
        for (int h = 1; h < 24; h++) {
            if (perHour[h] > perHour[peak]) {
                peak = h;
            }
        }
        int average = (finished == 0) ? 0 : (int) (totalMinutes / finished);

        if (absent < 0) throw new IllegalStateException("No-shows cannot be negative.");
        if (peak < 0 || peak > 23) throw new IllegalStateException("Peak hour must be 0 to 23.");
        if (average < 0) throw new IllegalStateException("Average stay cannot be negative.");
        noShows = absent;
        peakHours = peak;
        averageStay = average;
    }

    // Searches the compiled entry records by any combination of name, date and event.
    public List<EntryRecord> search(String name, LocalDate date, String event) {
        boolean noName = (name == null || name.trim().isEmpty());
        boolean noEvent = (event == null || event.trim().isEmpty());

        if (noName && date == null && noEvent) {
            throw new IllegalArgumentException(
                "Enter at least a name, a date or an event to search.");
        }
        if (date != null && date.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Search date cannot be in the future.");
        }

        List<EntryRecord> found = new ArrayList<>();
        if (!noEvent && !this.event.equalsIgnoreCase(event.trim())) {
            return found;
        }
        for (EntryRecord r : records) {
            boolean nameOk = noName || r.getGuestName().equalsIgnoreCase(name.trim());
            boolean dateOk = date == null || r.getTimeIn().toLocalDate().equals(date);
            if (nameOk && dateOk) {
                found.add(r);
            }
        }
        return found;
    }

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        EventReport report = null;

        // Create the report first.
        while (report == null) {
            try {
                System.out.print("Enter event name: ");
                report = new EventReport(scanner.nextLine());
                System.out.println("Report created for: " + report.getEvent());
            } catch (IllegalArgumentException e) {
                System.out.println("Refused: " + e.getMessage() + "\n");
            }
        }

        boolean running = true;
        while (running) {
            System.out.println("\n===== EVENT REPORT MENU =====");
            System.out.println("1. View report values");
            System.out.println("2. Search (tests input validation)");
            System.out.println("3. Exit");
            System.out.print("Choose an option: ");
            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1":
                    System.out.println("Event: " + report.getEvent());
                    System.out.println("No-shows: " + report.getNoShows());
                    System.out.println("Peak hours: " + report.getPeakHours());
                    System.out.println("Average stay: " + report.getAverageStay());
                    break;

                case "2":
                    try {
                        System.out.print("Guest name (leave blank to skip): ");
                        String name = scanner.nextLine();

                        System.out.print("Date yyyy-MM-dd (leave blank to skip): ");
                        String dateText = scanner.nextLine().trim();
                        LocalDate date = dateText.isEmpty() ? null : LocalDate.parse(dateText);

                        System.out.print("Event (leave blank to skip): ");
                        String eventName = scanner.nextLine();

                        report.search(name, date, eventName);
                    } catch (java.time.format.DateTimeParseException e) {
                        System.out.println("Refused: Invalid date. Use yyyy-MM-dd.");
                    } catch (IllegalArgumentException e) {
                        System.out.println("Refused: " + e.getMessage());
                    } catch (UnsupportedOperationException e) {
                        System.out.println("Input accepted, but searching is not implemented yet.");
                    }
                    break;

                case "3":
                    running = false;
                    break;

                default:
                    System.out.println("Invalid choice. Please enter 1, 2, or 3.");
            }
        }

        System.out.println("Goodbye!");
        scanner.close();
    }
}