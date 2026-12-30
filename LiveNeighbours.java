import java.nio.ByteBuffer;
import java.util.*;

public class LiveNeighbours {
    static final List<ByteBuffer> buffers = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        for (int i = 0; i < 200; i++) {
            buffers.add(ByteBuffer.allocateDirect(1024 * 1024));
        }
        System.out.println("200 MB off-heap. Waiting...");
        Thread.sleep(600_000);
    }
}
