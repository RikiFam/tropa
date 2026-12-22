package local.tropa.hike;

import android.content.Context;
import android.util.AtomicFile;
import java.io.*;

final class Store {
    private static AtomicFile file(Context c) {
        return new AtomicFile(new File(c.getFilesDir(), "route.bin"));
    }

    static synchronized Route read(Context c) {
        try {
            return Route.decode(file(c).readFully());
        } catch (IOException | IllegalArgumentException e) {
            return null;
        }
    }

    static synchronized void save(Context c, byte[] data) throws IOException {
        AtomicFile file = file(c);
        FileOutputStream out = file.startWrite();
        try {
            out.write(data);
            file.finishWrite(out);
        } catch (IOException e) {
            file.failWrite(out);
            throw e;
        }
    }
}
