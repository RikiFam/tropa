package local.tropa.hike;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class GuideTest {
    private Guide make(int... xy) {
        List<Route.Point> pts=new ArrayList<>();
        for (int i=0;i<xy.length;i+=2)
            pts.add(new Route.Point(xy[i+1]/Route.DEG,xy[i]/Route.DEG,i==0));
        return new Guide(new Route("Test",pts));
    }
    private void move(Guide g,int x,int y,long t) {
        assertTrue(g.update(y/Route.DEG,x/Route.DEG,4,1.3,90,t,t));
    }

    @Test public void turnAndRejoin() {
        Guide g=make(0,0,100,0,100,100);
        move(g,20,0,10000);
        assertEquals(180,g.route.length-g.progress,.001);
        assertFalse(g.outside);
        move(g,30,-37,30000);
        assertEquals(37,g.gap,.001);
        assertEquals(-37,g.y,.001);
        assertTrue(g.outside);
        move(g,60,-11,50000);
        assertFalse(g.outside);
        move(g,100,40,91000);
        assertEquals(60,g.route.length-g.progress,.001);
    }
    @Test public void nearStartOfLoop() {
        Guide g=make(0,0,200,0,200,200,0,200,0,0);
        move(g,0,0,10000);
        assertEquals(0,g.progress,.001);
        move(g,3,7,13000);
        assertTrue(g.progress<10);
        move(g,30,1,30000);
        assertEquals(30,g.progress,.001);
    }
    @Test public void firstFixCloserToFinish() {
        Guide g=make(0,0,200,0,200,200,0,200,0,0);
        move(g,3,9,10000);
        assertEquals(3,g.progress,.001);
        assertEquals(9,g.y,.001);
    }
    @Test public void finishLoop() {
        Guide g=make(0,0,100,0,100,100,0,100,0,0);
        move(g,100,100,10000);
        move(g,0,97,60000);
        move(g,0,5,109000);
        move(g,0,0,112000);
        assertEquals(g.route.length,g.progress,.001);
    }
    @Test public void adjacentLegs() {
        Guide g=make(0,0,500,0,500,10,0,10);
        move(g,110,1,10000);
        move(g,114,8,13000);
        assertEquals(114,g.progress,.001);
        move(g,120,7,17000);
        assertEquals(120,g.progress,.001);
    }
    @Test public void ignoreNoiseAndLateFixes() {
        Guide g=make(0,0,200,0);
        move(g,10,0,14000);
        assertFalse(g.update(0,0,3,0,0,12000,15000));
        assertFalse(g.update(0,0,99,0,0,15000,16000));
        assertFalse(g.update(0,0,5,0,0,15000,31000));
        assertEquals(10,g.x,.001);
        assertFalse(Guide.fresh(27000,g.fixTime));
        assertTrue(g.update(0,0,4,0,90,30000,31000));
        assertTrue(Double.isNaN(g.course));
    }
    @Test public void bezelZoom() {
        Zoom z=new Zoom();
        assertEquals(120,z.radius(0),.01);
        z.turn(-1,0,5000);
        assertEquals(90.2256,z.radius(0),.01);
        assertEquals(6800,z.until);
        z.turn(1,0,6000);
        assertEquals(120,z.radius(0),.01);
        for (int i=0;i<25;i++) z.turn(-1,0,0);
        assertEquals(25,z.radius(0),.01);
        for (int i=0;i<25;i++) z.turn(1,0,0);
        assertEquals(8000,z.radius(0),.01);
        Zoom away=new Zoom();
        assertTrue(away.radius(200)>300);
        away.turn(-1,200,0);
        assertTrue(away.radius(200)<300);
    }

    @Test public void gpsFallback() {
        Source src=new Source(1000);
        assertFalse(src.gpsRequired(2000));
        src.nearby=false;
        assertTrue(src.gpsRequired(3000));
        src.nearby=true;
        assertTrue(src.gpsRequired(15000));
        src.lastFused=16000;
        assertFalse(src.gpsRequired(17000));
        assertTrue(src.gpsRequired(29000));
    }
}
