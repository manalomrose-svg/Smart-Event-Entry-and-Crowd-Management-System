import java.util.Comparator;
/** First guest added is the first guest served. */
public class FifoQueuePolicy implements QueuePolicy {
    @Override public Comparator<QueuedGuest> ordering() {
        return Comparator.comparingLong(QueuedGuest::getSequence);
    }
    @Override public String getPolicyName() { return "First in, first out"; }
}
