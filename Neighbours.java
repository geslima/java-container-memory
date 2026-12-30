import java.nio.ByteBuffer;
import java.util.*;

public class Neighbours {
    public static void main(String[] args) {
        var buffers = new ArrayList<ByteBuffer>();
        for (int i = 1; i <= 400; i++) {
            buffers.add(ByteBuffer.allocateDirect(1024 * 1024));
            if (i % 50 == 0) {
                System.out.println(i + " MB off-heap");
            }
        }
    }
}
