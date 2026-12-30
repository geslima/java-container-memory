public class Shop {
    record Order(long id, byte[] items) {}
    static Order latest;

    public static void main(String[] args) {
        for (long i = 0; i < 5_000_000; i++) {
            latest = new Order(i, new byte[1024]);
        }
        System.out.println("Latest order: " + latest.id());
    }
}
