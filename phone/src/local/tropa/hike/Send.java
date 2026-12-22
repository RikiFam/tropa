package local.tropa.hike;

import android.content.Context;
import com.google.android.gms.tasks.Tasks;
import com.google.android.gms.wearable.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

final class Send {
    static void route(Context context, byte[] data) throws Exception {
        List<Node> nodes = Tasks.await(Wearable.getNodeClient(context).getConnectedNodes(),10,TimeUnit.SECONDS);
        Node watch = null;
        for (Node node : nodes) {
            if (!node.isNearby()) continue;
            if (watch != null) throw new IllegalStateException("Оставь подключёнными одни часы");
            watch = node;
        }
        if (watch == null) throw new IllegalStateException("Нет связи с часами. Проверь Bluetooth");
        MessageClient messages = Wearable.getMessageClient(context);
        String id = UUID.randomUUID().toString();
        for (int i=0; i<data.length; i+=Route.CHUNK) {
            int end = Math.min(i+Route.CHUNK, data.length);
            String path = "/trail/"+id+"/"+i+"/"+data.length;
            byte[] answer = Tasks.await(messages.sendRequest(watch.getId(),path,
                    Arrays.copyOfRange(data,i,end)), 35, TimeUnit.SECONDS);
            if (answer != null && answer.length==1 && answer[0]==3)
                throw new IllegalStateException("Заверши текущий поход на часах");
            if (answer==null || answer.length!=1 || answer[0]!=(end==data.length?2:1))
                throw new IllegalStateException("Часы не подтвердили запись");
        }
    }
}
