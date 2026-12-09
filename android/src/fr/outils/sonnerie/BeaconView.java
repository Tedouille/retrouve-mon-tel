package fr.outils.sonnerie;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Ondes concentriques qui partent du centre, comme un phare. */
public class BeaconView extends View {
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint core = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float phase;
    private final ValueAnimator anim;

    public BeaconView(Context c) {
        super(c);
        ring.setStyle(Paint.Style.STROKE);
        ring.setColor(Ui.BEAM);
        ring.setStrokeWidth(Ui.dp(c, 3));
        core.setColor(Ui.BEAM);
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(1600);
        anim.setRepeatCount(ValueAnimator.INFINITE);
        anim.setInterpolator(new LinearInterpolator());
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) {
                phase = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
    }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); anim.start(); }
    @Override protected void onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow(); }

    @Override
    protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float max = Math.min(cx, cy);
        float r0 = max * 0.28f;
        for (int i = 0; i < 3; i++) {
            float p = (phase + i / 3f) % 1f;
            ring.setAlpha((int) (255 * (1 - p)));
            c.drawCircle(cx, cy, r0 + (max - r0) * p, ring);
        }
        c.drawCircle(cx, cy, r0, core);
    }
}
