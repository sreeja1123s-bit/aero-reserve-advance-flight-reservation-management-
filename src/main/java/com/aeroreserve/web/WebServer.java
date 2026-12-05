package com.aeroreserve.web;

import com.aeroreserve.AppContext;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * Embedded HTTP server for the browser console. It serves a small single-page application from the
 * classpath and exposes the existing services through a JSON API. No external web container is
 * required.
 */
public final class WebServer {

    private static final Map<String, String> CONTENT_TYPES = Map.of(
            ".html", "text/html; charset=utf-8",
            ".css", "text/css; charset=utf-8",
            ".js", "application/javascript; charset=utf-8",
            ".svg", "image/svg+xml",
            ".png", "image/png",
            ".ico", "image/x-icon");

    private final HttpServer server;
    private final int port;

    private WebServer(HttpServer server, int port) {
        this.server = server;
        this.port = port;
    }

    public static WebServer start(AppContext context, int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        WebSessions sessions = new WebSessions();
        server.createContext("/api", new ApiHandler(context, sessions));
        server.createContext("/", new StaticHandler());
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();
        return new WebServer(server, port);
    }

    public int port() {
        return port;
    }

    public String url() {
        return "http://localhost:" + port;
    }

    public void stop() {
        server.stop(0);
    }

    /**
     * Serves the packaged single-page application and blocks path traversal by only resolving
     * known resource names.
     */
    private static final class StaticHandler implements HttpHandler {

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String path = exchange.getRequestURI().getPath();
            if ("/".equals(path) || "/index.html".equals(path)) {
                path = "/index.html";
            } else if ("/app.js".equals(path) || "/styles.css".equals(path)) {
                // static assets
            } else if ("/favicon.ico".equals(path)) {
                exchange.sendResponseHeaders(204, -1);
                exchange.close();
                return;
            } else {
                notFound(exchange);
                return;
            }

            try (InputStream in = WebServer.class.getResourceAsStream("/web" + path)) {
                if (in == null) {
                    notFound(exchange);
                    return;
                }
                byte[] bytes = in.readAllBytes();
                exchange.getResponseHeaders().set("Content-Type", contentType(path));
                exchange.getResponseHeaders().set("Cache-Control", "no-store");
                exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
                exchange.sendResponseHeaders(200, bytes.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(bytes);
                }
            }
        }

        private String contentType(String path) {
            for (Map.Entry<String, String> entry : CONTENT_TYPES.entrySet()) {
                if (path.endsWith(entry.getKey())) {
                    return entry.getValue();
                }
            }
            return "application/octet-stream";
        }

        private void notFound(HttpExchange exchange) throws IOException {
            byte[] body = "Not found".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
            exchange.sendResponseHeaders(404, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        }
    }
}
