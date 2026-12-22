package local.tropa.hike;

import java.io.*;
import java.util.*;

final class Route {
    static final int LIMIT = 100_000, MAX_BYTES = LIMIT * 9 + 1024, CHUNK = 48_000;
    static final double DEG = Math.PI * 6371008.8 / 180;
    static final class Point {
        final double lat, lon;
        final boolean start;
        Point(double lat, double lon, boolean start) {
            if (!(Math.abs(lat) < 90 && Math.abs(lon) <= 180)) throw new IllegalArgumentException("Некорректные координаты");
            this.lat = lat;
            this.lon = lon;
            this.start = start;
        }
    }

    final String name;
    final double[] x, y, along;
    final boolean[] start;
    final double west, east, north, south, length, lat0, lon0, lonScale;
    final int size;

    Route(String name, List<Point> points) {
        this.name = name.isBlank() ? "Маршрут" : name.strip().substring(0, Math.min(80, name.strip().length()));
        size = points.size();
        if (size < 2 || size > LIMIT) throw new IllegalArgumentException("Нужно от 2 до 100 000 точек трека");
        lat0 = points.get(0).lat;
        lon0 = points.get(0).lon;
        lonScale = DEG * Math.cos(Math.toRadians(lat0));
        x = new double[size];
        y = new double[size];
        along = new double[size];
        start = new boolean[size];
        double w = 0, e = 0, n = 0, s = 0;
        for (int i = 0; i < size; i++) {
            Point p = points.get(i);
            x[i] = eastOfOrigin(p.lon);
            y[i] = (p.lat - lat0) * DEG;
            start[i] = i == 0 || p.start;
            w = Math.min(w, x[i]); e = Math.max(e, x[i]);
            s = Math.min(s, y[i]); n = Math.max(n, y[i]);
            if (i > 0) {
                along[i] = along[i-1];
                if (!start[i]) along[i] += Math.hypot(x[i]-x[i-1], y[i]-y[i-1]);
            }
        }
        length = along[size-1];
        if (length < 1) throw new IllegalArgumentException("В файле нет линии маршрута");
        west = w; east = e; south = s; north = n;
    }

    double eastOfOrigin(double lon) {
        return Math.IEEEremainder(lon - lon0, 360) * lonScale;
    }

    byte[] encode() throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(buf)) {
            out.writeInt(0x47505801);
            out.writeUTF(name);
            out.writeInt(size);
            for (int i = 0; i < size; i++) {
                out.writeBoolean(start[i]);
                out.writeInt((int)Math.round((lat0+y[i]/DEG)*1e7));
                out.writeInt((int)Math.round(Math.IEEEremainder(lon0+x[i]/lonScale,360)*1e7));
            }
        }
        return buf.toByteArray();
    }

    static Route decode(byte[] data) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
        if (in.readInt() != 0x47505801) throw new IOException("Версия трека");
        String name = in.readUTF();
        int count = in.readInt();
        if (count < 2 || count > LIMIT || in.available() != count * 9) throw new IOException("Размер трека");
        List<Point> pts = new ArrayList<>(count);
        for (int i=0; i<count; i++) {
            boolean start = in.readBoolean();
            pts.add(new Point(in.readInt()/1e7, in.readInt()/1e7, start));
        }
        return new Route(name, pts);
    }

    static String distance(double m) {
        return m < 999.5 ? Math.round(m)+" м" : String.format(Locale.US, m < 10000 ? "%.2f км" : "%.1f км", m/1000).replace('.', ',');
    }
}
