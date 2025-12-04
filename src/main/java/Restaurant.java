
import java.util.concurrent.*;

public class Restaurant {

    private final BlockingQueue<Order> kitchenQueue = new LinkedBlockingQueue<>();
    private final ConcurrentMap<Long, BlockingQueue<Order>> orders = new ConcurrentHashMap<>();

    private final ExecutorService kitchen = Executors.newFixedThreadPool(3);
    private final ExecutorService waiters = Executors.newFixedThreadPool(5);

    public void start() {
        // run chefs (each chief = 1 thread)
        for (long i = 1; i <= 3; i++) {
            kitchen.submit(new Chef(i, this));
        }

        // run waiters (each waiter = 1 thread)
        for (long i = 1; i <= 5; i++) {
            waiters.submit(new Waiter(i, this));
        }
    }

    public void shutdown() throws InterruptedException {
        waiters.shutdownNow();
        kitchen.shutdownNow();

        waiters.awaitTermination(5, TimeUnit.SECONDS);
        kitchen.awaitTermination(5, TimeUnit.SECONDS);
    }

    public BlockingQueue<Order> getKitchenQueue() {
        return kitchenQueue;
    }

    public ConcurrentMap<Long, BlockingQueue<Order>> getOrders() {
        return orders;
    }
}