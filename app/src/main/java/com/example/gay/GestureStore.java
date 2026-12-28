package com.example.gay;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class GestureStore {
    private static final String TAG = "GestureStore";
    private static final String PREFS = "gesture_store";
    private static final String KEY_GESTURES = "gestures";
    private static final int MAX_GESTURES = 100;

    private GestureStore() {}

    static synchronized List<GestureData> load(Context context) {
        String encoded = preferences(context).getString(KEY_GESTURES, "[]");
        try {
            JSONArray gesturesJson = new JSONArray(encoded);
            List<GestureData> gestures = new ArrayList<>();
            for (int i = 0; i < gesturesJson.length(); i++) {
                JSONArray pointsJson = gesturesJson.getJSONArray(i);
                GestureData gesture = new GestureData();
                for (int j = 0; j < pointsJson.length(); j++) {
                    JSONArray point = pointsJson.getJSONArray(j);
                    gesture.points.add(new GestureData.Point(
                            (float) point.getDouble(0),
                            (float) point.getDouble(1),
                            point.getLong(2)));
                }
                if (!gesture.points.isEmpty()) {
                    gestures.add(gesture);
                }
            }
            return gestures;
        } catch (JSONException exception) {
            Log.e(TAG, "Saved gestures are unreadable", exception);
            throw new IllegalStateException("无法读取已保存的手势", exception);
        }
    }

    static synchronized void append(Context context, GestureData gesture) {
        List<GestureData> gestures = load(context);
        gestures.add(gesture);
        while (gestures.size() > MAX_GESTURES) {
            gestures.remove(0);
        }
        save(context, gestures);
    }

    static synchronized void clear(Context context) {
        preferences(context).edit().remove(KEY_GESTURES).apply();
    }

    private static void save(Context context, List<GestureData> gestures) {
        JSONArray gesturesJson = new JSONArray();
        for (GestureData gesture : gestures) {
            JSONArray pointsJson = new JSONArray();
            for (GestureData.Point point : gesture.points) {
                JSONArray pointJson = new JSONArray();
                pointJson.put(point.x);
                pointJson.put(point.y);
                pointJson.put(point.time);
                pointsJson.put(pointJson);
            }
            gesturesJson.put(pointsJson);
        }
        preferences(context).edit().putString(KEY_GESTURES, gesturesJson.toString()).apply();
    }

    private static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
