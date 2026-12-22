
package com.liqrace.firetvmessagebanner;

import android.app.Service;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.net.URLDecoder;

public class BannerService extends Service {
    private WindowManager windowManager;
    private LinearLayout banner;
    private ServerSocket serverSocket;
    private Thread serverThread;
    private static final String CHANNEL_ID = "banner_service";

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(
            Context.WINDOW_SERVICE
        );

        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "Message Banner", 
                NotificationManager.IMPORTANCE_LOW
            );
            getSystemService(NotificationManager.class)
                .createNotificationChannel(channel);

            Notification notification = new Notification.Builder(
                this, CHANNEL_ID
            )
                .setContentTitle("Message Banner is ready")
                .setContentText("Listening for messages on Wi-Fi")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build();

            startForeground(1, notification);
        }

        startWebServer();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String message = intent.getStringExtra("message");
            if (message != null && !message.trim().isEmpty()) {
                showBanner(message);
            }
        }
        return START_STICKY;
    }

    private void startWebServer() {
        if (serverThread != null) return;

        serverThread = new Thread(() -> {
            try {
                serverSocket = new ServerSocket(8765, 10,
                    InetAddress.getByName("0.0.0.0"));

                while (!serverSocket.isClosed()) {
                    Socket client = serverSocket.accept();
                    handleClient(client);
                }
            } catch (Exception e) {
                android.util.Log.e("MessageBanner", "Server error", e);
            }
        });
        serverThread.start();
    }

    private void handleClient(Socket client) {
        try {
            client.setSoTimeout(5000);
            BufferedReader reader = new BufferedReader(
                new InputStreamReader(client.getInputStream(),
                    StandardCharsets.UTF_8));

            String request = reader.readLine();
            if (request == null) {
                client.close();
                return;
            }

            int contentLength = 0;
            String line;
            while ((line = reader.readLine()) != null && !line.isEmpty()) {
                if (line.toLowerCase().startsWith("content-length:")) {
                    contentLength = Integer.parseInt(
                        line.substring(15).trim());
                }
            }

            String response;
            String contentType = "text/html; charset=utf-8";

            if (request.startsWith("POST /send")) {
                char[] body = new char[Math.min(contentLength, 4096)];
                int read = 0;
                while (read < body.length) {
                    int count = reader.read(body, read, body.length - read);
                    if (count < 0) break;
                    read += count;
                }

                String data = new String(body, 0, read);
                String message = "";
                for (String part : data.split("&")) {
                    if (part.startsWith("message=")) {
                        message = URLDecoder.decode(
                            part.substring(8), "UTF-8");
                    }
                }

                if (!message.trim().isEmpty()) {
                    showBanner(message);
                    response = "Message sent to TV!";
                } else {
                    response = "Please enter a message.";
                }
                contentType = "text/plain; charset=utf-8";
            } else {
                response = "<!DOCTYPE html><html><head>"
                    + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                    + "<title>Message from Daddy</title>"
                    + "<style>body{font-family:Arial;background:#171717;color:white;"
                    + "padding:25px}h2{margin-top:35px}textarea{box-sizing:border-box;"
                    + "width:100%;height:130px;padding:14px;font-size:18px;"
                    + "border-radius:10px}button{width:100%;padding:16px;"
                    + "margin-top:15px;background:#444;color:white;border:0;"
                    + "border-radius:10px;font-size:18px}</style></head>"
                    + "<body><h2>Message from Daddy</h2>"
                    + "<form id='f'><textarea id='m' maxlength='500' "
                    + "placeholder='Type your message...'></textarea>"
                    + "<button>Send to TV</button></form>"
                    + "<p id='s'></p><script>"
                    + "document.getElementById('f').onsubmit=async e=>{"
                    + "e.preventDefault();let d=new URLSearchParams();"
                    + "d.set('message',document.getElementById('m').value);"
                    + "let r=await fetch('/send',{method:'POST',body:d});"
                    + "document.getElementById('s').textContent=await r.text();};"
                    + "</script></body></html>";
            }

            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            OutputStream out = client.getOutputStream();
            String header = "HTTP/1.1 200 OK\r\nContent-Type: "
                + contentType + "\r\nContent-Length: " + bytes.length
                + "\r\nConnection: close\r\n\r\n";
            out.write(header.getBytes(StandardCharsets.UTF_8));
            out.write(bytes);
            out.flush();
            client.close();
        } catch (Exception e) {
            try { client.close(); } catch (Exception ignored) {}
        }
    }

    private void showBanner(String message) {
    new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
        showBannerOnMain(message);
    });
}

private void showBannerOnMain(String message) {
        if (!Settings.canDrawOverlays(this)) return;
        removeBanner();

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

        int type = Build.VERSION.SDK_INT >= 26
            ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            : WindowManager.LayoutParams.TYPE_PHONE;

        WindowManager.LayoutParams params =
            new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            );

        params.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        params.y = 35;

        try {
            windowManager.addView(banner, params);
            banner.postDelayed(() -> removeBanner(), 7000);
        } catch (Exception e) {
            banner = null;
        }
    }

    private void removeBanner() {
        if (banner != null) {
            try { windowManager.removeView(banner); }
            catch (Exception ignored) {}
            banner = null;
        }
    }

    @Override
    public void onDestroy() {
        removeBanner();
        try {
            if (serverSocket != null) serverSocket.close();
        } catch (Exception ignored) {}
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
