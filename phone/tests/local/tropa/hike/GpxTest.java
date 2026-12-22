package local.tropa.hike;

import org.junit.Test;
import java.io.*;
import java.util.Arrays;
import static org.junit.Assert.*;

public class GpxTest {
    private Route parse(String xml) throws Exception {
        return Gpx.read(new ByteArrayInputStream(xml.getBytes("UTF-8")),"Лес.gpx");
    }
    @Test public void actualTrackWinsOverSparseRoute() throws Exception {
        Route r=parse("<gpx xmlns='http://www.topografix.com/GPX/1/1'><rte><rtept lat='10' lon='1'/></rte>"
                +"<trk><name>Путь &amp; лес</name><trkseg><trkpt lat='50' lon='0'/>"
                +"<trkpt lat='50' lon='0.001'/></trkseg><trkseg><trkpt lat='51' lon='0'/>"
                +"<trkpt lat='51.001' lon='0'/></trkseg></trk></gpx>");
        assertEquals(4,r.size);
        assertEquals("Путь & лес",r.name);
        assertEquals(182.67,r.length,0.2);
        Route copy=Route.decode(r.encode());
        assertEquals(r.name,copy.name);
        assertArrayEquals(r.start,copy.start);
        assertArrayEquals(r.along,copy.along,.01);
    }
    @Test public void routeOnlyAcrossDateline() throws Exception {
        Route r=parse("<gpx><rte><rtept lat='0' lon='179.999'/><rtept lat='0' lon='-179.999'/></rte></gpx>");
        assertEquals("Лес",r.name);
        assertEquals(222.39,Route.decode(r.encode()).length,.02);
    }
    @Test public void badInputs() {
        for (String xml : new String[]{"<gpx/>","<gpx><wpt lat='0' lon='0'/></gpx>",
                "<gpx><rte><rtept lat='NaN' lon='0'/><rtept lat='1' lon='2'/></rte></gpx>",
                "<!DOCTYPE gpx [<!ENTITY hello 'hi'>]><gpx/>","<html/>","<gpx><rte><rtept lat='1'/></rte></gpx>"}) {
            assertThrows(Exception.class,()->parse(xml));
        }
    }
    @Test public void rejectsPartialTransfer() throws Exception {
        Route r=parse("<gpx><rte><rtept lat='1' lon='0'/><rtept lat='1' lon='1'/></rte></gpx>");
        byte[] all=r.encode();
        assertThrows(IOException.class,()->Route.decode(Arrays.copyOf(all,all.length-1)));
    }
}
