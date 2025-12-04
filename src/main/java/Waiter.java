
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Random;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

public class Waiter implements Runnable {

    private static final Logger LOG = LoggerFactory.getLogger(Waiter.class);

    private final long waiterId;
    private final Restaurant restaurant;
    private final Random rnd = new Random();

    public Waiter(long waiterId, Restaurant restaurant) {
        this.waiterId = waiterId;
        this.restaurant = restaurant;
    }

    @Override
    public void run() {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                Thread.sleep(rnd.nextLong(3000, 8000)); // client making an order
                Order order = createOrder();

                BlockingQueue<Order> orders = restaurant.getOrders().computeIfAbsent(waiterId, k -> new LinkedBlockingQueue<>());

                restaurant.getKitchenQueue().put(order);
                LOG.info("[Waiter-{}] Sent order #{} to kitchen (в очереди: {})",
                        waiterId, order.id(), restaurant.getKitchenQueue().size());

                Order ready = orders.take();
                LOG.info("[Waiter-{}] Serve order #{} ({}) to the client",
                        waiterId, ready.id(), ready.dish());

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                LOG.info("[Waiter-{}] Went home.", waiterId);
            }
        }
    }

    private Order createOrder() {
        Dish[] dishes = Dish.values();
        Dish chosen;

        // randomly choose available dishes that can be cooked before
        do {
            chosen = dishes[rnd.nextInt(dishes.length)];
        } while (!restaurant.canCookInTime(chosen.getCookTime()));

        String orderId = UUID.randomUUID().toString();

        LOG.info("[Официант-{}] Принял заказ #{}: {} ({} сек)",
                waiterId, orderId, chosen, chosen.getCookTime());

        return new Order(orderId, chosen.name(), chosen.getCookTime(), waiterId);
    }
}