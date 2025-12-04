import java.util.Scanner;

public class Console {
    private static final Scanner scanner = new Scanner(System.in);

    public static Restaurant configureRestaurant() {
        boolean useDefault = askYesNo(
                "Use default settings? (" +
                        DefaultRestaurant.WAITERS + " waiters, " +
                        DefaultRestaurant.CHEFS + " chefs, " +
                        DefaultRestaurant.OPERATING_TIME + " sec) [y/n]");

        if (useDefault) {
            System.out.println("Starting with default configuration...");
            return new Restaurant(
                    DefaultRestaurant.WAITERS,
                    DefaultRestaurant.CHEFS,
                    DefaultRestaurant.OPERATING_TIME
            );
        }

        System.out.println("Longest cooking dish: " + Dish.STEAK +
                " — " + Dish.getMaxCookTime() + " seconds");

        int waiters = readInt("Number of waiters", 1, 20);
        int chefs = readInt("Number of chefs", 1, 10);
        int timeSeconds = readInt(
                "Operating time (minimum " + Dish.getMaxCookTime() + " seconds)",
                Dish.getMaxCookTime(), 3600);

        return new Restaurant(waiters, chefs, timeSeconds);
    }

    private static boolean askYesNo(String question) {
        while (true) {
            System.out.print(question + ": ");
            String input = scanner.nextLine().trim().toLowerCase();

            if (input.equals("y") || input.equals("yes")) {
                return true;
            }
            if (input.equals("n") || input.equals("no")) {
                return false;
            }
        }
    }

    private static int readInt(String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt + " [" + min + "-" + max + "]: ");
            if (scanner.hasNextInt()) {
                int value = scanner.nextInt();
                scanner.nextLine();
                if (value >= min && value <= max) {
                    return value;
                }
            } else {
                scanner.next();
            }
        }
    }
}
