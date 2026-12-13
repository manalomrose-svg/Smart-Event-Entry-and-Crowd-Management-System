/**
 * Shared abstract parent for the people who interact with the event system.
 * Subclasses supply their own participant type through polymorphism.
 */
public abstract class EventParticipant {
    private final String name;

    protected EventParticipant(String name) {
        this.name = validateName(name);
    }

    public static String validateName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Name cannot be null or empty.");
        }

        String normalized = name.trim().replaceAll("\\s+", " ");
        String[] words = normalized.split(" ");
        if (words.length < 2) {
            throw new IllegalArgumentException(
                    "Name must include both a first name and a last name.");
        }
        if (!normalized.matches("(?u)[\\p{L}][\\p{L}'\\-.]*(?: [\\p{L}][\\p{L}'\\-.]*)+")) {
            throw new IllegalArgumentException(
                    "Name must contain letters only, using a first name and last name.");
        }
        for (String word : words) {
            String lettersOnly = word.replaceAll("[^\\p{L}]", "");
            if (lettersOnly.length() < 2) {
                throw new IllegalArgumentException(
                        "Name must include a complete first name and last name.");
            }
        }
        return normalized;
    }

    public final String getName() {
        return name;
    }

    public abstract String getParticipantType();

    /** Higher values are served earlier if an entry queue is used. */
    public int getQueuePriority() {
        return 0;
    }

    public String describeParticipant() {
        return getParticipantType() + ": " + getName();
    }
}
