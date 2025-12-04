import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Random;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

public class Waiter implements Runnable {
    private static final Logger LOG = LoggerFactory.getLogger(Waiter.class);

    // before restaurant closes (decrease predicted overtime)
    private static final int TIME_BUFFER_SECONDS = 5;

    private final long waiterId;
    private final Restaurant restaurant;
    private final Random rnd = new Random();

    public Waiter(long waiterId, Restaurant restaurant) {
        this.waiterId = waiterId;
        this.restaurant = restaurant;
    }

    @Override
    public void run() {
        BlockingQueue<Order> myOrders = restaurant.getOrders()
                .computeIfAbsent(waiterId, k -> new LinkedBlockingQueue<>());

        try {
            while (restaurant.isOpen()) {
                if (restaurant.isAcceptingOrders()) {
                    Thread.sleep(rnd.nextInt(1000) + 500); // client making order
                    
                    Order order = takeSmartOrder();

                    if (order != null) {
                        restaurant.getKitchenQueue().put(order);
                        restaurant.incrementPendingOrders();

                        LOG.info("[Waiter-{}] Sent order #{} ({}) to kitchen | Queue load: {} sec, Active: {}",
                                waiterId, order.id(), order.dish(),
                                restaurant.getKitchenStatus().getCurrentQueueLoad(),
                                restaurant.getKitchenStatus().getActiveOrdersCount());
                    } else {
                        LOG.debug("[Waiter-{}] Declined order - kitchen overloaded or closing soon", waiterId);
                    }
                }
                
                // check prepared orders
                Order readyOrder = myOrders.poll(300, TimeUnit.MILLISECONDS);
                if (readyOrder != null) {
                    // serving a dish to client
                    Thread.sleep(100);
                    LOG.info("[Waiter-{}] Served order #{} ({}) to the client",
                            waiterId, readyOrder.id(), readyOrder.dish());
                    restaurant.decrementPendingOrders();
                }
            }

            deliverRemainingOrders(myOrders);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        LOG.info("[Waiter-{}] Finished work", waiterId);
    }

    private Order takeSmartOrder() {
        if (!restaurant.isAcceptingOrders()) {
            return null;
        }

        KitchenStatus kitchenStatus = restaurant.getKitchenStatus();
        
        long timeUntilClosing = (restaurant.getClosingTime() - System.currentTimeMillis()) / 1000;
        
        KitchenStatus.LoadLevel loadLevel = kitchenStatus.getLoadLevel();

        LOG.debug("[Waiter-{}] Kitchen load: {}, Time until close: {} sec",
                waiterId, loadLevel, timeUntilClosing);
        
        // smart selection for dish according to its preparing time
        Dish selectedDish = selectDish(loadLevel, timeUntilClosing, kitchenStatus);

        if (selectedDish == null) {
            LOG.debug("[Waiter-{}] No suitable dishes available", waiterId);
            return null;
        }

        // check if dish can be cooked in time without overtime for restaurant
        long estTime = kitchenStatus.getEstWait(selectedDish.getCookTime());
        long finishTime = System.currentTimeMillis() / 1000 + estTime;
        long closingTime = restaurant.getClosingTime() / 1000;

        if (finishTime > closingTime - TIME_BUFFER_SECONDS) {
            LOG.debug("[Waiter-{}] Cannot cook {} in time (need {} sec, have {} sec)",
                    waiterId, selectedDish, estTime, timeUntilClosing);
            return null;
        }

        // create order
        String orderId = UUID.randomUUID().toString().substring(0, 8);
        
        kitchenStatus.addOrderToQueue(selectedDish.getCookTime());

        LOG.info("[Waiter-{}] Took order #{}: {} ({} sec) | Est. wait: {} sec",
                waiterId, orderId, selectedDish, selectedDish.getCookTime(), estTime);

        return new Order(orderId, selectedDish.name(), selectedDish.getCookTime(), waiterId);
    }
    
    private Dish selectDish(KitchenStatus.LoadLevel loadLevel,
                                        long timeUntilClosing,
                                        KitchenStatus kitchenStatus) {

        Dish[] allDishes = Dish.values();
        Dish[] candidates;

        switch (loadLevel) {
            case HIGH:
                candidates = filterDishesByMaxTime(allDishes, 7);
                LOG.debug("[Waiter-{}] HIGH load - offering only fast", waiterId);
                break;

            case MEDIUM:
                candidates = filterDishesByMaxTime(allDishes, 12);
                LOG.debug("[Waiter-{}] mid load - offering fast and mid dishes", waiterId);
                break;

            case LOW:
            default:
                candidates = allDishes;
                LOG.debug("[Waiter-{}] LOW load - offering ALL dishes", waiterId);
                break;
        }

        // additional check
        candidates = filterDishesByTimeUntilClosing(candidates, timeUntilClosing, kitchenStatus);

        if (candidates.length == 0) {
            return null;
        }

        // random dish from appr
        return candidates[rnd.nextInt(candidates.length)];
    }

    private Dish[] filterDishesByMaxTime(Dish[] dishes, int maxCookTime) {
        return java.util.Arrays.stream(dishes)
                .filter(d -> d.getCookTime() <= maxCookTime)
                .toArray(Dish[]::new);
    }
    private Dish[] filterDishesByTimeUntilClosing(Dish[] dishes,
                                                  long timeUntilClosing,
                                                  KitchenStatus kitchenStatus) {
        return java.util.Arrays.stream(dishes)
                .filter(dish -> {
                    long estTime = kitchenStatus.getEstWait(dish.getCookTime());
                    return estTime <= (timeUntilClosing - TIME_BUFFER_SECONDS);
                })
                .toArray(Dish[]::new);
    }

    private void deliverRemainingOrders(BlockingQueue<Order> myOrders) throws InterruptedException {
        while (!myOrders.isEmpty()) {
            Order ready = myOrders.poll(100, TimeUnit.MILLISECONDS);
            if (ready != null) {
                Thread.sleep(500);
                LOG.info("[Waiter-{}] Delivered remaining order #{} ({})",
                        waiterId, ready.id(), ready.dish());
                restaurant.decrementPendingOrders();
            }
        }
    }
}