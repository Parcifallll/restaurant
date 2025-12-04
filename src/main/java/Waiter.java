import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Random;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

public class Waiter implements Runnable {

    private static final Logger LOG = LoggerFactory.getLogger(Waiter.class);

    private final long waiterId;
    private final Restaurant restaurant;
    private final Random rnd = new Random();
    private final CountDownLatch latch;

    public Waiter(long waiterId, Restaurant restaurant, CountDownLatch latch) {
        this.waiterId = waiterId;
        this.restaurant = restaurant;
        this.latch = latch;
    }

    @Override
    public void run() {
        LOG.info("[Waiter-{}] Started work", waiterId);

        try {
            while (restaurant.isAcceptingOrders() || !restaurant.getKitchenQueue().isEmpty()) {
                // Проверяем, можно ли принимать заказы
                if (!restaurant.isAcceptingOrders()) {
                    // Если прием заказов закрыт, проверяем, нет ли заказов на кухне
                    if (restaurant.getKitchenQueue().isEmpty()) {
                        break;
                    }
                    // Если есть заказы, продолжаем работать, но не принимаем новые
                    Thread.sleep(1000);
                    continue;
                }

                // Случайная задержка между заказами
                Thread.sleep(rnd.nextInt(2000) + 1000);

                // Пытаемся принять заказ
                Order order = createOrder();
                if (order == null) {
                    continue;
                }

                // Получаем очередь заказов для этого официанта
                BlockingQueue<Order> orders = restaurant.getOrders()
                        .computeIfAbsent(waiterId, k -> new LinkedBlockingQueue<>());

                // Отправляем заказ на кухню
                restaurant.getKitchenQueue().put(order);
                LOG.info("[Waiter-{}] Sent order #{} to kitchen (queue size: {})",
                        waiterId, order.id(), restaurant.getKitchenQueue().size());

                // Ждем, пока заказ будет приготовлен (с таймаутом)
                try {
                    Order ready = orders.poll(30, TimeUnit.SECONDS);
                    if (ready != null) {
                        LOG.info("[Waiter-{}] Served order #{} ({}) to the client",
                                waiterId, ready.id(), ready.dish());
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            LOG.info("[Waiter-{}] Finished work and going home", waiterId);
            latch.countDown();
        }
    }

    private Order createOrder() {
        if (!restaurant.isAcceptingOrders()) {
            return null;
        }

        Dish[] dishes = Dish.values();

        // Проверяем, успеем ли приготовить хотя бы одно блюдо
        boolean anyDishPossible = false;
        for (Dish dish : dishes) {
            if (restaurant.canCookInTime(dish.getCookTime())) {
                anyDishPossible = true;
                break;
            }
        }

        if (!anyDishPossible) {
            LOG.debug("[Waiter-{}] No dishes can be cooked in time", waiterId);
            return null;
        }

        // Выбираем случайное блюдо, которое успеем приготовить
        Dish chosen;
        int attempts = 0;
        do {
            chosen = dishes[rnd.nextInt(dishes.length)];
            attempts++;
            if (attempts > 10) {
                LOG.debug("[Waiter-{}] Could not find suitable dish after 10 attempts", waiterId);
                return null;
            }
        } while (!restaurant.canCookInTime(chosen.getCookTime()));

        String orderId = UUID.randomUUID().toString().substring(0, 8);

        LOG.info("[Waiter-{}] Took order #{}: {} ({} sec)",
                waiterId, orderId, chosen, chosen.getCookTime());

        return new Order(orderId, chosen.name(), chosen.getCookTime(), waiterId);
    }
}