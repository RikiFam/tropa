package local.tropa.hike;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;

/** Draw a synthetic position on the received test track. Never changes device GPS. */
public final class Simulation extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        Route route=Store.read(this);
        if (route==null) { finish(); return; }
        Guide guide=new Guide(route);
        int dx=getIntent().getIntExtra("offset",0);
        guide.update(0,dx/Route.DEG,5,1.25,52,5000,5000);
        Face face=new Face();
        android.graphics.Bitmap image=android.graphics.Bitmap.createBitmap(450,450,android.graphics.Bitmap.Config.ARGB_8888);
        Canvas snapshot=new Canvas(image);
        android.graphics.Path round=new android.graphics.Path();
        round.addCircle(225,225,225,android.graphics.Path.Direction.CW);
        snapshot.clipPath(round);
        snapshot.drawColor(Color.BLACK);
        if (getIntent().getBooleanExtra("home",false)) face.home(snapshot,route,null);
        else face.map(snapshot,guide,5000,120,0,false);
        try (java.io.FileOutputStream file=openFileOutput("preview.png",MODE_PRIVATE)) {
            image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,file);
        } catch (java.io.IOException error) { throw new RuntimeException(error); }
        setContentView(new View(this) {
            @Override public void onDraw(Canvas c) {
                c.drawColor(Color.BLACK);
                c.scale(getWidth()/450f,getHeight()/450f);
                c.drawBitmap(image,0,0,null);
            }
        });
    }
}
