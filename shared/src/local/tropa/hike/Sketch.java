package local.tropa.hike;

import android.graphics.*;

final class Sketch {
    static final int GREEN=0xffacf775, ICE=0xff88ddff, WHITE=0xfff4f9f8, GRAY=0xffa4b9b5,
            DIM=0xff546563, PANEL=0xff142420, AMBER=0xffffbf63;
    static final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);

    static Paint fill(int color) {
        brush.setStyle(Paint.Style.FILL);
        brush.setColor(color);
        return brush;
    }
    static Paint pen(int color,float width) {
        brush.setStyle(Paint.Style.STROKE);
        brush.setColor(color);
        brush.setStrokeJoin(Paint.Join.ROUND);
        brush.setStrokeCap(Paint.Cap.ROUND);
        brush.setStrokeWidth(width);
        return brush;
    }

    static void arrow(Canvas c,float x,float y,float unit,double azimuth) {
        if (!Double.isFinite(azimuth)) {
            c.drawCircle(x,y,unit*0.68f,fill(Color.BLACK));
            c.drawCircle(x,y,unit*0.53f,fill(WHITE));
            c.drawCircle(x,y,unit*0.35f,fill(0xff228dea));
            return;
        }
        c.save();
        c.translate(x,y);
        c.rotate((float)azimuth);
        Path arrow = new Path();
        arrow.moveTo(0,-unit);
        arrow.lineTo(unit*.69f,unit*.8f);
        arrow.lineTo(0,unit*.51f);
        arrow.lineTo(-unit*.69f,unit*.8f);
        arrow.close();
        c.drawPath(arrow,pen(0xff041014,unit*.32f));
        c.drawPath(arrow,fill(ICE));
        c.drawPath(arrow,pen(WHITE,unit*.105f));
        c.restore();
    }

    static void preview(Canvas c,Route r,RectF box,float width) {
        double scale = Math.min(box.width()/Math.max(1,r.east-r.west),box.height()/Math.max(1,r.north-r.south));
        float x0 = (float)(box.centerX()-scale*(r.east+r.west)/2);
        float y0 = (float)(box.centerY()+scale*(r.north+r.south)/2);
        float x=0, y=0;
        Path path = new Path();
        for (int i=0;i<r.size;i++) {
            x=x0+(float)(r.x[i]*scale); y=y0-(float)(r.y[i]*scale);
            if (r.start[i]) path.moveTo(x,y); else path.lineTo(x,y);
        }
        c.drawPath(path,pen(GREEN,width));
        c.drawCircle(x0,y0,2.1f*width,fill(PANEL));
        c.drawCircle(x0,y0,1.6f*width,pen(GREEN,width*.8f));
        c.drawCircle(x,y,2*width,fill(WHITE));
        c.drawCircle(x,y,1.2f*width,fill(0xff167eca));
    }
}
