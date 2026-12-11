import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

// Per class diagram: name, date, time, recordDeniedAttempt(), provideDeniedEntryList().
public class DeniedEntry {
    private final String name;
    private final LocalDate date;
    private final LocalTime time;
    private int attempts;

    public DeniedEntry(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Guest name cannot be null or empty.");
        }
        this.name = name.trim();
        this.date = LocalDate.now();
        this.time = LocalTime.now().withNano(0);
        this.attempts = 0;
    }

    public String getName() {
        return name;
    }

    public LocalDate getDate() {
        return date;
    }

    public LocalTime getTime() {
        return time;
    }

    public int getAttempts() {
        return attempts;
    }

    public void recordDeniedAttempt() {
        attempts++;
    }

    // Formats the denied entries as a numbered list for display.
    public static String provideDeniedEntryList(List<DeniedEntry> entries) {
        if (entries == null || entries.isEmpty()) {
            return "No denied entries.";
        }
        StringBuilder sb = new StringBuilder("Denied entry list (" + entries.size() + "):");
        int number = 1;
        for (DeniedEntry e : entries) {
            sb.append("\n  ").append(number++).append(". ").append(e.name)
              .append(" | ").append(e.date).append(" ").append(e.time)
              .append(" | attempts: ").append(e.attempts);
        }
        return sb.toString();
    }
}
