package dev.wtfpolar.cloud;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.function.Function;

public final class ApiBase {
    public static final String PRIMARY = "https://appleclient.bond";

    private static volatile String resolved = PRIMARY;

    private ApiBase() {
    }

    public static String current() {
        return resolved;
    }

    public static String[] order() {
        return new String[] {PRIMARY};
    }

    public static <T> HttpResponse<T> send(HttpClient http, Function<String, HttpRequest> factory,
                                           HttpResponse.BodyHandler<T> handler) throws Exception {
        Exception last = null;
        for (String base : order()) {
            try {
                HttpResponse<T> response = http.send(factory.apply(base), handler);
                int code = response.statusCode();
                if (code < 400 || code == 400 || code == 401 || code == 403 || code == 422) {
                    resolved = base;
                    return response;
                }
                last = new IOException("HTTP " + code + " @ " + base);
            } catch (Exception error) {
                last = error;
            }
        }
        if (last != null) throw last;
        throw new IOException("no api base available");
    }
}
