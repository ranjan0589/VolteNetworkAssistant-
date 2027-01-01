package com.voltenetworkassistant.cellularspeed;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/** Decorative gauge. Its value comes from the completed download measurement. */
public final class SpeedGaugeView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds = new RectF();
    private final float density;
    private double speed;
    private boolean running;

    public SpeedGaugeView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
    }

    public void setSpeed(double value) {
        speed = Double.isFinite(value) ? Math.max(0, value) : 0;
        invalidate();
    }

    public void setRunning(boolean value) {
        running = value;
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float cx = getWidth() / 2f;
        float cy = getHeight() * 0.61f;
        float radius = Math.min(getWidth() * 0.40f, getHeight() * 0.48f);
        if (radius <= 0) return;
        bounds.set(cx - radius, cy - radius, cx + radius, cy + radius);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(7 * density);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(0x3358B9DC);
        canvas.drawArc(bounds, 155, 230, false, paint);
        double scale = speed <= 10 ? 10 : speed <= 50 ? 50 : speed <= 100 ? 100 :
                speed <= 300 ? 300 : speed <= 1000 ? 1000 : Math.max(2500, speed);
        float sweep = (float) (230 * Math.min(1, speed / scale));
        float start = 155;
        if (running) {
            start += (android.os.SystemClock.uptimeMillis() % 1800L) / 1800f * 185;
            sweep = 45;
        }
        if (sweep > 0) {
            paint.setShader(new LinearGradient(cx - radius, cy, cx + radius, cy,
                    0xFF56E4D4, 0xFF69A8FF, Shader.TileMode.CLAMP));
            canvas.drawArc(bounds, start, sweep, false, paint);
            paint.setShader(null);
        }
        paint.setStrokeWidth(1.5f * density);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(0x807EC5E1);
        for (int i = 0; i <= 20; i++) {
            double angle = Math.toRadians(155 + i * 230.0 / 20);
            float inner = radius + 8 * density;
            float outer = inner + (i % 5 == 0 ? 5 : 2) * density;
            canvas.drawLine(cx + inner * (float) Math.cos(angle), cy + inner * (float) Math.sin(angle),
                    cx + outer * (float) Math.cos(angle), cy + outer * (float) Math.sin(angle), paint);
        }
        if (running) postInvalidateOnAnimation();
    }
}
