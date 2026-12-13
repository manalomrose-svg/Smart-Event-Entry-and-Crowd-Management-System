import java.util.Comparator;
public interface QueuePolicy {
    Comparator<QueuedGuest> ordering();
    String getPolicyName();
}
