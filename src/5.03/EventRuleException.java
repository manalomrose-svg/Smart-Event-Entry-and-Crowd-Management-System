/** Meaningful exception for a rejected event-domain rule. */
public class EventRuleException extends IllegalArgumentException {
    private static final long serialVersionUID = 1L;
    public EventRuleException(String message) { super(message); }
}
