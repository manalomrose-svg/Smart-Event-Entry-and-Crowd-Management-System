import java.util.Comparator;
/** Higher guest priority is served first; ties retain FIFO order. */
public class PriorityQueuePolicy implements QueuePolicy {
    @Override public Comparator<QueuedGuest> ordering() {
        return Comparator.<QueuedGuest>comparingInt(q -> q.getGuest().getQueuePriority()).reversed()
                .thenComparingLong(QueuedGuest::getSequence);
    }
    @Override public String getPolicyName() { return "Priority then FIFO"; }
}
