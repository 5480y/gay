package com.example.gay;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.HashSet;
import java.util.Set;

public final class MainActivity extends Activity {
    private TextView permissionStatus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        showScreen();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (permissionStatus != null) {
            updatePermissionStatus();
        }
    }

    private void showScreen() {
        int padding = (int) (20 * getResources().getDisplayMetrics().density);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(padding, padding, padding, padding);

        TextView title = new TextView(this);
        title.setText("手势回放");
        title.setTextSize(24);
        layout.addView(title);

        TextView explanation = new TextView(this);
        explanation.setText(
                "录制时，手势会先被透明覆盖层捕获，再转发到当前屏幕。之后可手动执行已保存的手势。");
        explanation.setTextSize(16);
        explanation.setPadding(0, padding / 2, 0, padding);
        layout.addView(explanation);

        permissionStatus = new TextView(this);
        permissionStatus.setTextSize(15);
        layout.addView(permissionStatus);

        addButton(layout, "开启悬浮窗权限", view -> {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        });
        addButton(layout, "开启无障碍手势权限", view ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        addButton(layout, "显示悬浮控制条", view -> startOverlay());

        TextView note = new TextView(this);
        note.setText("需要 Android 7.0 或更高版本。仅录制单指手势；不录制屏幕视频。");
        note.setTextSize(14);
        note.setPadding(0, padding, 0, 0);
        layout.addView(note);

        LinearLayout container = new LinearLayout(this);
        container.setGravity(Gravity.TOP);
        container.addView(layout, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(container);
        updatePermissionStatus();
    }

    private void addButton(LinearLayout layout, String label, android.view.View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(label);
        button.setOnClickListener(listener);
        layout.addView(button);
    }

    private void updatePermissionStatus() {
        String overlay = Settings.canDrawOverlays(this) ? "已授权" : "未授权";
        String accessibility = isAccessibilityServiceEnabled() ? "已授权" : "未授权";
        permissionStatus.setText("悬浮窗权限：" + overlay + "\n无障碍手势权限：" + accessibility);
    }

    private boolean isAccessibilityServiceEnabled() {
        String enabledServices = Settings.Secure.getString(
                getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabledServices == null) {
            return false;
        }
        Set<String> enabled = new HashSet<>();
        for (String service : enabledServices.split(":")) {
            enabled.add(service);
        }
        ComponentName component = new ComponentName(this, GestureAccessibilityService.class);
        return enabled.contains(component.flattenToString())
                || enabled.contains(component.flattenToShortString());
    }

    private void startOverlay() {
        if (!Settings.canDrawOverlays(this) || !isAccessibilityServiceEnabled()) {
            Toast.makeText(this, "请先开启悬浮窗和无障碍手势权限", Toast.LENGTH_LONG).show();
            updatePermissionStatus();
            return;
        }
        startService(new Intent(this, GestureOverlayService.class));
        finish();
    }
}
