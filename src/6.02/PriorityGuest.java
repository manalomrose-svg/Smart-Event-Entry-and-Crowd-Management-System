/** Guest subtype that overrides queue priority for priority-entry handling. */
public class PriorityGuest extends Guest {
    public PriorityGuest(String name) { super(name); }
    @Override public String getParticipantType() { return "Priority guest"; }
    @Override public int getQueuePriority() { return 10; }
}
