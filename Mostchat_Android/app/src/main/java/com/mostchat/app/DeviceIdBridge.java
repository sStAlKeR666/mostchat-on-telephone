package com.mostchat.app;

import android.content.Context;
import android.provider.Settings;
import android.webkit.JavascriptInterface;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Generates an anonymous, app-scoped SHA-256 device hash for moderation bans.
 * Does NOT collect IMEI, MAC, phone number, IP, location, email, or passwords.
 */
public class DeviceIdBridge {
    private static final String SALT = "mostchat_device_ban_v1:";
    private final String deviceHash;

    public DeviceIdBridge(Context context) {
        String androidId = "";
        try {
            androidId = Settings.Secure.getString(
                    context.getContentResolver(),
                    Settings.Secure.ANDROID_ID
            );
        } catch (Exception ignored) {}
        if (androidId == null || androidId.isEmpty()) {
            androidId = "unknown_device";
        }
        this.deviceHash = sha256Hex(SALT + androidId);
    }

    @JavascriptInterface
    public String getDeviceHash() {
        return deviceHash;
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(input.hashCode());
        }
    }
}
