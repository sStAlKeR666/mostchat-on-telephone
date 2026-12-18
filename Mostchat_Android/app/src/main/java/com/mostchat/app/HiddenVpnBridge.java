package com.mostchat.app;

import java.net.InetSocketAddress;
import java.net.Socket;

/**
 * Хранит встроенный профиль VLESS Reality скрыто в системе приложения.
 * Для реального шифрования трафика VLESS XTLS-Reality на Android необходимо
 * добавить скомпилированную библиотеку xray-core (например libv2ray.aar) и
 * запускать её локальный SOCKS5/HTTP-порт на 127.0.0.1:10808.
 */
public final class HiddenVpnBridge {
    private static final String EMBEDDED_VLESS =
        "vless://789c318b-145f-4464-937b-b24e484ff44b@217.69.167.91:43000" +
        "?encryption=none&flow=xtls-rprx-vision&security=reality&sni=217.69.167.91" +
        "&fp=chrome&pbk=jn2qCZsnzBuQbbCbmJDIRiVmPFxeOt2MEAWKJEXOB2s&sid=27605e71" +
        "&packetEncoding=xudp#%F0%9F%87%B3%F0%9F%87%B1%20%D0%9D%D0%B8%D0%B4%D0%B5%D1%80%D0%BB%D0%B0%D0%BD%D0%B4%D1%8B";

    private static final String LOCAL_PROXY_HOST = "127.0.0.1";
    private static final int LOCAL_PROXY_PORT = 10808;

    private HiddenVpnBridge() {}

    public static String getProfileUri() {
        return EMBEDDED_VLESS;
    }

    public static boolean isLocalTunnelUp() {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(LOCAL_PROXY_HOST, LOCAL_PROXY_PORT), 250);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static String getLocalProxyAddress() {
        return LOCAL_PROXY_HOST + ":" + LOCAL_PROXY_PORT;
    }
}
