package io.github.raj45681.monopolyodisha;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

final class LaunchScreen extends FrameLayout {
    private static final int CREAM = 0xfffff4d8;
    private static final int BRICK = 0xffa53825;
    private static final int ESPRESSO = 0xff4c2118;

    private final ImageView map;
    private final ImageView logo;
    private final RollingDice dice;
    private final TextView status;
    private final Button retry;

    LaunchScreen(Context context, Runnable onRetry) {
        super(context);
        map = new ImageView(context);
        map.setImageResource(R.drawable.odisha_launch_map);
        map.setScaleType(ImageView.ScaleType.CENTER_CROP);
        map.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(map, new LayoutParams(-1, -1));

        LinearLayout content = new LinearLayout(context);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(18), dp(10), dp(18), dp(10));
        addView(content, new LayoutParams(-1, -2, Gravity.CENTER));

        logo = new ImageView(context);
        logo.setImageResource(R.drawable.monopoly_odisha_logo);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        logo.setContentDescription(context.getString(R.string.app_name));
        content.addView(logo, new LinearLayout.LayoutParams(-1, 0));

        dice = new RollingDice(context);
        LinearLayout.LayoutParams diceSize = new LinearLayout.LayoutParams(dp(90), dp(47));
        diceSize.topMargin = dp(14);
        content.addView(dice, diceSize);

        status = new TextView(context);
        status.setTextSize(14);
        status.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        status.setMaxWidth(dp(290));
        status.setGravity(Gravity.CENTER);
        status.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        LinearLayout.LayoutParams textSize = new LinearLayout.LayoutParams(-2, -2);
        textSize.topMargin = dp(8);
        content.addView(status, textSize);

        retry = new Button(context);
        retry.setAllCaps(false);
        retry.setMinHeight(dp(48));
        retry.setText(R.string.try_again);
        retry.setTextColor(CREAM);
        retry.setPadding(dp(22), dp(8), dp(22), dp(8));
        GradientDrawable tile = new GradientDrawable();
        tile.setColor(BRICK);
        tile.setCornerRadius(dp(11));
        tile.setStroke(dp(2), ESPRESSO);
        retry.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44fff4d8), tile, null));
        retry.setOnClickListener(view -> onRetry.run());
        LinearLayout.LayoutParams retrySize = new LinearLayout.LayoutParams(-2, -2);
        retrySize.topMargin = dp(14);
        content.addView(retry, retrySize);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int availableWidth = Math.min(dp(440), MeasureSpec.getSize(widthSpec) - dp(36));
        int maxHeight = Math.round(MeasureSpec.getSize(heightSpec) * 0.55f);
        logo.getLayoutParams().height = Math.max(0, Math.min(availableWidth * 2 / 3, maxHeight));
        super.onMeasure(widthSpec, heightSpec);
    }

    void setPalette(int background, int ink, boolean light) {
        setBackgroundColor(background);
        map.setImageAlpha(light ? 43 : 51);
        status.setTextColor(ink);
    }

    void showLoading() {
        show(R.string.loading_game, true);
    }

    void showFailure() {
        show(R.string.load_failed, false);
    }

    private void show(int message, boolean loading) {
        animate().cancel();
        setAlpha(1f);
        dice.setVisibility(loading ? VISIBLE : GONE);
        status.setText(message);
        retry.setVisibility(loading ? GONE : VISIBLE);
        setVisibility(VISIBLE);
    }

    void dismiss() {
        if (getVisibility() != VISIBLE) return;
        if (ValueAnimator.areAnimatorsEnabled()) {
            animate().alpha(0f).setDuration(180).withEndAction(() -> setVisibility(GONE)).start();
        } else setVisibility(GONE);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static final class RollingDice extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final ValueAnimator roll = ValueAnimator.ofFloat(0f, 1f);
        private final float density;
        private float phase;

        RollingDice(Context context) {
            super(context);
            density = getResources().getDisplayMetrics().density;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            roll.setDuration(1200);
            roll.setRepeatCount(ValueAnimator.INFINITE);
            roll.setInterpolator(new LinearInterpolator());
            roll.addUpdateListener(animation -> {
                phase = (float) animation.getAnimatedValue();
                invalidate();
            });
        }

        @Override
        public void onVisibilityAggregated(boolean visible) {
            super.onVisibilityAggregated(visible);
            if (!visible || !ValueAnimator.areAnimatorsEnabled()) roll.cancel();
            else if (!roll.isStarted()) roll.start();
        }

        @Override
        protected void onDetachedFromWindow() {
            roll.cancel();
            super.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            canvas.save();
            canvas.translate(getWidth() / 2f, getHeight() / 2f);
            canvas.scale(density, density);
            drawDie(canvas, -16f, -13f, phase, CREAM, ESPRESSO, false);
            drawDie(canvas, 16f, 13f, phase + 0.4f, BRICK, CREAM, true);
            canvas.restore();
        }

        private void drawDie(Canvas canvas, float x, float angle, float time, int face, int pip, boolean four) {
            float bob = (float) Math.sin(2 * Math.PI * time);
            canvas.save();
            canvas.translate(x, 2f - 4f * bob);
            canvas.rotate(angle + 8f * bob);
            paint.setColor(ESPRESSO);
            canvas.drawRoundRect(-12f, -11f, 12f, 14f, 5f, 5f, paint);
            paint.setColor(face);
            canvas.drawRoundRect(-10.5f, -10f, 10.5f, 10.5f, 3.5f, 3.5f, paint);
            paint.setColor(pip);
            canvas.drawCircle(-4.6f, -4.6f, 1.7f, paint);
            canvas.drawCircle(4.6f, 4.6f, 1.7f, paint);
            if (four) {
                canvas.drawCircle(-4.6f, 4.6f, 1.7f, paint);
                canvas.drawCircle(4.6f, -4.6f, 1.7f, paint);
            } else canvas.drawCircle(0, 0, 1.7f, paint);
            canvas.restore();
        }
    }
}
