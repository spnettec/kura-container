/*
 * Copyright (c) 2026 YOFC IOT and others
 * SPDX-License-Identifier: EPL-2.0
 */
package org.eclipse.kura.container.orchestration.provider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.databind.ObjectMapper;

class EmbeddedJacksonTest {

    @Test
    void privateJarsMatchTheResolvedDependencies() throws Exception {
        // Bundle-ClassPath uses unversioned files. Checking only the Maven dependency
        // tree misses leftovers from a previous build of the same checkout.
        assertEmbedded("jackson-annotations.jar", JsonProperty.class);
        assertEmbedded("jackson-core.jar", JsonFactory.class);
        assertEmbedded("jackson-databind.jar", ObjectMapper.class);
    }

    private static void assertEmbedded(String name, Class<?> type) throws Exception {
        URL embedded = EmbeddedJacksonTest.class.getResource("/" + name);
        assertNotNull(embedded, name);
        Path dependency = Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI());
        assertEquals(-1L, Files.mismatch(dependency, Path.of(embedded.toURI())), name);
    }
}
