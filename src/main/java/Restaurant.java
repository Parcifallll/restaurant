import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class Restaurant {
    private final int waitersCount;
    private final int chefsCount;
    private final long operatingTime;

    private volatile long closingTime;

    private final BlockingQueue<Order> kitchenQueue = new LinkedBlockingQueue<>();

    // for waiters (prepared dishes)
    private final ConcurrentMap<Long, BlockingQueue<Order>> orders = new ConcurrentHashMap<>();

    private final KitchenStatus kitchenStatus;

    private final ExecutorService kitchen;
    private final ExecutorService waiters;

    private volatile boolean isOpen = true;
    private final AtomicInteger pendingOrders = new AtomicInteger(0);

    private volatile long lastOrderCompTime = 0; // last order cooked

    public Restaurant(int waitersCount, int chefsCount, long operatingTime) {
        this.waitersCount = waitersCount;
        this.chefsCount = chefsCount;
        this.operatingTime = operatingTime;

        this.kitchenStatus = new KitchenStatus(chefsCount);

        this.kitchen = Executors.newFixedThreadPool(chefsCount);
        this.waiters = Executors.newFixedThreadPool(waitersCount);
    }

    public void start() {
        long now = System.currentTimeMillis();
        this.closingTime = now + (operatingTime * 1000);

        System.out.println("Restaurant is open for " + operatingTime + " seconds");
        System.out.println("Closing time: " + closingTime);
        System.out.println("Waiters: " + waitersCount + " | Chefs: " + chefsCount);
        System.out.println();

        for (long i = 1; i <= chefsCount; i++) {
            kitchen.submit(new Chef(i, this));
        }
        for (long i = 1; i <= waitersCount; i++) {
            waiters.submit(new Waiter(i, this));
        }
    }

    public void awaitClosure() throws InterruptedException {
        long delayToClose = closingTime - System.currentTimeMillis();
        if (delayToClose > 0) {
            Thread.sleep(delayToClose);
        }

        System.out.println("\n--- RESTAURANT CLOSED FOR NEW CUSTOMERS ---");
        System.out.println("Time: " + System.currentTimeMillis());
        System.out.println("Pending orders: " + pendingOrders.get());
        System.out.println("Kitchen queue: " + kitchenQueue.size());

        isOpen = false;

        waitForOrderCompletion();

        waiters.shutdown();
        kitchen.shutdown();

        if (!waiters.awaitTermination(10, TimeUnit.SECONDS)) {
            waiters.shutdownNow();
        }
        if (!kitchen.awaitTermination(30, TimeUnit.SECONDS)) {
            kitchen.shutdownNow();
        }

        System.out.println("\n---  ALL ORDERS COMPLETED ---");
        System.out.println("Final pending orders: " + pendingOrders.get());
        System.out.println("Final kitchen queue size: " + kitchenQueue.size());
        System.out.println("Kitchen status - Queue load: " + kitchenStatus.getCurrentQueueLoad() +
                " sec, Active: " + kitchenStatus.getActiveOrdersCount());

        long overtimeMillis = Math.max(0, lastOrderCompTime - closingTime);
        long overtimeSeconds = overtimeMillis / 1000;

        System.out.println("\n ---OVERTIME REPORT---");
        System.out.println("Scheduled closing time: " + closingTime);
        System.out.println("Last order completed at: " + lastOrderCompTime);

        if (overtimeSeconds > 0) {
            System.out.println("Restaurant worked OVERTIME: " + overtimeSeconds + " seconds");
        } else {
            System.out.println("Restaurant closed ON TIME (no overtime)");
        }
    }

    private void waitForOrderCompletion() {
        int checks = 0;
        while ((pendingOrders.get() > 0 || !kitchenQueue.isEmpty()) && checks < 60) {
            try {
                checks++;
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    public boolean isAcceptingOrders() {
        return isOpen && System.currentTimeMillis() < closingTime;
    }

    public boolean isOpen() {
        return isOpen;
    }

    public long getClosingTime() {
        return closingTime;
    }

    public KitchenStatus getKitchenStatus() {
        return kitchenStatus;
    }

    public void incrementPendingOrders() {
        pendingOrders.incrementAndGet();
    }

    public void decrementPendingOrders() {
        pendingOrders.decrementAndGet();
        lastOrderCompTime = System.currentTimeMillis();
    }

    public BlockingQueue<Order> getKitchenQueue() {
        return kitchenQueue;
    }

    public ConcurrentMap<Long, BlockingQueue<Order>> getOrders() {
        return orders;
    }
}