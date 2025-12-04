public class Main {
    public static void main(String[] args) throws InterruptedException {
        Restaurant restaurant = Console.configureRestaurant();

        System.out.println("\nStarting restaurant...");
        restaurant.start();

        restaurant.awaitClosure();
    }
}