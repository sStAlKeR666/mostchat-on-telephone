package com.mostchat.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.webkit.JavascriptInterface;

public class NotifyBridge {
    public static final String CH_MSG = "mostchat_messages";
    public static final String CH_CALL = "mostchat_calls";
    public static final int CALL_NOTIF_ID = 9001;

    private final Context context;
    private final NotificationManager nm;
    private Ringtone activeRingtone;
    private Vibrator vibrator;
    private int msgNotifSeq = 1000;

    public NotifyBridge(Context context) {
        this.context = context.getApplicationContext();
        this.nm = (NotificationManager) this.context.getSystemService(Context.NOTIFICATION_SERVICE);
        this.vibrator = (Vibrator) this.context.getSystemService(Context.VIBRATOR_SERVICE);
        createChannels();
    }

    private void createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm != null) {
            NotificationChannel msgCh = new NotificationChannel(
                    CH_MSG,
                    "Сообщения",
                    NotificationManager.IMPORTANCE_HIGH
            );
            msgCh.setDescription("Уведомления о новых сообщениях Mostchat");
            msgCh.enableVibration(true);
            msgCh.setShowBadge(true);
            nm.createNotificationChannel(msgCh);

            NotificationChannel callCh = new NotificationChannel(
                    CH_CALL,
                    "Входящие звонки",
                    NotificationManager.IMPORTANCE_HIGH
            );
            callCh.setDescription("Уведомления о входящих звонках Mostchat");
            callCh.enableVibration(true);
            callCh.setVibrationPattern(new long[]{0, 600, 400, 600});
            callCh.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            Uri ringUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            AudioAttributes aa = new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .build();
            callCh.setSound(ringUri, aa);
            nm.createNotificationChannel(callCh);
        }
    }

    private int pendingFlags() {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        return flags;
    }

    @JavascriptInterface
    public void showMessage(String title, String body, String room) {
        if (nm == null) return;
        String safeTitle = (title == null || title.isEmpty()) ? "Mostchat" : title;
        String safeBody = (body == null || body.isEmpty()) ? "Новое сообщение" : body;

        Intent openIntent = new Intent(context, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        if (room != null) openIntent.putExtra("open_room", room);
        PendingIntent pi = PendingIntent.getActivity(context, (room != null ? room.hashCode() : 1), openIntent, pendingFlags());

        Notification.Builder b = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                ? new Notification.Builder(context, CH_MSG)
                : new Notification.Builder(context);

        b.setSmallIcon(android.R.drawable.stat_notify_chat)
                .setContentTitle(safeTitle)
                .setContentText(safeBody)
                .setStyle(new Notification.BigTextStyle().bigText(safeBody))
                .setAutoCancel(true)
                .setContentIntent(pi)
                .setPriority(Notification.PRIORITY_HIGH)
                .setDefaults(Notification.DEFAULT_ALL);

        int nid = (room != null && !room.isEmpty()) ? Math.abs(room.hashCode() % 8000) + 100 : (msgNotifSeq++);
        nm.notify(nid, b.build());
    }

    @JavascriptInterface
    public void showIncomingCall(String callerName, String room, String fromUid) {
        if (nm == null) return;
        String safeName = (callerName == null || callerName.isEmpty()) ? "Собеседник" : callerName;

        Intent fullIntent = new Intent(context, MainActivity.class);
        fullIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        fullIntent.putExtra("incoming_call_room", room != null ? room : "");
        fullIntent.putExtra("incoming_call_from_uid", fromUid != null ? fromUid : "");
        fullIntent.putExtra("incoming_call_name", safeName);
        PendingIntent fullPi = PendingIntent.getActivity(context, CALL_NOTIF_ID, fullIntent, pendingFlags());

        Notification.Builder b = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                ? new Notification.Builder(context, CH_CALL)
                : new Notification.Builder(context);

        b.setSmallIcon(android.R.drawable.stat_sys_phone_call)
                .setContentTitle("Входящий звонок")
                .setContentText(safeName)
                .setCategory(Notification.CATEGORY_CALL)
                .setPriority(Notification.PRIORITY_MAX)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setAutoCancel(false)
                .setContentIntent(fullPi)
                .setFullScreenIntent(fullPi, true);

        nm.notify(CALL_NOTIF_ID, b.build());
        startRing();
    }

    @JavascriptInterface
    public void cancelCall() {
        stopRing();
        if (nm != null) {
            nm.cancel(CALL_NOTIF_ID);
        }
    }

    @JavascriptInterface
    public void startRing() {
        try {
            if (activeRingtone == null) {
                Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
                if (uri == null) uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
                activeRingtone = RingtoneManager.getRingtone(context, uri);
            }
            if (activeRingtone != null && !activeRingtone.isPlaying()) {
                activeRingtone.play();
            }
        } catch (Exception ignored) {}

        try {
            if (vibrator != null && vibrator.hasVibrator()) {
                long[] pattern = {0, 600, 400, 600, 400};
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0));
                } else {
                    vibrator.vibrate(pattern, 0);
                }
            }
        } catch (Exception ignored) {}
    }

    @JavascriptInterface
    public void stopRing() {
        try {
            if (activeRingtone != null && activeRingtone.isPlaying()) {
                activeRingtone.stop();
            }
        } catch (Exception ignored) {}
        try {
            if (vibrator != null) vibrator.cancel();
        } catch (Exception ignored) {}
    }
}
