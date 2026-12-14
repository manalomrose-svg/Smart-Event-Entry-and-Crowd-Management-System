import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

public class EntryQueue {
    private final PriorityQueue<QueuedGuest> queue;
    private long nextSequence = 0;
    public EntryQueue(QueuePolicy policy) {
        if (policy == null) throw new IllegalArgumentException("Queue policy cannot be null.");
        Comparator<QueuedGuest> comparator = policy.ordering();
        queue = new PriorityQueue<>(comparator);
    }
    public void enqueue(Guest guest) {
        for (QueuedGuest item : queue) {
            if (item.getGuest() == guest) return;
        }
        queue.add(new QueuedGuest(guest, nextSequence++));
    }
    public Guest dequeue() {
        QueuedGuest item = queue.poll();
        return item == null ? null : item.getGuest();
    }
    public int size() { return queue.size(); }
    public boolean isEmpty() { return queue.isEmpty(); }
    public List<String> getQueuedGuestNames() {
        List<QueuedGuest> copy = new ArrayList<>(queue);
        copy.sort(queue.comparator());
        List<String> names = new ArrayList<>();
        for (QueuedGuest item : copy) names.add(item.getGuest().getName());
        return names;
    }
}
