/** Application entry point. Task 6.02 loads saved CSV history before the menu starts. */
public class Main {
    public static void main(String[] args) {
        SmartEventApp app = new SmartEventApp();
        try {
            java.util.List<String[]> saved = app.getCsvDataStorage().loadRecords();
            System.out.println("CSV history loaded: " + saved.size() + " guest record(s).");
            if (!saved.isEmpty()) {
                System.out.println("Previous saved event records:");
                for (String[] row : saved) {
                    System.out.println("- " + row[0] + " " + row[1] + " | " + row[2]
                            + " | Guest: " + row[6] + " | Status: " + row[7]);
                }
            }
        } catch (java.io.IOException e) {
            System.out.println("Warning: saved CSV data could not be loaded: " + e.getMessage());
            System.out.println("The application will continue without loading saved history.");
        }
        new ConsoleMenu(app).run();
    }
}
