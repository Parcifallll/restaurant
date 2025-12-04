import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.TimeUnit;

public class Chef implements Runnable {
    private static final Logger LOG = LoggerFactory.getLogger(Chef.class);
    private final long chefId;
    private final Restaurant restaurant;

    public Chef(long chefId, Restaurant restaurant) {
        this.chefId = chefId;
        this.restaurant = restaurant;
    }

    @Override
    public void run() {
        try {
            while (restaurant.isOpen() || !restaurant.getKitchenQueue().isEmpty()) {
                Order order = restaurant.getKitchenQueue().poll(1, TimeUnit.SECONDS);

                if (order == null) {
                    if (!restaurant.isOpen() && restaurant.getKitchenQueue().isEmpty()) {
                        break;
                    }
                    continue;
                }

                restaurant.getKitchenStatus().startCook(order.cookTime());

                LOG.info("[Chef-{}] Cooking #{}: {} ({} sec) | Queue: {}, Active: {}",
                        chefId, order.id(), order.dish(), order.cookTime(),
                        restaurant.getKitchenStatus().getCurrentQueueLoad(),
                        restaurant.getKitchenStatus().getActiveOrdersCount());

                // cooking
                Thread.sleep(order.cookTime() * 1000L);

                LOG.info("[Chef-{}] Finished #{} ({})",
                        chefId, order.id(), order.dish());

                // order is prepared
                restaurant.getKitchenStatus().finishCook();

                // for waiter
                restaurant.getOrders().get(order.waiterId()).put(order);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        LOG.info("[Chef-{}] Finished work", chefId);
    }
}