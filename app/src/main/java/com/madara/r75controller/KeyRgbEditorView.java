package com.madara.r75controller;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import java.util.Arrays;

/** Visual per-key RGB designer. It edits a local preview only until the
 * keyboard firmware's per-key RGB transport has been positively identified. */
public class KeyRgbEditorView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int[] colors = new int[75];
    private final String[] labels = {
        "Esc","1","2","3","4","5","6","7","8","9","0","-","=","⌫","Del",
        "Tab","Q","W","E","R","T","Y","U","I","O","P","[","]","\\","Pg",
        "Caps","A","S","D","F","G","H","J","K","L",";","'","Enter","Home","End",
        "Shift","Z","X","C","V","B","N","M",",",".","/","Shift","↑","PgU","PgD",
        "Ctrl","Win","Alt","Space","Alt","Fn","Menu","Ctrl","←","↓","→","Ins",""
    };
    private final int[] palette = {
        Color.WHITE, Color.BLACK, Color.RED, 0xFFFF7A00, Color.YELLOW,
        Color.GREEN, Color.CYAN, Color.BLUE, 0xFF8A2BE2, Color.MAGENTA,
        0xFFFF69B4, 0xFF00A884
    };
    private int selectedColor = Color.CYAN;
    private int selectedKey = 0;
    private float brightness = 1f;
    private float wheelCx, wheelCy, wheelRadius;
    private float keyboardTop, keyboardBottom;
    private final RectF[] keyRects = new RectF[75];

    public KeyRgbEditorView(Context context) {
        super(context);
        Arrays.fill(colors, 0xFF202630);
        for (int i = 0; i < keyRects.length; i++) keyRects[i] = new RectF();
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        setClickable(true);
        setFocusable(true);
    }

    public int[] getKeyColors() { return colors.clone(); }
    public int getSelectedColor() { return selectedColor; }
    public void setKeyColors(int[] saved) {
        if (saved != null && saved.length == colors.length) {
            System.arraycopy(saved, 0, colors, 0, colors.length);
            invalidate();
        }
    }
    public void setBrightness(float value) {
        brightness = Math.max(0f, Math.min(1f, value));
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float scale = w / 720f;
        canvas.save();
        canvas.scale(scale, scale);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF10151D);
        canvas.drawRoundRect(0, 0, 720, 700, 24, 24, paint);

        paint.setColor(Color.WHITE);
        paint.setTextSize(25);
        paint.setFakeBoldText(true);
        canvas.drawText("TOQUE NAS TECLAS PARA PINTAR", 22, 38, paint);
        paint.setFakeBoldText(false);

        String[][] rows = {
            {"Esc","1","2","3","4","5","6","7","8","9","0","-","=","⌫","Del"},
            {"Tab","Q","W","E","R","T","Y","U","I","O","P","[","]","\\","Pg"},
            {"Caps","A","S","D","F","G","H","J","K","L",";","'","Enter","Home","End"},
            {"Shift","Z","X","C","V","B","N","M",",",".","/","Shift","↑","PgU","PgD"},
            {"Ctrl","Win","Alt","Space","Alt","Fn","Menu","Ctrl","←","↓","→","Ins","","",""}
        };
        float left = 18, top = 62, gap = 5, keyH = 49, keyW = (684 - gap * 14) / 15f;
        int index = 0;
        for (int r = 0; r < 5; r++) {
            float x = left;
            for (int c = 0; c < 15; c++) {
                if (index >= 75) break;
                float width = keyW;
                String label = rows[r][c];
                if (r == 4 && c == 3) width = keyW * 3.2f + gap * 2;
                else if ((r == 0 && c == 13) || (r == 2 && c == 12) || (r == 3 && (c == 0 || c == 11))) width = keyW * 1.45f;
                RectF rect = keyRects[index];
                rect.set(x, top + r * (keyH + gap), x + width, top + r * (keyH + gap) + keyH);
                paint.setColor(colors[index]);
                canvas.drawRoundRect(rect, 7, 7, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(index == selectedKey ? 4 : 1.5f);
                paint.setColor(index == selectedKey ? 0xFFFFFFFF : 0xFF657080);
                canvas.drawRoundRect(rect, 7, 7, paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setTextSize(label.length() > 4 ? 12 : 16);
                paint.setColor(contrast(colors[index]));
                canvas.drawText(label, rect.left + 6, rect.centerY() + 5, paint);
                x += width + gap;
                index++;
            }
        }
        keyboardTop = top;
        keyboardBottom = top + 5 * (keyH + gap);

        paint.setColor(Color.WHITE);
        paint.setTextSize(22);
        canvas.drawText("ROleta de cores • arraste para escolher e misturar", 22, 360, paint);
        wheelCx = 190; wheelCy = 510; wheelRadius = 128;
        for (int radius = 10; radius <= 128; radius += 4) {
            float sat = Math.min(1f, radius / 128f);
            for (int a = 0; a < 360; a += 3) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(4.5f);
                paint.setColor(Color.HSVToColor(new float[]{a, sat, brightness}));
                canvas.drawArc(wheelCx - radius, wheelCy - radius,
                        wheelCx + radius, wheelCy + radius,
                        a, 3.5f, false, paint);
            }
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(selectedColor);
        canvas.drawCircle(190, 510, 47, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(4);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(190, 510, 47, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(18);
        paint.setColor(Color.WHITE);
        canvas.drawText(String.format("#%06X", selectedColor & 0xFFFFFF), 350, 485, paint);
        canvas.drawText("Paletas rápidas", 350, 525, paint);
        for (int i = 0; i < palette.length; i++) {
            float x = 365 + (i % 6) * 48;
            float y = 555 + (i / 6) * 48;
            paint.setColor(palette[i]);
            canvas.drawCircle(x, y, 17, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2);
            paint.setColor(Color.WHITE);
            canvas.drawCircle(x, y, 17, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        paint.setColor(0xFFB8C4D4);
        paint.setTextSize(17);
        canvas.drawText("Cor selecionada: tecla " + (selectedKey + 1), 350, 660, paint);
        canvas.restore();
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action != MotionEvent.ACTION_DOWN
                && action != MotionEvent.ACTION_MOVE
                && action != MotionEvent.ACTION_UP) {
            return true;
        }

        // Keep the parent ScrollView from stealing a gesture while the user paints.
        if (getParent() != null) {
            getParent().requestDisallowInterceptTouchEvent(action != MotionEvent.ACTION_UP);
        }

        float scale = getWidth() / 720f;
        if (scale <= 0f) return true;
        float x = event.getX() / scale;
        float y = event.getY() / scale;

        // Paint a key immediately on touch-down; dragging paints consecutive keys.
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            for (int i = 0; i < keyRects.length; i++) {
                if (keyRects[i].contains(x, y)) {
                    selectedKey = i;
                    colors[i] = selectedColor;
                    invalidate();
                    return true;
                }
            }

            float dx = x - wheelCx;
            float dy = y - wheelCy;
            float distance = (float) Math.sqrt(dx * dx + dy * dy);
            if (distance <= wheelRadius + 8 && distance >= 8) {
                float hue = (float) Math.toDegrees(Math.atan2(dy, dx));
                if (hue < 0) hue += 360;
                float saturation = Math.min(1f, distance / wheelRadius);
                selectedColor = Color.HSVToColor(new float[]{hue, saturation, brightness});
                invalidate();
                return true;
            }

            for (int i = 0; i < palette.length; i++) {
                float px = 365 + (i % 6) * 48;
                float py = 555 + (i / 6) * 48;
                float ddx = x - px;
                float ddy = y - py;
                if (ddx * ddx + ddy * ddy <= 24 * 24) {
                    selectedColor = palette[i];
                    invalidate();
                    return true;
                }
            }
        }

        if (action == MotionEvent.ACTION_UP && getParent() != null) {
            getParent().requestDisallowInterceptTouchEvent(false);
        }
        return true;
    }

    private int contrast(int color) {
        double luminance = (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color));
        return luminance > 145 ? Color.BLACK : Color.WHITE;
    }
}
