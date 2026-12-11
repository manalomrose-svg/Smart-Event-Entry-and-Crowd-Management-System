import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Task 6.02: CSV persistence for completed event guest records. */
public class CsvDataStorage {
    private static final String HEADER = "event_date,event_time,event_type,customer_name,staff_id,staff_name,guest_name,guest_status,time_in,time_out";
    private final Path filePath;

    public CsvDataStorage() { this("event_data.csv"); }
    public CsvDataStorage(String fileName) { this.filePath = Paths.get(fileName); }

    /** Loads previously saved rows. A missing file means there is no history yet. */
    public List<String[]> loadRecords() throws IOException {
        if (!Files.exists(filePath)) return Collections.emptyList();
        List<String> lines = Files.readAllLines(filePath, StandardCharsets.UTF_8);
        if (lines.isEmpty()) return Collections.emptyList();
        if (!HEADER.equals(lines.get(0))) throw new IOException("CSV header is invalid or the file is damaged.");
        List<String[]> rows = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).trim().isEmpty()) continue;
            List<String> fields = parseLine(lines.get(i));
            if (fields.size() != 10) throw new IOException("Invalid CSV row at line " + (i + 1) + ".");
            rows.add(fields.toArray(new String[0]));
        }
        return rows;
    }

    /** Appends one row for every guest in the completed event. */
    public void saveEvent(Event event, Customer customer, Staff staff, GuestList guestList,
                          List<EntryRecord> entryRecords) throws IOException {
        if (event == null || customer == null || staff == null || guestList == null)
            throw new IllegalArgumentException("Event, customer, staff, and guest list are required.");
        boolean newFile = !Files.exists(filePath) || Files.size(filePath) == 0;
        List<String> lines = new ArrayList<>();
        if (newFile) lines.add(HEADER);
        for (Guest guest : guestList.getGuests()) {
            EntryRecord match = null;
            for (EntryRecord record : entryRecords) {
                if (record.getGuestName().equalsIgnoreCase(guest.getName())) { match = record; break; }
            }
            lines.add(join(event.getDate().toString(), event.getTime().toString(), event.getEventType(),
                    customer.getName(), staff.getStaffID(), staff.getName(), guest.getName(),
                    guest.getStatus().toString(), match == null ? "" : match.getTimeIn().toString(),
                    match == null || match.getTimeOut() == null ? "" : match.getTimeOut().toString()));
        }
        Files.write(filePath, lines, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    public Path getFilePath() { return filePath; }

    private static String join(String... values) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) result.append(',');
            String value = values[i] == null ? "" : values[i];
            result.append('"').append(value.replace("\"", "\"\"")).append('"');
        }
        return result.toString();
    }

    // Handles commas and escaped quotes inside quoted CSV fields.
    private static List<String> parseLine(String line) throws IOException {
        List<String> values = new ArrayList<>();
        StringBuilder value = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    value.append('"'); i++;
                } else quoted = !quoted;
            } else if (c == ',' && !quoted) {
                values.add(value.toString()); value.setLength(0);
            } else value.append(c);
        }
        if (quoted) throw new IOException("Unclosed quoted field in CSV row.");
        values.add(value.toString());
        return values;
    }
}
