
import java.util.concurrent.*;

public class Restaurant {

    private final int waitersCount;
    private final int chefsCount;
    private final long operatingTime;
    private volatile long closingTime = Long.MAX_VALUE;

    private final BlockingQueue<Order> kitchenQueue = new LinkedBlockingQueue<>();
    private final ConcurrentMap<Long, BlockingQueue<Order>> orders = new ConcurrentHashMap<>();

    private final ExecutorService kitchen;
    private final ExecutorService waiters;

    public Restaurant(int waitersCount, int chefsCount, long operatingTime) {
        this.waitersCount = waitersCount;
        this.chefsCount = chefsCount;
        this.operatingTime = operatingTime;

        this.kitchen = Executors.newFixedThreadPool(chefsCount);
        this.waiters = Executors.newFixedThreadPool(waitersCount);
    }

    public void start() {
        this.closingTime = System.currentTimeMillis() + (operatingTime * 1000L);
        System.out.printf("Restaurant is open for %d seconds.%n", operatingTime);

        for (long i = 1; i <= chefsCount; i++) {
            kitchen.submit(new Chef(i, this));
        }
        for (long i = 1; i <= waitersCount; i++) {
            waiters.submit(new Waiter(i, this));
        }
    }

    public boolean canCookInTime(int cookTimeSeconds) {
        return System.currentTimeMillis() + (cookTimeSeconds * 1000L) <= closingTime;
    }

    public void awaitClosure() throws InterruptedException {
        long delay = closingTime - System.currentTimeMillis();
        if (delay > 0) {
            Thread.sleep(delay);
        }

        System.out.println("Closing the restaurant...");

        waiters.awaitTermination(10, TimeUnit.SECONDS);
        kitchen.awaitTermination(10, TimeUnit.SECONDS);

        System.out.println("Restaurant is closed.");
    }

    public BlockingQueue<Order> getKitchenQueue() {
        return kitchenQueue;
    }

    public ConcurrentMap<Long, BlockingQueue<Order>> getOrders() {
        return orders;
    }
}