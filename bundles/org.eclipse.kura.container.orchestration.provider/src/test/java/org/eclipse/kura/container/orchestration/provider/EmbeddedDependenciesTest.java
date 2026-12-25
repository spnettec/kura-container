/*
 * Copyright (c) 2026 YOFC IOT and others
 * SPDX-License-Identifier: EPL-2.0
 */
package org.eclipse.kura.container.orchestration.provider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.apache.commons.codec.binary.Base64;
import org.apache.commons.compress.archivers.ArchiveEntry;
import org.apache.commons.io.FileUtils;
import org.apache.commons.lang.StringUtils;
import org.apache.hc.client5.http.classic.HttpClient;
import org.apache.hc.core5.http.HttpHost;
import org.apache.hc.core5.http2.H2Error;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.core.DockerClientBuilder;
import com.github.dockerjava.core.DockerClientImpl;
import com.github.dockerjava.httpclient5.ApacheDockerHttpClient;
import com.github.dockerjava.transport.DockerHttpClient;
import com.sun.jna.Native;

class EmbeddedDependenciesTest {

    @TestFactory
    List<DynamicTest> privateJarsMatchTheResolvedDependencies() {
        // Compare each unversioned copy to its resolved JAR. Maven's dependency tree
        // alone cannot detect stale files left by an earlier build in target/classes.
        return List.of(
                embedded("commons-codec.jar", Base64.class),
                embedded("commons-compress.jar", ArchiveEntry.class),
                embedded("commons-io.jar", FileUtils.class),
                embedded("commons-lang.jar", StringUtils.class),
                embedded("docker-java-api.jar", DockerClient.class),
                embedded("docker-java-core.jar", DockerClientImpl.class),
                embedded("docker-java-transport-httpclient5.jar", ApacheDockerHttpClient.class),
                embedded("docker-java-transport.jar", DockerHttpClient.class),
                embedded("docker-java.jar", DockerClientBuilder.class),
                embedded("httpclient5.jar", HttpClient.class),
                embedded("httpcore5.jar", HttpHost.class),
                embedded("httpcore5-h2.jar", H2Error.class),
                embedded("jackson-annotations.jar", JsonProperty.class),
                embedded("jackson-core.jar", JsonFactory.class),
                embedded("jackson-databind.jar", ObjectMapper.class),
                embedded("jna.jar", Native.class));
    }

    private static DynamicTest embedded(String name, Class<?> type) {
        return dynamicTest(name, () -> {
            URL copy = EmbeddedDependenciesTest.class.getResource("/" + name);
            assertNotNull(copy, name);
            Path dependency = Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI());
            assertEquals(-1L, Files.mismatch(dependency, Path.of(copy.toURI())), name);
        });
    }
}
