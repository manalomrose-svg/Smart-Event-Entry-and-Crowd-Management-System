/**
 * Shared abstract parent for the people who interact with the event system.
 * Subclasses supply their own participant type through polymorphism.
 */
public abstract class EventParticipant {
    private final String name;

    protected EventParticipant(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Name cannot be null or empty.");
        }
        this.name = name.trim();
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
