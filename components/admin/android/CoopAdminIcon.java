package me.nillerusr;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

/** Small line icons for the landscape administration rail. */
final class CoopAdminIcon extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int size;
    private final int section;
    private final Path path = new Path();

    CoopAdminIcon(int section, int size) {
        this.section = section;
        this.size = size;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.8f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override public int getIntrinsicWidth() { return size; }
    @Override public int getIntrinsicHeight() { return size; }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }

    @Override public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override public void setColorFilter(ColorFilter filter) {
        paint.setColorFilter(filter);
        invalidateSelf();
    }

    @Override public void setTint(int color) {
        paint.setColor(color);
        invalidateSelf();
    }

    @Override public void draw(Canvas canvas) {
        canvas.save();
        canvas.translate(getBounds().left, getBounds().top);
        canvas.scale(getBounds().width() / 24f, getBounds().height() / 24f);
        switch (section) {
            case 0:
                canvas.drawLine(5, 20, 5, 13, paint);
                canvas.drawLine(12, 20, 12, 9, paint);
                canvas.drawLine(19, 20, 19, 4, paint);
                break;
            case 1:
                canvas.drawCircle(9, 7, 3, paint);
                lines(canvas, 3, 21, 3, 18, 5, 15, 13, 15, 15, 18, 15, 21);
                canvas.drawArc(14, 4, 20, 10, -85, 175, false, paint);
                lines(canvas, 17, 15, 20, 16, 21, 19, 21, 21);
                break;
            case 2:
                lines(canvas, 12, 3, 20, 6, 19, 14, 16, 18, 12, 22, 8, 18, 5, 14, 4, 6, 12, 3);
                lines(canvas, 8, 12, 11, 15, 16, 9);
                break;
            case 3:
                canvas.drawArc(4, 4, 20, 20, 180, 180, false, paint);
                canvas.drawRoundRect(3, 11, 7, 17, 1, 1, paint);
                canvas.drawRoundRect(17, 11, 21, 17, 1, 1, paint);
                lines(canvas, 18, 17, 17, 20, 12, 20);
                break;
            case 4:
                lines(canvas, 3, 9, 9, 9, 20, 4, 20, 18, 9, 14, 3, 14, 3, 9);
                lines(canvas, 7, 14, 8, 20, 12, 20, 10, 14);
                break;
            default:
                lines(canvas, 15, 3, 20, 3, 16, 7, 17, 10, 21, 6, 21, 11, 18, 14,
                        14, 14, 7, 21, 4, 21, 3, 18, 10, 11, 10, 7, 15, 3);
        }
        canvas.restore();
    }

    private void lines(Canvas canvas, float... points) {
        path.reset();
        path.moveTo(points[0], points[1]);
        for (int index = 2; index < points.length; index += 2) {
            path.lineTo(points[index], points[index + 1]);
        }
        canvas.drawPath(path, paint);
    }
}
