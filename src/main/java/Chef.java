import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class Chef implements Runnable {

    private static final Logger LOG = LoggerFactory.getLogger(Chef.class);

    private final long chefId;
    private final Restaurant restaurant;
    private final CountDownLatch latch;

    public Chef(long chefId, Restaurant restaurant, CountDownLatch latch) {
        this.chefId = chefId;
        this.restaurant = restaurant;
        this.latch = latch;
    }

    @Override
    public void run() {
        LOG.info("[Chef-{}] Started work", chefId);

        try {
            while (restaurant.isOpen() || !restaurant.getKitchenQueue().isEmpty()) {
                // Проверяем, есть ли еще заказы
                if (!restaurant.isOpen() && restaurant.getKitchenQueue().isEmpty()) {
                    break;
                }

                // Берем заказ из очереди с таймаутом
                Order order = restaurant.getKitchenQueue().poll(1, TimeUnit.SECONDS);

                if (order == null) {
                    continue;
                }

                LOG.info("[Chef-{}] Cooking #{}: {} ({} sec)",
                        chefId, order.id(), order.dish(), order.cookTime());

                // Готовим заказ
                Thread.sleep(order.cookTime() * 1000L);

                LOG.info("[Chef-{}] Finished #{}: {}",
                        chefId, order.id(), order.dish());

                // Помещаем готовый заказ в очередь официанта
                BlockingQueue<Order> waiterQueue = restaurant.getOrders().get(order.waiterId());
                if (waiterQueue != null) {
                    waiterQueue.put(order);
                } else {
                    LOG.warn("[Chef-{}] No waiter queue for waiter {}", chefId, order.waiterId());
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            LOG.info("[Chef-{}] Finished work and going home", chefId);
            latch.countDown();
        }
    }
}