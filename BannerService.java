package com.liqrace.firetvmessagebanner;

import android.app.Service;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.graphics.Typeface;
import android.view.ViewGroup;

public class BannerService extends Service {

    private WindowManager windowManager;
    private LinearLayout banner;
    private static final String CHANNEL_ID = "banner_service";

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();

        Notification notification = new Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Fire TV Message Banner")
            .setContentText("Ready to display messages")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build();

        startForeground(1, notification);
        windowManager = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                "Banner Service",
                NotificationManager.IMPORTANCE_LOW
            );
            NotificationManager manager =
                getSystemService(NotificationManager.class);
            manager.createNotificationChannel(channel);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) {
            stopSelf();
            return START_NOT_STICKY;
        }

        String message = intent.getStringExtra("message");

        if (message != null && !message.trim().isEmpty()) {
            showBanner(message);
        }

        return START_NOT_STICKY;
    }

    private void showBanner(String message) {
        if (!android.provider.Settings.canDrawOverlays(this)) {
            stopSelf();
            return;
        }

        if (banner != null) {
            try {
                windowManager.removeView(banner);
            } catch (Exception ignored) {}
        }

        banner = new LinearLayout(this);
        banner.setOrientation(LinearLayout.VERTICAL);
        banner.setGravity(Gravity.CENTER);
        banner.setPadding(28, 18, 28, 18);
        banner.setBackgroundColor(Color.rgb(38, 38, 38));

        TextView heading = new TextView(this);
        heading.setText("Message from Daddy");
        heading.setTextColor(Color.WHITE);
        heading.setTextSize(19);
        heading.setTypeface(null, Typeface.BOLD);
        heading.setGravity(Gravity.CENTER);

        TextView body = new TextView(this);
        body.setText(message);
        body.setTextColor(Color.WHITE);
        body.setTextSize(16);
        body.setGravity(Gravity.CENTER);
        body.setPadding(0, 8, 0, 0);

        banner.addView(heading);
        banner.addView(body);

        int overlayType = Build.VERSION.SDK_INT >= 26
            ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            : WindowManager.LayoutParams.TYPE_PHONE;

        WindowManager.LayoutParams params =
            new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            );

        params.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        params.y = 35;

        try {
            windowManager.addView(banner, params);
        } catch (Exception e) {
            stopSelf();
            return;
        }

        banner.postDelayed(() -> {
            if (banner != null) {
                try {
                    windowManager.removeView(banner);
                } catch (Exception ignored) {}
                banner = null;
            }
            stopSelf();
        }, 7000);
    }

    @Override
    public void onDestroy() {
        if (banner != null) {
            try {
                windowManager.removeView(banner);
            } catch (Exception ignored) {}
            banner = null;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
