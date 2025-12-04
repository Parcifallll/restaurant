import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Main {
    private static final Logger LOG = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) throws InterruptedException {

        Restaurant restaurant = new Restaurant();
        restaurant.start();

        LOG.info("Ресторан открыт. Работает 60 секунд...");

        Thread.sleep(60_000);

        LOG.info("Ресторан закрыт.");

        restaurant.shutdown();

        LOG.info("Официанты и повара ушли домой.");
    }
}