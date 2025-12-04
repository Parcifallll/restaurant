
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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
        while (!Thread.currentThread().isInterrupted()) {
            try {
                Order order = restaurant.getKitchenQueue().take();

                LOG.info("[Повар-{}] Готовит #{}: {} ({} сек)",
                        chefId, order.id(), order.dish(), order.cookTime());

                Thread.sleep(order.cookTime() * 1000L);

                LOG.info("[Повар-{}] Закончил #{}",
                        chefId, order.id());

                restaurant.getOrders().get(order.waiterId()).put(order);

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                LOG.info("[Повар-{}] Ушёл домой", chefId);
            }
        }
    }
}