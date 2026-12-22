package local.tropa.hike;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.android.gms.wearable.WearableListenerService;
import java.io.*;

public final class Receiver extends WearableListenerService {

    private static String key;
    private static ByteArrayOutputStream data;

    @Override public Task<byte[]> onRequest(String node, String path, byte[] block) {
        synchronized (Store.class) {
            try {
                String[] parts = path.split("/");
                if (parts.length!=5 || !"trail".equals(parts[1]) || block==null || block.length>Route.CHUNK)
                    return reply(0);
                if (Hike.current != null) return reply(3);
                String id = node+"/"+parts[2];
                int offset = Integer.parseInt(parts[3]), total = Integer.parseInt(parts[4]);
                if (offset==0) {
                    key=id;
                    data=new ByteArrayOutputStream();
                }
                if (!id.equals(key) || data==null || total>Route.MAX_BYTES || offset!=data.size()
                        || offset+block.length>total) return reply(0);
                data.write(block);
                if (data.size()<total) return reply(1);
                byte[] all=data.toByteArray();
                data=null;
                Route.decode(all);
                Store.save(this,all);
                Dial.changed();
                return reply(2);
            } catch (IOException | RuntimeException e) {
                return reply(0);
            }
        }
    }

    private Task<byte[]> reply(int code) { return Tasks.forResult(new byte[]{(byte)code}); }
}
