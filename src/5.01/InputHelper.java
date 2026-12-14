import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.Scanner;

// Shared input prompts. Each one keeps asking ONLY for its own field until the input is valid.
final class InputHelper {

    private InputHelper() {
    }

    static LocalDate readDate(Scanner scanner) {
        while (true) {
            System.out.print("Enter date (yyyy-MM-dd): ");
            try {
                return LocalDate.parse(scanner.nextLine().trim());
            } catch (DateTimeParseException e) {
                System.out.println("Refused: Use the format yyyy-MM-dd (e.g. 2026-12-20).\n");
            }
        }
    }

    static LocalTime readTime(Scanner scanner) {
        while (true) {
            System.out.print("Enter time (HH:mm, 24-hour): ");
            try {
                return LocalTime.parse(scanner.nextLine().trim());
            } catch (DateTimeParseException e) {
                System.out.println("Refused: Use the format HH:mm (e.g. 14:30).\n");
            }
        }
    }
}