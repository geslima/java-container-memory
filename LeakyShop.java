import java.util.*;

public class LeakyShop {
    record Order(long id, byte[] items) {}
    static final List<Order> history = new ArrayList<>();

    public static void main(String[] args) {
        for (long i = 0; i < 5_000_000; i++) {
            history.add(new Order(i, new byte[1024]));
        }
    }
}
