package dev.wtfpolar.cloud;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;

public final class CloudBridge {
    public static final int PORT = 27115;
    private static volatile HttpServer server;

    private CloudBridge() {
    }

    public static boolean running() {
        return server != null;
    }

    public static void start() {
        if (server != null) {
            return;
        }
        Thread thread = new Thread(CloudBridge::boot, "AppleCloud-Bridge");
        thread.setDaemon(true);
        thread.start();
    }

    private static void boot() {
        for (int port = PORT; port < PORT + 12; port++) {
            final int probe = port;
            try {
                HttpServer created = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 8);
                created.createContext("/install", CloudBridge::handleInstall);
                created.createContext("/health", exchange -> respond(exchange, 200,
                        "{\"ok\":true,\"app\":\"appleclient\",\"port\":" + probe + "}"));
                created.setExecutor(Executors.newFixedThreadPool(2, runnable -> {
                    Thread worker = new Thread(runnable, "AppleCloud-Bridge-Worker");
                    worker.setDaemon(true);
                    return worker;
                }));
                created.start();
                server = created;
                return;
            } catch (Throwable ignored) {
            }
        }
    }

    private static void handleInstall(HttpExchange exchange) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            respond(exchange, 204, "");
            return;
        }
        if (!allowedOrigin(exchange.getRequestHeaders().getFirst("Origin"))) {
            respond(exchange, 403, "{\"ok\":false,\"error\":\"origin\"}");
            return;
        }
        String query = exchange.getRequestURI().getQuery();
        int id = parseId(query);
        if (id <= 0) {
            respond(exchange, 400, "{\"ok\":false,\"error\":\"id\"}");
            return;
        }
        CloudConfigs.installById(id);
        respond(exchange, 200, "{\"ok\":true,\"id\":" + id + "}");
    }

    private static int parseId(String query) {
        if (query == null) {
            return 0;
        }
        for (String part : query.split("&")) {
            int eq = part.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String key = part.substring(0, eq);
            if (!key.equals("id")) {
                continue;
            }
            try {
                return Integer.parseInt(part.substring(eq + 1).trim());
            } catch (NumberFormatException ignored) {
                return 0;
            }
        }
        return 0;
    }

    private static boolean allowedOrigin(String origin) {
        if (origin == null || origin.isEmpty() || origin.equalsIgnoreCase("null")) {
            return true;
        }
        String value = origin.toLowerCase(java.util.Locale.ROOT);
        return value.contains("appledlc") || value.contains("appleclient")
                || value.contains("railway.app")
                || value.contains("localhost") || value.contains("127.0.0.1")
                || value.startsWith("file:");
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
        exchange.getResponseHeaders().set("Access-Control-Allow-Private-Network", "true");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        if (bytes.length > 0) {
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        }
        exchange.close();
    }
}
