package local.tropa.hike;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.hardware.*;
import android.location.LocationManager;
import android.os.*;
import android.view.*;

public final class Dial extends Activity implements SensorEventListener {
    private Route route;
    private DisplayView display;
    private String error;
    private boolean confirm, active;
    private SensorManager sensors;
    private Sensor compass;
    private double heading=Double.NaN;
    private long headingTime;
    // Both services and the dial share the same process. Only refresh a visible dial.
    private static java.lang.ref.WeakReference<Dial> visible=new java.lang.ref.WeakReference<>(null);
    static void changed() {
        new Handler(Looper.getMainLooper()).post(() -> {
            Dial screen=visible.get();
            if (screen!=null) screen.reload();
        });
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        sensors=getSystemService(SensorManager.class);
        compass=sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        display=new DisplayView();
        setContentView(display);
    }

    private void reload() {
        Hike hike=Hike.current;
        route=hike!=null?hike.guide.route:Store.read(this);
        if (hike==null) confirm=false;
        sensors.unregisterListener(this);
        if (active && hike!=null && compass!=null)
            sensors.registerListener(this,compass,SensorManager.SENSOR_DELAY_UI);
        display.invalidate();
    }

    @Override protected void onResume() {
        super.onResume();
        active=true;
        visible=new java.lang.ref.WeakReference<>(this);
        reload();
        display.requestFocus();
    }
    @Override protected void onPause() {
        active=false;
        sensors.unregisterListener(this);
        if (visible.get()==this) visible.clear();
        super.onPause();
    }
    @Override public void onBackPressed() {
        if (confirm) { confirm=false; display.invalidate(); }
        else super.onBackPressed();
    }

    private void start() {
        if (!Hike.allowed(this)) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION},1);
            return;
        }
        if (!getSystemService(LocationManager.class).isLocationEnabled()) {
            startActivity(new Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS));
            return;
        }
        error=null;
        startForegroundService(new Intent(this,Hike.class));
    }

    @Override public void onRequestPermissionsResult(int code,String[] names,int[] grants) {
        super.onRequestPermissionsResult(code,names,grants);
        if (code!=1) return;
        if (Hike.allowed(this)) start();
        else {
            error="Нужна точная геопозиция";
            display.invalidate();
            if (!shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION))
                startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.parse("package:"+getPackageName())));
        }
    }

    private final float[] matrix=new float[9], orientation=new float[3];
    @Override public void onSensorChanged(SensorEvent event) {
        Hike hike=Hike.current;
        if (hike==null || event.accuracy==SensorManager.SENSOR_STATUS_UNRELIABLE) return;
        long now=SystemClock.elapsedRealtime();
        if (now-headingTime < 95) return;
        SensorManager.getRotationMatrixFromVector(matrix,event.values);
        SensorManager.getOrientation(matrix,orientation);
        if (Math.abs(orientation[1])>1.35) return;
        Guide g=hike.guide;
        double azimuth=Math.toDegrees(orientation[0]);
        if (g.fixTime>=0) {
            GeomagneticField field=new GeomagneticField((float)(g.route.lat0+g.y/Route.DEG),
                    (float)(g.route.lon0+g.x/g.route.lonScale),0,System.currentTimeMillis());
            azimuth+=field.getDeclination();
        }
        if (getDisplay().getRotation()==Surface.ROTATION_180) azimuth+=180;
        heading=now-headingTime>1500 || !Double.isFinite(heading) ? azimuth :
                heading+0.38*Math.IEEEremainder(azimuth-heading,360);
        headingTime=now;
        if (!Double.isFinite(g.course) && !confirm) display.invalidate();
    }
    @Override public void onAccuracyChanged(Sensor s,int value) {}

    @Override public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if (event.getAction()==MotionEvent.ACTION_SCROLL && route!=null && !confirm) {
            float delta=event.getAxisValue(MotionEvent.AXIS_SCROLL);
            if (delta==0) delta=event.getAxisValue(MotionEvent.AXIS_VSCROLL);
            Hike hike=Hike.current;
            if (hike==null || hike.guide.fixTime<0) {
                display.overview=Math.max(1,Math.min(16,display.overview*Math.pow(1.33,-Math.signum(delta))));
            } else {
                Guide g=hike.guide;
                g.zoom.turn(delta,g.gap,SystemClock.elapsedRealtime());
            }
            display.invalidate();
            return true;
        }
        return super.dispatchGenericMotionEvent(event);
    }

    private final class DisplayView extends View {
        final Face face=new Face();
        double overview=1;
        final GestureDetector taps=new GestureDetector(Dial.this,new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public void onLongPress(MotionEvent e) {
                if (Hike.current!=null) {
                    confirm=true;
                    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    invalidate();
                }
            }
            @Override public boolean onSingleTapUp(MotionEvent e) {
                float y=e.getY()*450/getHeight(), x=e.getX()*450/getWidth();
                if (Math.abs(x-225)>140) return true;
                if (confirm) {
                    if (Math.abs(y-219)<44) {
                        confirm=false;
                        stopService(new Intent(Dial.this,Hike.class));
                    } else if (Math.abs(y-324)<44) confirm=false;
                } else if (route!=null && Hike.current==null && Math.abs(y-355)<48) performClick();
                invalidate();
                return true;
            }
        });
        DisplayView() {
            super(Dial.this);
            setFocusable(true); setFocusableInTouchMode(true);
        }
        @Override public boolean onTouchEvent(MotionEvent e) { return taps.onTouchEvent(e); }
        @Override public boolean performClick() {
            super.performClick();
            if (route!=null && Hike.current==null) start();
            return true;
        }
        @Override public void onDraw(Canvas c) {
            c.drawColor(Color.BLACK);
            c.scale(getWidth()/450f,getHeight()/450f);
            Hike hike=Hike.current;
            face.overview=overview;
            if (hike==null) face.home(c,route,error);
            else if (confirm) face.confirm(c);
            else {
                long now=SystemClock.elapsedRealtime();
                Guide g=hike.guide;
                face.map(c,g,now,g.zoom.radius(g.gap),now-headingTime<2000?heading:Double.NaN,now<g.zoom.until);
                if (active) postInvalidateDelayed(750);
            }
        }
    }
}
