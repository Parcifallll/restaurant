enum Dish {
    SOUP(10),
    PIZZA(12),
    PASTA(8),
    STEAK(15),
    SALAD(5);

    private final int cookTime;

    Dish(int cookTime) {
        this.cookTime = cookTime;
    }

    public int getCookTime() {
        return cookTime;
    }

    public static int getMaxCookTime() {
        return java.util.Arrays.stream(values())
                .mapToInt(Dish::getCookTime)
                .max()
                .orElse(10);
    }
}