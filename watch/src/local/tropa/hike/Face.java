package local.tropa.hike;

import android.graphics.*;
import java.util.Locale;
import static local.tropa.hike.Sketch.*;

/** All dimensions use a 450-unit circular dial. North stays up. */
final class Face {
    static final Typeface MEDIUM=Typeface.create("sans-serif-medium",Typeface.NORMAL);
    final Paint letters=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path previous=new Path(), upcoming=new Path();
    long rendered=-1;
    double zoom, overview=1;
    Guide oldGuide;

    void text(Canvas c,String s,float center,float size,int color,float max) {
        letters.setTypeface(MEDIUM);
        letters.setTextAlign(Paint.Align.CENTER);
        letters.setColor(color);
        letters.setTextSize(size);
        float width=letters.measureText(s);
        if (width>max) letters.setTextSize(size*max/width);
        c.drawText(s,225,center-(letters.descent()+letters.ascent())*.5f,letters);
    }

    void button(Canvas c,String label,float y,int bg) {
        c.drawRoundRect(102,y-38,348,y+38,38,38,fill(bg));
        text(c,label,y,33,bg==PANEL?WHITE:0xff081511,208);
    }

    private void overview(Canvas c,Route route,RectF box,float width) {
        c.save();
        c.clipRect(18,box.top-18,432,box.bottom+18);
        double ratio=Math.min(box.width()/Math.max(1,route.east-route.west),
                box.height()/Math.max(1,route.north-route.south));
        float dx=(float)((route.east+route.west)*ratio*overview/2);
        float dy=(float)((route.north+route.south)*ratio*overview/2);
        float center=box.centerY(), w=(float)(box.width()*overview/2), h=(float)(box.height()*overview/2);
        float anchor=(float)Math.min(1, (overview-1)/2);
        box.set(225-w+anchor*dx,center-h-anchor*dy,225+w+anchor*dx,center+h-anchor*dy);
        preview(c,route,box,width);
        c.restore();
    }

    void home(Canvas c,Route route,String error) {
        if (route==null) {
            arrow(c,225,103,39,26);
            text(c,"Тропа",187,48,WHITE,325);
            text(c,"Отправь маршрут",260,29,GRAY,365);
            text(c,"с телефона",299,29,GRAY,330);
        } else {
            text(c,Route.distance(route.length),60,36,GREEN,237);
            overview(c,route,new RectF(92,112,358,223),5);
            String title=route.name.length()>22 ? route.name.substring(0,21)+"…" : route.name;
            text(c,error==null?title:error,278,31,error==null?WHITE:AMBER,366);
            button(c,error==null?"Старт":"Разрешить",355,GREEN);
        }
    }

    void confirm(Canvas c) {
        text(c,"Закончить поход?",122,35,WHITE,354);
        button(c,"Завершить",219,AMBER);
        button(c,"Продолжить",324,PANEL);
    }

    private void updatePaths(Guide g,double factor) {
        if (oldGuide==g && rendered==g.fixTime && zoom==factor) return;
        oldGuide=g; rendered=g.fixTime; zoom=factor;
        Route r=g.route;
        previous.rewind(); upcoming.rewind();
        for (int i=0;i<r.size;i++) {
            float x=(float)((r.x[i]-g.x)*factor)+225;
            float y=225-(float)((r.y[i]-g.y)*factor);
            if (i==g.leg) {
                float nx=225+(float)((g.nearX-g.x)*factor), ny=225-(float)((g.nearY-g.y)*factor);
                previous.lineTo(nx,ny);
                upcoming.moveTo(nx,ny);
            }
            Path p=i<g.leg?previous:upcoming;
            if (r.start[i]) p.moveTo(x,y); else p.lineTo(x,y);
        }
    }

    void map(Canvas c,Guide g,long now,double radius,double heading,boolean showScale) {
        boolean fresh=Guide.fresh(now,g.fixTime);
        if (g.fixTime<0) {
            overview(c,g.route,new RectF(85,109,365,286),6);
            text(c,Route.distance(g.route.length),51,36,WHITE,216);
            text(c,"Поиск GPS…",353,32,AMBER,320);
            return;
        }
        double factor=225/radius;
        updatePaths(g,factor);
        c.drawPath(previous,pen(fresh?DIM:0xff303735,9));
        c.drawPath(upcoming,pen(fresh?GREEN:DIM,10));
        if (g.outside && fresh) {
            float tx=(float)((g.nearX-g.x)*factor), ty=(float)((g.y-g.nearY)*factor);
            double pixels=Math.hypot(tx,ty);
            for (float i=0;i<Math.min(pixels,225);i+=15) {
                float frac=i/(float)pixels;
                c.drawCircle(225+tx*frac,225+ty*frac,3,fill(AMBER));
            }
            c.drawCircle(225+tx,225+ty,8,fill(AMBER));
        }
        int end=g.route.size-1;
        float ex=225+(float)((g.route.x[end]-g.x)*factor);
        float ey=225+(float)((g.y-g.route.y[end])*factor);
        c.drawCircle(ex,ey,12,fill(Color.BLACK));
        c.drawCircle(ex,ey,8,fill(WHITE));
        if (fresh) arrow(c,225,225,32,Double.isFinite(g.course)?g.course:heading);
        else c.drawCircle(225,225,13,pen(GRAY,4));
        c.drawRoundRect(96,-10,354,90,36,36,fill(0xf2091110));
        if (showScale) text(c,"Радиус "+Route.distance(radius),52,30,ICE,222);
        else text(c,Route.distance(Math.max(0,g.route.length-g.progress)),52,45,WHITE,214);
        boolean extra=!fresh || g.outside || g.accuracy>35;
        c.drawRoundRect(72,extra?316:358,378,468,40,40,fill(0xf2091110));
        if (extra) {
            String note=!fresh?"Нет GPS":g.outside?"До трека "+Route.distance(g.gap):
                    "GPS ±"+Math.round(g.accuracy)+" м";
            text(c,note,344,30,AMBER,276);
        }
        String v=Double.isFinite(g.speed) && fresh ? String.format(Locale.US,"%.1f",3.6*g.speed).replace('.',','):"—";
        text(c,v+" км/ч",391,35,WHITE,214);
    }
}
