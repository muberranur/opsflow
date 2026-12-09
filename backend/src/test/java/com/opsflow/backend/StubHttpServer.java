package com.opsflow.backend;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;

/**
 * Sağlık kontrollerini gerçek HTTP üzerinden test etmek için küçük bir sunucu:
 *   /ok   -> 200
 *   /slow -> 200 ama 600 ms gecikmeli (test eşiği 300 ms -> DEGRADED)
 *   /fail -> 503
 */
public final class StubHttpServer implements AutoCloseable {

    private final HttpServer server;

    private StubHttpServer(HttpServer server) {
        this.server = server;
    }

    public static StubHttpServer start() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/ok", exchange -> {
                exchange.sendResponseHeaders(200, -1);
                exchange.close();
            });
            server.createContext("/slow", exchange -> {
                sleep(600);
                exchange.sendResponseHeaders(200, -1);
                exchange.close();
            });
            server.createContext("/fail", exchange -> {
                exchange.sendResponseHeaders(503, -1);
                exchange.close();
            });
            server.setExecutor(java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor());
            server.start();
            return new StubHttpServer(server);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public String url(String path) {
        return "http://127.0.0.1:" + server.getAddress().getPort() + path;
    }

    @Override
    public void close() {
        server.stop(0);
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
