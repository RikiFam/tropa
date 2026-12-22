package local.tropa.hike;

import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Synthetic GPX for a two-part transfer. Exists only in the preview package. */
public final class Fixture extends ContentProvider {
    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri uri) { return "application/gpx+xml"; }
    @Override public Cursor query(Uri uri,String[] columns,String selection,String[] args,String sort) { return null; }
    @Override public int delete(Uri uri,String where,String[] args) { return 0; }
    @Override public int update(Uri uri,ContentValues values,String where,String[] args) { return 0; }
    @Override public Uri insert(Uri uri,ContentValues values) { return null; }
    @Override public ParcelFileDescriptor openFile(Uri uri,String mode) throws FileNotFoundException {
        File file=new File(getContext().getCacheDir(),"fixture.gpx");
        try (Writer out=new BufferedWriter(new OutputStreamWriter(new FileOutputStream(file),StandardCharsets.UTF_8))) {
            out.write("<gpx version='1.1'><trk><name>Тест · Перевал</name><trkseg>");
            int[][] line={{-310,-360},{-230,-240},{-270,-160},{-32,-60},{-47,-36},{0,0},{37,28},{28,56},{100,89},{190,210},{110,410},{430,590},{200,850}};
            for (int i=1;i<line.length;i++) {
                for (int j=0;j<550;j++) {
                    double a=j/550.0;
                    double x=(1-a)*line[i-1][0]+a*line[i][0];
                    double y=(1-a)*line[i-1][1]+a*line[i][1];
                    out.write("<trkpt lat='"+(y/Route.DEG)+"' lon='"+(x/Route.DEG)+"'/>");
                }
            }
            out.write("</trkseg></trk></gpx>");
        } catch (IOException e) { throw new FileNotFoundException(); }
        return ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY);
    }
}
