
package com.example.expensetracker;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import java.util.Map;

public class PieChartView extends View {

    private Map<String, Double> expenses;
    private Paint paint;

    private int[] colors = {
            0xFF2563EB,
            0xFF16A34A,
            0xFFEA580C,
            0xFF9333EA,
            0xFFDC2626
    };

    public PieChartView(Context context,
                        Map<String, Double> expenses) {
        super(context);

        this.expenses = expenses;
        paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        if (expenses == null || expenses.isEmpty()) {
            return;
        }

        float total = 0;

        for (double value : expenses.values()) {
            total += value;
        }

        if (total <= 0) {
            return;
        }

        float density = getResources()
                .getDisplayMetrics().density;

        float size = Math.min(
                getWidth() - 40 * density,
                140 * density
        );

        float left = (getWidth() - size) / 2;
        float top = 5 * density;

        RectF rect = new RectF(
                left, top, left + size, top + size
        );

        float startAngle = -90;
        int index = 0;

        for (double value : expenses.values()) {

            float sweepAngle =
                    (float) (value / total * 360);

            paint.setColor(colors[index % colors.length]);

            canvas.drawArc(
                    rect,
                    startAngle,
                    sweepAngle,
                    true,
                    paint
            );

            startAngle += sweepAngle;
            index++;
        }

        // Draw category names and percentages
        float legendY = size + 30 * density;
        index = 0;

        paint.setTextSize(14 * density);
        paint.setColor(0xFF172554);

        for (Map.Entry<String, Double> entry :
                expenses.entrySet()) {

            float percentage =
                    (float) (entry.getValue() / total * 100);

            paint.setColor(colors[index % colors.length]);

            canvas.drawRect(
                    20 * density,
                    legendY - 10 * density,
                    32 * density,
                    legendY + 2 * density,
                    paint
            );

            paint.setColor(0xFF172554);

            String text = String.format(
                    java.util.Locale.getDefault(),
                    "%s - %.1f%% (₹ %.2f)",
                    entry.getKey(),
                    percentage,
                    entry.getValue()
            );

            canvas.drawText(
                    text,
                    42 * density,
                    legendY,
                    paint
            );

            legendY += 25 * density;
            index++;
        }
    }
}
