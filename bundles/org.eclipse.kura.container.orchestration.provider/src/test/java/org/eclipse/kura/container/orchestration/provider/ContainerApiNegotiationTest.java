/*
 * Copyright (c) 2026 YOFC IOT and others
 * SPDX-License-Identifier: EPL-2.0
 */
package org.eclipse.kura.container.orchestration.provider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import com.sun.net.httpserver.HttpServer;
import org.eclipse.kura.container.orchestration.provider.impl.ContainerOrchestrationServiceImpl;
import org.junit.jupiter.api.Test;

/** Exercises the actual embedded SDK and HTTP transport against a daemon's API range. */
class ContainerApiNegotiationTest {
    @Test
    void newDaemonUsesCommonVersionBeforeAnyContainerRequest() throws Exception {
        try (var daemon = new Daemon("1.52", "1.44", "1.44")) {
            var provider = daemon.connect();
            try {
                assertEquals(List.of(), provider.listContainersIds());
                assertEquals("/version", daemon.requests.getFirst());
                assertTrue(daemon.requests.contains("/v1.44/_ping"));
                assertTrue(daemon.requests.contains("/v1.44/containers/json"));
                assertTrue(daemon.requests.stream().noneMatch(path -> path.startsWith("/v1.32/")));
            } finally {
                provider.deactivate();
            }
        }
    }

    @Test
    void olderDaemonUsesItsLowerMaximum() throws Exception {
        try (var daemon = new Daemon("1.41", "1.12", "1.41")) {
            var provider = daemon.connect();
            try {
                assertEquals(List.of(), provider.listContainersIds());
                assertTrue(daemon.requests.contains("/v1.41/containers/json"));
            } finally {
                provider.deactivate();
            }
        }
    }

    @Test
    void absentMinimumOnOldDaemonKeepsItsSupportedVersion() throws Exception {
        try (var daemon = new Daemon("1.30", null, "1.30")) {
            var provider = daemon.connect();
            try {
                assertEquals(List.of(), provider.listContainersIds());
                assertTrue(daemon.requests.contains("/v1.30/containers/json"));
            } finally {
                provider.deactivate();
            }
        }
    }

    @Test
    void incompatibleOrMalformedRangeNeverFallsBackToLegacyBusinessRequests() throws Exception {
        for (var range : List.of(List.of("1.52", "1.45"), List.of("1.41", "1.44"),
                List.of("1.23", "1.12"), List.of("invalid", "1.24"), List.of("1.52", ""),
                List.of("2.0", "1.44"))) {
            try (var daemon = new Daemon(range.get(0), range.get(1), "none")) {
                var provider = daemon.connect();
                try {
                    assertThrows(IllegalStateException.class, provider::listContainersIds);
                    assertEquals(List.of("/version"), daemon.requests);
                } finally {
                    provider.deactivate();
                }
            }
        }
    }

    private static final class Daemon implements AutoCloseable {
        final List<String> requests = new CopyOnWriteArrayList<>();
        final HttpServer server;

        Daemon(String maximum, String minimum, String supported) throws IOException {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> {
                String path = exchange.getRequestURI().getPath();
                requests.add(path);
                int status;
                String body;
                if (path.equals("/version")) {
                    status = 200;
                    body = "{\"ApiVersion\":\"" + maximum + "\""
                            + (minimum == null ? "" : ",\"MinAPIVersion\":\"" + minimum + "\"") + "}";
                } else if (path.equals("/v" + supported + "/_ping")) {
                    status = 200;
                    body = "OK";
                } else if (path.equals("/v" + supported + "/containers/json")) {
                    status = 200;
                    body = "[]";
                } else {
                    status = 400;
                    body = "{\"message\":\"unsupported API version\"}";
                }
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(status, bytes.length);
                try (var output = exchange.getResponseBody()) {
                    output.write(bytes);
                } finally {
                    exchange.close();
                }
            });
            server.start();
        }

        ContainerOrchestrationServiceImpl connect() {
            var provider = new ContainerOrchestrationServiceImpl();
            provider.updated(Map.of("enabled", true, "container.engine.host",
                    "tcp://127.0.0.1:" + server.getAddress().getPort(), "enforcement.enabled", false));
            return provider;
        }

        @Override
        public void close() {
            server.stop(0);
        }
    }
}
