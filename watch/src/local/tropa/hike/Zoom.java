package local.tropa.hike;

/** Negative SCROLL on the Galaxy bezel corresponds to a clockwise turn. */
final class Zoom {
    private double manual;
    long until;

    double radius(double gap) {
        return manual>0 ? manual : Math.max(120,1.98*gap);
    }

    void turn(float delta,double gap,long now) {
        if (delta==0 || !Float.isFinite(delta)) return;
        double steps=Math.copySign(Math.max(1,Math.min(5,Math.abs(delta))),delta);
        double next=radius(gap)*Math.pow(1.33,steps);
        manual=Math.max(25,Math.min(Math.max(8000,2.1*gap),next));
        until=now+1800;
    }
}
