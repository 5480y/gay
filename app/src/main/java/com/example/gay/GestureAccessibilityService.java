package com.example.gay;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

public final class GestureAccessibilityService extends AccessibilityService {
    private static final String TAG = "GestureReplay";
    private static GestureAccessibilityService instance;

    private final Queue<Playback> queue = new ArrayDeque<>();
    private Playback current;
    private boolean dispatching;

    private static final class Playback {
        final List<GestureData> gestures;
        final Runnable onComplete;
        int index;

        Playback(List<GestureData> gestures, Runnable onComplete) {
            this.gestures = gestures;
            this.onComplete = onComplete;
        }
    }

    static boolean replay(List<GestureData> gestures, Runnable onComplete) {
        GestureAccessibilityService service = instance;
        if (service == null || gestures.isEmpty()) {
            return false;
        }
        service.queue.add(new Playback(new ArrayList<>(gestures), onComplete));
        service.dispatchNext();
        return true;
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {}

    @Override
    public void onInterrupt() {
        queue.clear();
        current = null;
        dispatching = false;
    }

    @Override
    public void onDestroy() {
        if (instance == this) {
            instance = null;
        }
        queue.clear();
        current = null;
        super.onDestroy();
    }

    private void dispatchNext() {
        if (dispatching) {
            return;
        }
        if (current == null) {
            current = queue.poll();
        }
        if (current == null) {
            return;
        }
        if (current.index >= current.gestures.size()) {
            Runnable onComplete = current.onComplete;
            current = null;
            if (onComplete != null) {
                onComplete.run();
            }
            dispatchNext();
            return;
        }

        GestureData gesture = current.gestures.get(current.index++);
        GestureDescription description = toGestureDescription(gesture);
        dispatching = true;
        boolean accepted = dispatchGesture(description, new GestureResultCallback() {
            @Override
            public void onCompleted(GestureDescription completedGesture) {
                dispatching = false;
                dispatchNext();
            }

            @Override
            public void onCancelled(GestureDescription cancelledGesture) {
                dispatching = false;
                Toast.makeText(GestureAccessibilityService.this,
                        "手势执行被系统取消", Toast.LENGTH_SHORT).show();
                dispatchNext();
            }
        }, null);
        if (!accepted) {
            dispatching = false;
            Log.e(TAG, "Android rejected a gesture dispatch request");
            Toast.makeText(this, "系统未接受手势执行请求", Toast.LENGTH_SHORT).show();
            dispatchNext();
        }
    }

    private GestureDescription toGestureDescription(GestureData gesture) {
        GestureData.Point first = gesture.points.get(0);
        Path path = new Path();
        path.moveTo(first.x, first.y);
        for (int i = 1; i < gesture.points.size(); i++) {
            GestureData.Point point = gesture.points.get(i);
            path.lineTo(point.x, point.y);
        }
        if (gesture.points.size() == 1) {
            path.lineTo(first.x + 1, first.y);
        }
        long duration = gesture.points.get(gesture.points.size() - 1).time;
        duration = Math.max(1, Math.min(60_000, duration));
        GestureDescription.StrokeDescription stroke =
                new GestureDescription.StrokeDescription(path, 0, duration);
        return new GestureDescription.Builder().addStroke(stroke).build();
    }
}
