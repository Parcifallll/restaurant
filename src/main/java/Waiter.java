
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

                LOG.info("[Официант-{}] Принял заказ #{}: {}", waiterId, order.id(), order.dish());

                BlockingQueue<Order> orders = restaurant.getOrders().computeIfAbsent(waiterId, k -> new LinkedBlockingQueue<>());

                restaurant.getKitchenQueue().put(order);
                LOG.info("[Официант-{}] Отправил заказ #{} на кухню (в очереди: {})",
                        waiterId, order.id(), restaurant.getKitchenQueue().size());

                Order ready = orders.take();
                LOG.info("[Официант-{}] Отнёс заказ #{} ({}) клиенту",
                        waiterId, ready.id(), ready.dish());

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                LOG.info("[Официант-{}] Ушёл домой", waiterId);
            }
        }
    }

    private Order createOrder() {
        String orderId = UUID.randomUUID().toString();
        Dish dish = Dish.values()[rnd.nextInt(Dish.values().length)];
        return new Order(orderId, dish.name(), dish.getCookTime(), waiterId);
    }
}