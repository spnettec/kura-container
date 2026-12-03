/*
 * Copyright (c) 2026 YOFC IOT and others
 * SPDX-License-Identifier: EPL-2.0
 */
package org.eclipse.kura.container.orchestration.provider.impl;

import com.github.dockerjava.core.RemoteApiVersion;

/** API range used by this provider's container and image commands. */
final class DockerApiVersion {
    private static final int MINIMUM = 24;
    private static final int MAXIMUM = 44;

    private DockerApiVersion() {
    }

    static RemoteApiVersion negotiate(String maximum, String minimum) {
        int daemonMaximum = minor(maximum);
        // Old daemons may omit MinAPIVersion. They must still support our floor.
        int daemonMinimum = minimum == null ? MINIMUM : minor(minimum);
        int selected = Math.min(daemonMaximum, MAXIMUM);
        if (daemonMinimum > daemonMaximum || selected < Math.max(daemonMinimum, MINIMUM)) {
            throw new IllegalArgumentException("No common Docker API version");
        }
        return RemoteApiVersion.create(1, selected);
    }

    private static int minor(String version) {
        if (version == null || !version.matches("1\\.(0|[1-9][0-9]{0,2})")) {
            throw new IllegalArgumentException("Invalid Docker API version");
        }
        return Integer.parseInt(version.substring(2));
    }
}
