package local.tropa.hike;

import android.app.Activity;
import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.concurrent.*;
import static local.tropa.hike.Sketch.*;

public final class Phone extends Activity {
    private static final ExecutorService work = Executors.newSingleThreadExecutor();
    private Route route;
    private Preview preview;
    private TextView title, details, status;
    private Button pick, send;
    private int generation;

    private int dp(float d) { return Math.round(d*getResources().getDisplayMetrics().density); }
    private LinearLayout.LayoutParams row(int height,int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1,height);
        p.topMargin=dp(top);
        return p;
    }
    private TextView label(LinearLayout parent,String text,int size,int color,int margin) {
        TextView view = new TextView(this);
        view.setText(text); view.setTextSize(size); view.setTextColor(color);
        parent.addView(view,row(-2,margin));
        return view;
    }
    private Button button(LinearLayout parent,String text,boolean primary) {
        Button b = new Button(this);
        b.setText(text); b.setTextSize(17); b.setAllCaps(false);
        b.setTextColor(primary?PANEL:WHITE);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(30)); bg.setColor(primary?GREEN:PANEL);
        b.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x447f9c93),bg,null));
        parent.addView(b,row(dp(58),12));
        return b;
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(24),dp(28),dp(24),dp(22));
        scroll.addView(layout);
        scroll.setOnApplyWindowInsetsListener((v,insets) -> {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom);
            return insets;
        });
        getWindow().setDecorFitsSystemWindows(false);
        setContentView(scroll);
        TextView brand=label(layout,"ТРОПА",15,GREEN,0);
        brand.setLetterSpacing(0.19f);
        brand.setTypeface(Typeface.DEFAULT_BOLD);
        title=label(layout,"",31,WHITE,20);
        title.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        title.setMaxLines(2); title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        details=label(layout,"",17,GRAY,6);
        preview=new Preview(this);
        preview.setMinimumHeight(dp(215));
        LinearLayout.LayoutParams params=row(dp(215),24);
        params.weight=1;
        layout.addView(preview,params);
        status=label(layout,"",16,GRAY,18);
        status.setMinLines(2);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        send=button(layout,"На часы",true);
        send.setOnClickListener(v -> transmit());
        pick=button(layout,"Выбрать GPX",false);
        pick.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(i,1);
        });
        work.execute(() -> {
            Route saved=Store.read(this);
            runOnUiThread(() -> { if (!isDestroyed() && generation==0) { route=saved; display(); } });
        });
        display();
        if (state==null) accept(getIntent());
    }
    @Override protected void onNewIntent(Intent incoming) {
        super.onNewIntent(incoming);
        accept(incoming);
    }

    private void accept(Intent i) {
        if (Intent.ACTION_SEND.equals(i.getAction())) {
            Uri uri=i.getParcelableExtra(Intent.EXTRA_STREAM);
            if (uri==null && i.getClipData()!=null && i.getClipData().getItemCount()>0)
                uri=i.getClipData().getItemAt(0).getUri();
            load(uri);
        } else if (Intent.ACTION_VIEW.equals(i.getAction())) load(i.getData());
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if (request==1 && result==RESULT_OK && data!=null) load(data.getData());
    }

    private String points(int n) {
        String unit = n%100>=11 && n%100<=14 ? "точек" : n%10==1 ? "точка" :
                n%10>=2 && n%10<=4 ? "точки" : "точек";
        return n+" "+unit;
    }

    private void display() {
        boolean empty=route==null;
        title.setText(empty?"Маршрут на часы":route.name);
        details.setText(empty?"Открой трек из любой карты":Route.distance(route.length)+"   ·   "+points(route.size));
        send.setVisibility(empty?View.GONE:View.VISIBLE);
        pick.setText(empty?"Выбрать GPX":"Другой GPX");
        preview.invalidate();
        busy(false);
        message(empty?"В карте нажми «Поделиться» и выбери «На часы» или открой файл здесь."
                :"Новый трек заменит предыдущий на часах.",GRAY);
    }

    private void message(String text,int color) { status.setText(text); status.setTextColor(color); }

    private void busy(boolean value) {
        send.setEnabled(!value);
        pick.setEnabled(!value);
        send.setAlpha(value?.55f:1f);
        pick.setAlpha(value?.55f:1f);
    }

    private void load(Uri uri) {
        if (uri==null || !"content".equals(uri.getScheme())) {
            message("Выбери файл GPX в памяти телефона",AMBER);
            return;
        }
        int id=++generation;
        busy(true);
        message("Читаю маршрут…",GRAY);
        work.execute(() -> {
            try {
                String file="Маршрут";
                ContentResolver cr=getContentResolver();
                try (Cursor c=cr.query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)) {
                    if (c!=null && c.moveToFirst() && !c.isNull(0)) file=c.getString(0);
                } catch (RuntimeException ignored) {}
                Route loaded;
                try (InputStream stream=cr.openInputStream(uri)) { loaded=Gpx.read(stream,file); }
                Store.save(this,loaded.encode());
                runOnUiThread(() -> {
                    if (isDestroyed() || id!=generation) return;
                    route=loaded;
                    display();
                });
            } catch (Exception e) {
                String reason=e instanceof IllegalArgumentException && e.getMessage()!=null ?
                        e.getMessage() : "Не удалось открыть трек. Выбери файл GPX";
                runOnUiThread(() -> {
                    if (isDestroyed() || id!=generation) return;
                    busy(false);
                    message(reason,AMBER);
                });
            }
        });
    }

    private void transmit() {
        if (route==null) return;
        int id=++generation;
        Route selected=route;
        busy(true);
        message("Передаю маршрут на часы…",ICE);
        work.execute(() -> {
            String error=null;
            try {
                Send.route(this,selected.encode());
            } catch (Exception e) {
                error=e instanceof IllegalStateException ? e.getMessage() :
                        "Нет подтверждения. Открой «Тропу» на часах и повтори отправку";
            }
            String problem=error;
            runOnUiThread(() -> {
                if (isDestroyed() || id!=generation) return;
                busy(false);
                message(problem==null?"Сохранено на часах. Для начала похода нажми «Старт» на часах.":problem,
                        problem==null?GREEN:AMBER);
            });
        });
    }

    final class Preview extends View {
        final RectF panel=new RectF();
        final Path path=new Path();
        Preview(Context c) { super(c); }
        @Override public void onDraw(Canvas c) {
            float w=getWidth(), h=getHeight();
            panel.set(0,0,w,h);
            c.drawRoundRect(panel,dp(26),dp(26),fill(0xff10201d));
            for (float x=w*.5f%dp(26)+dp(12);x<w-dp(12);x+=dp(26))
                for (float y=h*.5f%dp(26)+dp(12);y<h-dp(12);y+=dp(26))
                    c.drawCircle(x,y,dp(1),fill(0xff294039));
            if (route!=null) {
                float margin=dp(38);
                panel.inset(margin,margin);
                preview(c,route,panel,dp(3.5f));
            } else {
                float k=Math.min(w,h)/240;
                c.save(); c.translate(w*.5f,h*.5f); c.scale(k,k);
                c.drawRoundRect(-32,-100,32,100,18,18,fill(0xff233a35));
                c.drawCircle(0,0,70,fill(0xff426058));
                c.drawCircle(0,0,66,fill(0xff070e0d));
                path.rewind();
                path.moveTo(-26,58); path.lineTo(-14,38); path.lineTo(-29,21);
                path.lineTo(22,-18); path.lineTo(12,-36); path.lineTo(35,-52);
                c.drawPath(path,pen(GREEN,4));
                arrow(c,-4,2,16,50);
                c.restore();
            }
        }
    }
}
