package org.tasktelemetry.matchsimulator.teamfile;

import java.io.IOException;
import java.io.InputStream;

@FunctionalInterface
public interface TeamFileOpening {

    InputStream open() throws IOException;
}
