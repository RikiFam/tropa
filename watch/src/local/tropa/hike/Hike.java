package local.tropa.hike;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.*;
import com.google.android.gms.location.*;
import com.google.android.gms.wearable.Wearable;

public final class Hike extends Service {
    static volatile Hike current;
    final Handler handler = new Handler(Looper.getMainLooper());
    final Source source = new Source(SystemClock.elapsedRealtime());
    Guide guide;
    private FusedLocationProviderClient fused;
    private LocationManager local;
    private boolean listeningGps;
    private long lastCheck = -1;
    private final LocationListener satellite = fix -> receive(fix, false);
    private final LocationCallback updates = new LocationCallback() {
        @Override public void onLocationResult(LocationResult result) {
            for (Location fix : result.getLocations()) receive(fix,true);
        }
    };

    static boolean allowed(Context c) {
        return c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private void receive(Location fix, boolean fromFused) {
        if (current!=this || !fix.hasAccuracy()) return;
        long time = fix.getElapsedRealtimeNanos()/1_000_000;
        long now = SystemClock.elapsedRealtime();
        if (!Guide.fresh(now,time) || fix.getAccuracy()>60) return;
        if (fromFused) {
            source.lastFused = Math.max(source.lastFused,time);
            if (!source.nearby && listeningGps && Guide.fresh(now,guide.fixTime)) return;
        }
        double bearing = fix.hasBearing() && (!fix.hasBearingAccuracy() || fix.getBearingAccuracyDegrees() < 45)
                ? fix.getBearing() : Double.NaN;
        guide.update(fix.getLatitude(),fix.getLongitude(),fix.getAccuracy(),
                fix.hasSpeed() ? fix.getSpeed() : Double.NaN,bearing,time,now);
    }

    private void reconcile() {
        if (current!=this) return;
        boolean need = source.gpsRequired(SystemClock.elapsedRealtime());
        if (need == listeningGps) return;
        try {
            if (need) local.requestLocationUpdates(LocationManager.GPS_PROVIDER,2000,0,satellite,Looper.getMainLooper());
            else local.removeUpdates(satellite);
            listeningGps = need;
        } catch (SecurityException denied) {
            stopSelf();
        } catch (IllegalArgumentException unavailable) {
            listeningGps = false;
        }
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (current!=Hike.this) return;
            long now = SystemClock.elapsedRealtime();
            if (lastCheck < 0 || now-lastCheck>=12_000) {
                lastCheck = now;
                Wearable.getNodeClient(Hike.this).getConnectedNodes().addOnCompleteListener(t -> {
                    if (current!=Hike.this) return;
                    source.nearby = t.isSuccessful() && t.getResult().stream().anyMatch(n -> n.isNearby());
                    reconcile();
                });
            }
            reconcile();
            handler.postDelayed(this,3000);
        }
    };

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        if (current==this) return START_STICKY;
        if (!allowed(this)) { stopSelf(); return START_NOT_STICKY; }
        synchronized (Store.class) {
            Route route = Store.read(this);
            if (route==null) { stopSelf(); return START_NOT_STICKY; }
            guide = new Guide(route);
            current = this;
        }
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("walk","Поход",NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this,0,new Intent(this,Dial.class),PendingIntent.FLAG_IMMUTABLE);
        Notification notification = new Notification.Builder(this,"walk")
                .setContentTitle("Тропа · "+guide.route.name).setContentText("Вернуться к маршруту")
                .setOngoing(true).setCategory(Notification.CATEGORY_NAVIGATION).setSmallIcon(R.drawable.trail)
                .setContentIntent(open).build();
        startForeground(1,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
        local = getSystemService(LocationManager.class);
        fused = LocationServices.getFusedLocationProviderClient(this);
        LocationRequest request = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY,2500)
                .setMinUpdateIntervalMillis(1000).setMaxUpdateAgeMillis(0).build();
        try {
            fused.requestLocationUpdates(request,updates,Looper.getMainLooper())
                    .addOnFailureListener(error -> { source.nearby=false; reconcile(); });
        } catch (SecurityException denied) {
            stopSelf();
            return START_NOT_STICKY;
        }
        tick.run();
        Dial.changed();
        return START_STICKY;
    }

    @Override public void onDestroy() {
        synchronized (Store.class) { if (current==this) current=null; }
        handler.removeCallbacksAndMessages(null);
        if (fused!=null) fused.removeLocationUpdates(updates);
        if (local!=null) local.removeUpdates(satellite);
        stopForeground(STOP_FOREGROUND_REMOVE);
        Dial.changed();
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}
