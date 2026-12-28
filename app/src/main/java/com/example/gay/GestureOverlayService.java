package com.example.gay;

import android.app.Service;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Collections;

public final class GestureOverlayService extends Service {
    private WindowManager windowManager;
    private View controlPanel;
    private CaptureView captureView;
    private TextView status;
    private boolean panelAttached;
    private boolean captureAttached;

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "stop".equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "尚未授予悬浮窗权限", Toast.LENGTH_LONG).show();
            stopSelf();
            return START_NOT_STICKY;
        }
        showControlPanel();
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        removeCaptureView();
        removeControlPanel();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void showControlPanel() {
        if (panelAttached || captureAttached) {
            return;
        }
        int padding = dp(6);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(padding, padding, padding, padding);
        panel.setBackgroundColor(0xEE202124);

        status = new TextView(this);
        status.setTextColor(Color.WHITE);
        status.setText("手势回放控制");
        status.setPadding(dp(4), dp(4), dp(4), dp(4));
        panel.addView(status);

        addPanelButton(panel, "录制手势", view -> startCapture());
        addPanelButton(panel, "执行已录制手势", view -> replaySavedGestures());
        addPanelButton(panel, "清除手势", view -> clearGestures());
        addPanelButton(panel, "关闭控制条", view -> stopSelf());
        controlPanel = panel;

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = dp(12);
        params.y = dp(72);
        windowManager.addView(panel, params);
        panelAttached = true;
    }

    private void addPanelButton(LinearLayout panel, String label, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(label);
        button.setOnClickListener(listener);
        panel.addView(button);
    }

    private void startCapture() {
        if (captureAttached) {
            return;
        }
        removeControlPanel();
        captureView = new CaptureView();
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        windowManager.addView(captureView, params);
        captureAttached = true;
        Toast.makeText(this, "录制已开始：手势会立即转发到屏幕", Toast.LENGTH_SHORT).show();
    }

    private void stopCapture() {
        removeCaptureView();
        showControlPanel();
    }

    private void replaySavedGestures() {
        List<GestureData> gestures = GestureStore.load(this);
        if (gestures.isEmpty()) {
            Toast.makeText(this, "还没有录制手势", Toast.LENGTH_SHORT).show();
            return;
        }
        status.setText("正在执行 " + gestures.size() + " 个手势");
        boolean accepted = GestureAccessibilityService.replay(gestures, () -> {
            if (status != null) {
                status.setText("执行完成");
            }
            Toast.makeText(this, "手势执行完成", Toast.LENGTH_SHORT).show();
        });
        if (!accepted) {
            status.setText("无障碍服务未就绪");
            Toast.makeText(this, "请先启用无障碍手势服务", Toast.LENGTH_LONG).show();
        }
    }

    private void clearGestures() {
        GestureStore.clear(this);
        status.setText("已清除手势");
        Toast.makeText(this, "已清除已保存手势", Toast.LENGTH_SHORT).show();
    }

    private void removeCaptureView() {
        if (captureAttached && captureView != null) {
            windowManager.removeView(captureView);
        }
        captureAttached = false;
        captureView = null;
    }

    private void removeControlPanel() {
        if (panelAttached && controlPanel != null) {
            windowManager.removeView(controlPanel);
        }
        panelAttached = false;
        controlPanel = null;
        status = null;
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private final class CaptureView extends View {
        private static final int MAX_POINTS = 2000;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final GestureData currentGesture = new GestureData();
        private long downTime;
        private long lastSampleTime;
        private boolean tracking;
        private boolean cancelled;
        private final float toolbarHeight = dp(64);
        private final float stopButtonWidth = dp(112);

        CaptureView() {
            super(GestureOverlayService.this);
            setBackgroundColor(Color.TRANSPARENT);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            paint.setColor(0x24000000);
            canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
            paint.setColor(0xEE202124);
            canvas.drawRect(0, 0, getWidth(), toolbarHeight, paint);
            paint.setColor(Color.WHITE);
            paint.setTextSize(dp(15));
            canvas.drawText("录制中 · 单指手势会被捕获并转发", dp(12), dp(39), paint);
            float left = Math.max(dp(8), getWidth() - stopButtonWidth - dp(8));
            RectF button = new RectF(left, dp(10), getWidth() - dp(8), toolbarHeight - dp(10));
            paint.setColor(0xFFB3261E);
            canvas.drawRoundRect(button, dp(8), dp(8), paint);
            paint.setColor(Color.WHITE);
            paint.setTextSize(dp(14));
            canvas.drawText("结束录制", left + dp(13), dp(39), paint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            float x = event.getX();
            float y = event.getY();
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN
                    && y <= toolbarHeight && x >= getWidth() - stopButtonWidth - dp(8)) {
                stopCapture();
                return true;
            }
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    currentGesture.points.clear();
                    downTime = event.getEventTime();
                    lastSampleTime = downTime;
                    tracking = true;
                    cancelled = false;
                    addPoint(event);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (tracking && event.getEventTime() - lastSampleTime >= 16) {
                        addPoint(event);
                    }
                    return tracking;
                case MotionEvent.ACTION_POINTER_DOWN:
                case MotionEvent.ACTION_POINTER_UP:
                    cancelled = true;
                    return tracking;
                case MotionEvent.ACTION_UP:
                    if (!tracking) {
                        return false;
                    }
                    addPoint(event);
                    tracking = false;
                    if (!cancelled && !currentGesture.points.isEmpty()) {
                        GestureData recorded = copy(currentGesture);
                        GestureStore.append(GestureOverlayService.this, recorded);
                        boolean accepted = GestureAccessibilityService.replay(
                                Collections.singletonList(recorded), null);
                        if (!accepted) {
                            Toast.makeText(GestureOverlayService.this,
                                    "手势已保存，但无障碍服务未能转发", Toast.LENGTH_LONG).show();
                        }
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    tracking = false;
                    cancelled = true;
                    return true;
                default:
                    return tracking;
            }
        }

        private void addPoint(MotionEvent event) {
            if (currentGesture.points.size() >= MAX_POINTS) {
                cancelled = true;
                return;
            }
            long time = Math.max(0, event.getEventTime() - downTime);
            currentGesture.points.add(new GestureData.Point(
                    event.getRawX(), event.getRawY(), time));
            lastSampleTime = event.getEventTime();
        }

        private GestureData copy(GestureData source) {
            GestureData result = new GestureData();
            result.points.addAll(source.points);
            return result;
        }
    }
}
