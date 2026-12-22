package local.tropa.hike;

/** Positions and progress are separate. A match never moves the GPS marker. */
final class Guide {
    final Route route;
    final Zoom zoom = new Zoom();
    double x, y, nearX, nearY, progress, gap, accuracy, speed = Double.NaN, course = Double.NaN;
    long fixTime = -1;
    int leg;
    boolean outside;

    Guide(Route route) { this.route = route; }

    static boolean fresh(long now, long fixTime) {
        return fixTime >= 0 && now >= fixTime && now - fixTime <= 12_000;
    }

    boolean update(double lat, double lon, double error, double velocity, double bearing, long time, long now) {
        if (time <= fixTime || !fresh(now,time) || !(error > 0 && error <= 60)
                || !(Math.abs(lat) < 90 && Math.abs(lon) <= 180)) return false;
        double px = route.eastOfOrigin(lon);
        double py = (lat - route.lat0)*Route.DEG;
        double elapsed = (time-fixTime)*0.001;
        double moved = Math.hypot(px-x, py-y);
        // Prefer a continuous walk at loops and switchbacks. A clearly closer
        // alternative can still win after a shortcut or a long GPS outage.
        boolean history = fixTime >= 0 && elapsed < 120;
        double slack = Math.max(12, 1.5*moved + 2*elapsed);
        // A noisy first sample near a loop's common start and end is a start.
        boolean atStart = fixTime < 0 && moved <= Math.max(20, error);
        double best = Double.POSITIVE_INFINITY;
        double ahead = 0;
        for (int i=1; i<route.size; i++) {
            double len = route.along[i]-route.along[i-1];
            if (route.start[i] || len < 0.001) continue;
            double ax = route.x[i-1], ay = route.y[i-1];
            double dx = route.x[i]-ax, dy = route.y[i]-ay;
            double t = Math.max(0, Math.min(1, ((px-ax)*dx+(py-ay)*dy)/(len*len)));
            double qx = ax+dx*t, qy = ay+dy*t;
            double d = Math.hypot(px-qx, py-qy);
            double candidate = route.along[i-1]+t*len;
            double delta = Math.abs(candidate-progress);
            double penalty = history ? Math.min(42, Math.max(0,delta-slack)*0.55) : 0;
            if (atStart && candidate > Math.max(50, 2*error)) penalty += Math.max(20, error);
            double score = d + penalty;
            if (score < best-0.01 || (Math.abs(score-best) <= 0.01 && delta < Math.abs(ahead-progress))) {
                best = score;
                nearX = qx; nearY = qy; gap = d; leg = i;
                ahead = candidate;
            }
        }
        progress = ahead;
        outside = gap > Math.max(outside ? 12 : 20, error * (outside ? 1 : 1.4));
        speed = Double.isFinite(velocity) && velocity >= 0 ? velocity : Double.NaN;
        if (!Double.isFinite(speed) && history && elapsed > 0.8 && moved > Math.max(accuracy,error))
            speed = moved/elapsed;
        course = Double.isFinite(bearing) && speed >= 0.65 ? bearing : Double.NaN;
        x = px; y = py; fixTime = time; accuracy = error;
        return true;
    }
}
