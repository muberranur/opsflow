package com.opsflow.backend.service.health;

import com.opsflow.backend.config.HealthCheckProperties;
import com.opsflow.backend.entity.HealthStatus;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;

/**
 * Bir health URL'sine HTTP GET atar ve sonucu sınıflandırır. Veritabanına dokunmaz.
 */
@Component
public class HealthProbe {

    private final HttpClient httpClient;
    private final Duration timeout;
    private final Duration degradedThreshold;

    public HealthProbe(HealthCheckProperties properties) {
        this.timeout = properties.timeout();
        this.degradedThreshold = properties.degradedThreshold();
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(timeout)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public ProbeResult probe(String url) {

        long start = System.nanoTime();

        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(timeout)
                    .header("User-Agent", "OpsFlow-HealthCheck/1.0")
                    .GET()
                    .build();

            HttpResponse<Void> response =
                    httpClient.send(request, HttpResponse.BodyHandlers.discarding());

            long elapsedMs = elapsedMs(start);
            int code = response.statusCode();

            if (code < 200 || code >= 300) {
                return new ProbeResult(HealthStatus.DOWN, code, elapsedMs, "HTTP " + code);
            }
            if (elapsedMs > degradedThreshold.toMillis()) {
                return new ProbeResult(HealthStatus.DEGRADED, code, elapsedMs,
                        "Yavaş yanıt: " + elapsedMs + " ms");
            }
            return new ProbeResult(HealthStatus.HEALTHY, code, elapsedMs, null);

        } catch (HttpTimeoutException e) {
            return new ProbeResult(HealthStatus.DOWN, null, elapsedMs(start),
                    "Zaman aşımı (" + timeout.toMillis() + " ms)");
        } catch (IOException | IllegalArgumentException e) {
            return new ProbeResult(HealthStatus.DOWN, null, elapsedMs(start),
                    "Bağlantı hatası: " + describe(e));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new ProbeResult(HealthStatus.UNKNOWN, null, elapsedMs(start), "Kontrol kesildi");
        }
    }

    private static long elapsedMs(long startNanos) {
        return Duration.ofNanos(System.nanoTime() - startNanos).toMillis();
    }

    private static String describe(Exception e) {
        String message = e.getMessage();
        return e.getClass().getSimpleName() + (message == null ? "" : " - " + message);
    }

    public record ProbeResult(HealthStatus status, Integer httpStatus,
                              long responseTimeMs, String error) {
    }
}
