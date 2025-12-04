import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

// waiters create new orders according to kitchen workload
public class KitchenStatus {
    private final AtomicLong totalQueueTime = new AtomicLong(0);

    private final AtomicInteger activeOrders = new AtomicInteger(0);

    private final int chefsCount;

    public KitchenStatus(int chefsCount) {
        this.chefsCount = chefsCount;
    }

    public void addOrderToQueue(int cookTimeSeconds) {
        totalQueueTime.addAndGet(cookTimeSeconds);
        activeOrders.incrementAndGet();
    }

    public void startCook(int cookTimeSeconds) {
        // decrease overall cooking queue time
        totalQueueTime.addAndGet(-cookTimeSeconds);
    }

    public void finishCook() {
        activeOrders.decrementAndGet();
    }

    public long getEstWait(int newDishCookTime) { // estimated time of queue
        long curQueueTime = totalQueueTime.get();
        long avgWaitPerChef = curQueueTime / Math.max(1, chefsCount);
        return avgWaitPerChef + newDishCookTime;
    }

    public long getCurrentQueueLoad() {
        return totalQueueTime.get();
    }

    public int getActiveOrdersCount() {
        return activeOrders.get();
    }

    public LoadLevel getLoadLevel() {
        int active = activeOrders.get();

        // kitchen is overloaded
        if (active > chefsCount * 2) {
            return LoadLevel.HIGH;
        }

        if (active > chefsCount) {
            return LoadLevel.MEDIUM;
        }

        return LoadLevel.LOW;
    }

    public enum LoadLevel {
        LOW,      // all meals
        MEDIUM,   // fast and mid-time meals
        HIGH      // only fast meals
    }
}