
public class Main {
    public static void main(String[] args) throws InterruptedException {
        Restaurant restaurant = Console.configureRestaurant();
        restaurant.start();
        restaurant.awaitClosure();
    }
}