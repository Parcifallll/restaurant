import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class Restaurant {

    private final int waitersCount;
    private final int chefsCount;
    private final long operatingTime;
    private volatile long closingTime;
    private volatile long ordersClosingTime;
    private final AtomicBoolean acceptingOrders = new AtomicBoolean(true);
    private final BlockingQueue<Order> kitchenQueue = new LinkedBlockingQueue<>();
    private final ConcurrentMap<Long, BlockingQueue<Order>> orders = new ConcurrentHashMap<>();
    private final ExecutorService kitchen;
    private final ExecutorService waiters;
    private final CountDownLatch waitersLatch;
    private final CountDownLatch chefsLatch;

    public Restaurant(int waitersCount, int chefsCount, long operatingTime) {
        this.waitersCount = waitersCount;
        this.chefsCount = chefsCount;
        this.operatingTime = operatingTime;
        this.kitchen = Executors.newFixedThreadPool(chefsCount);
        this.waiters = Executors.newFixedThreadPool(waitersCount);
        this.waitersLatch = new CountDownLatch(waitersCount);
        this.chefsLatch = new CountDownLatch(chefsCount);
    }

    public void start() {
        long totalTimeMs = operatingTime * 1000L;
        long maxCookTimeMs = Dish.getMaxCookTime() * 1000L;
        long overtimeBufferMs = totalTimeMs / 20; // 5%

        // Рассчитываем, когда прекратить прием заказов
        long stopAcceptingDelayMs = totalTimeMs - maxCookTimeMs - overtimeBufferMs;
        if (stopAcceptingDelayMs < maxCookTimeMs / 2) {
            stopAcceptingDelayMs = Math.max(maxCookTimeMs / 2, 1000);
        }

        this.closingTime = System.currentTimeMillis() + totalTimeMs;
        this.ordersClosingTime = System.currentTimeMillis() + stopAcceptingDelayMs;

        System.out.printf("Restaurant is open for %d seconds (max 5%% overtime allowed).%n", operatingTime);
        System.out.printf("Will accept orders for %.1f seconds.%n", stopAcceptingDelayMs / 1000.0);

        for (long i = 1; i <= chefsCount; i++) {
            kitchen.submit(new Chef(i, this, chefsLatch));
        }
        for (long i = 1; i <= waitersCount; i++) {
            waiters.submit(new Waiter(i, this, waitersLatch));
        }
    }

    public boolean canCookInTime(int cookTimeSeconds) {
        long finishTime = System.currentTimeMillis() + (cookTimeSeconds * 1000L);
        return finishTime <= closingTime;
    }

    public void awaitClosure() throws InterruptedException {
        // Ждем до времени прекращения приема заказов
        long delayToStopAccepting = ordersClosingTime - System.currentTimeMillis();
        if (delayToStopAccepting > 0) {
            Thread.sleep(delayToStopAccepting);
        }

        // Прекращаем прием заказов
        acceptingOrders.set(false);
        System.out.println("\n=== KITCHEN CLOSED - NO NEW ORDERS ===\n");

        // Ждем, пока все официанты закончат работу
        System.out.println("Waiting for waiters to finish...");
        waitersLatch.await(10, TimeUnit.SECONDS);

        // Ждем до полного закрытия ресторана
        long delayToClose = closingTime - System.currentTimeMillis();
        if (delayToClose > 0) {
            Thread.sleep(delayToClose);
        }

        System.out.println("\n=== RESTAURANT CLOSING - FINISHING ORDERS ===\n");

        // Прекращаем прием новых заданий на кухню
        kitchen.shutdown();

        // Ждем, пока все повара закончат работу
        System.out.println("Waiting for chefs to finish cooking...");
        chefsLatch.await(30, TimeUnit.SECONDS);

        // Прекращаем работу официантов
        waiters.shutdown();

        // Ожидаем завершения всех потоков
        if (!kitchen.awaitTermination(10, TimeUnit.SECONDS)) {
            kitchen.shutdownNow();
        }
        if (!waiters.awaitTermination(5, TimeUnit.SECONDS)) {
            waiters.shutdownNow();
        }

        System.out.println("\n=== RESTAURANT CLOSED - ALL ORDERS COMPLETED ===\n");

        // Статистика
        System.out.println("Statistics:");
        System.out.println("Total orders in queue at closing: " + kitchenQueue.size());
        int unservedOrders = 0;
        for (BlockingQueue<Order> queue : orders.values()) {
            unservedOrders += queue.size();
        }
        System.out.println("Unserved orders: " + unservedOrders);
    }

    public boolean isAcceptingOrders() {
        return acceptingOrders.get() && System.currentTimeMillis() < ordersClosingTime;
    }

    public boolean isOpen() {
        return System.currentTimeMillis() < closingTime;
    }

    public BlockingQueue<Order> getKitchenQueue() {
        return kitchenQueue;
    }

    public ConcurrentMap<Long, BlockingQueue<Order>> getOrders() {
        return orders;
    }
}