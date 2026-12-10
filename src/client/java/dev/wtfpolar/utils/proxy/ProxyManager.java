package dev.wtfpolar.utils.proxy;

import java.io.ByteArrayOutputStream;
import java.net.Authenticator;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;

public class ProxyManager {

    private static volatile InetSocketAddress proxyAddress;
    private static volatile String host = "";
    private static volatile int port = 1080;
    private static volatile String user = "";
    private static volatile String password = "";

    public static void set(String host, int port, String user, String password) {
        ProxyManager.host = host == null ? "" : host.trim();
        ProxyManager.port = port;
        ProxyManager.user = user == null ? "" : user.trim();
        ProxyManager.password = password == null ? "" : password;
        ProxyManager.proxyAddress = new InetSocketAddress(ProxyManager.host, ProxyManager.port);
    }

    public static void clear() {
        ProxyManager.proxyAddress = null;
        ProxyManager.host = "";
        ProxyManager.user = "";
        ProxyManager.password = "";
        Authenticator.setDefault(null);
    }

    public static boolean isEnabled() {
        return proxyAddress != null;
    }

    public static InetSocketAddress getProxyAddress() {
        return proxyAddress;
    }

    public static SocketChannel openTunnel(InetSocketAddress target) throws Exception {
        SocketChannel channel = SocketChannel.open();
        channel.socket().connect(proxyAddress, 15000);
        channel.socket().setSoTimeout(15000);
        channel.socket().setTcpNoDelay(true);

        boolean auth = !user.isEmpty();

        ByteArrayOutputStream greeting = new ByteArrayOutputStream();
        greeting.write(0x05);
        greeting.write(auth ? 2 : 1);
        greeting.write(0x00);
        if (auth) greeting.write(0x02);
        writeFully(channel, greeting.toByteArray());

        byte[] resp = readFully(channel, 2);
        if (resp[0] != 0x05) throw new Exception("Proxy: не SOCKS5");
        byte method = resp[1];
        if (method == (byte) 0xFF) throw new Exception("Proxy: нет подходящего метода");
        if (method == 0x02) {
            byte[] u = user.getBytes(StandardCharsets.UTF_8);
            byte[] p = password.getBytes(StandardCharsets.UTF_8);
            ByteArrayOutputStream authMsg = new ByteArrayOutputStream();
            authMsg.write(0x01);
            authMsg.write(u.length);
            authMsg.write(u);
            authMsg.write(p.length);
            authMsg.write(p);
            writeFully(channel, authMsg.toByteArray());
            byte[] authResp = readFully(channel, 2);
            if (authResp[1] != 0x00) throw new Exception("Proxy: неверный логин/пароль");
        } else if (method != 0x00) {
            throw new Exception("Proxy: неподдерживаемый метод");
        }

        String hostName = target.getHostString();
        byte[] hostBytes = hostName.getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream req = new ByteArrayOutputStream();
        req.write(0x05);
        req.write(0x01);
        req.write(0x00);
        req.write(0x03);
        req.write(hostBytes.length);
        req.write(hostBytes);
        req.write((target.getPort() >> 8) & 0xFF);
        req.write(target.getPort() & 0xFF);
        writeFully(channel, req.toByteArray());

        byte[] head = readFully(channel, 4);
        if (head[1] != 0x00) {
            throw new Exception("Proxy: отказ (код " + (head[1] & 0xFF) + ")");
        }
        int atyp = head[3] & 0xFF;
        int skip;
        if (atyp == 0x01) skip = 4;
        else if (atyp == 0x04) skip = 16;
        else if (atyp == 0x03) {
            byte[] len = readFully(channel, 1);
            skip = len[0] & 0xFF;
        } else throw new Exception("Proxy: неизвестный адрес");
        readFully(channel, skip + 2);

        channel.socket().setSoTimeout(0);
        return channel;
    }

    private static void writeFully(SocketChannel channel, byte[] data) throws Exception {
        channel.write(ByteBuffer.wrap(data));
    }

    private static byte[] readFully(SocketChannel channel, int count) throws Exception {
        byte[] out = new byte[count];
        ByteBuffer buf = ByteBuffer.wrap(out);
        while (buf.hasRemaining()) {
            int n = channel.read(buf);
            if (n < 0) throw new Exception("Proxy: соединение закрыто");
        }
        return out;
    }
}
