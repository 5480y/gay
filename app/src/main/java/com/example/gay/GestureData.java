package com.example.gay;

import java.util.ArrayList;
import java.util.List;

final class GestureData {
    static final class Point {
        final float x;
        final float y;
        final long time;

        Point(float x, float y, long time) {
            this.x = x;
            this.y = y;
            this.time = time;
        }
    }

    final List<Point> points = new ArrayList<>();
}
