package io.github.raj45681.monopolyodisha;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

@SuppressLint("ViewConstructor") // The host supplies a glyph and theme color in code.
final class GameGlyph extends View {
    static final int BACK = 0;
    static final int NEXT = 1;
    static final int DICE = 2;
    static final int INVITE = 3;

    private final int kind;
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    GameGlyph(Context context, int kind, int color) {
        super(context);
        this.kind = kind;
        stroke.setColor(color);
        stroke.setStrokeWidth(1.65f);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        stroke.setStyle(Paint.Style.STROKE);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float size = Math.min(Math.min(getWidth(), getHeight()), 26 * getResources().getDisplayMetrics().density);
        canvas.save();
        canvas.translate((getWidth() - size) / 2, (getHeight() - size) / 2);
        canvas.scale(size / 24, size / 24);
        path.reset();
        switch (kind) {
            case BACK -> {
                path.moveTo(15, 5);
                path.lineTo(8, 12);
                path.lineTo(15, 19);
                canvas.drawPath(path, stroke);
            }
            case NEXT -> {
                path.moveTo(9, 6);
                path.lineTo(15, 12);
                path.lineTo(9, 18);
                canvas.drawPath(path, stroke);
            }
            case DICE -> {
                canvas.save();
                canvas.rotate(-9, 12, 12);
                canvas.drawRoundRect(4, 4, 20, 20, 3.1f, 3.1f, stroke);
                stroke.setStyle(Paint.Style.FILL);
                canvas.drawCircle(8.4f, 8.4f, 1.15f, stroke);
                canvas.drawCircle(12, 12, 1.15f, stroke);
                canvas.drawCircle(15.6f, 15.6f, 1.15f, stroke);
                stroke.setStyle(Paint.Style.STROKE);
                canvas.restore();
            }
            case INVITE -> {
                path.moveTo(3, 7);
                path.lineTo(21, 7);
                path.lineTo(21, 10);
                path.cubicTo(17, 10, 17, 14, 21, 14);
                path.lineTo(21, 17);
                path.lineTo(3, 17);
                path.lineTo(3, 14);
                path.cubicTo(7, 14, 7, 10, 3, 10);
                path.close();
                canvas.drawPath(path, stroke);
                canvas.drawLine(13, 9.7f, 13, 10.3f, stroke);
                canvas.drawLine(13, 13.6f, 13, 14.2f, stroke);
            }
        }
        canvas.restore();
    }
}
