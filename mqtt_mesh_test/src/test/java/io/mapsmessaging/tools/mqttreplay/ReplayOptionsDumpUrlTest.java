package io.mapsmessaging.tools.mqttreplay;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.net.URI;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReplayOptionsDumpUrlTest {
  @TempDir Path directory;

  @Test
  void defaultsToDisabled() {
    ReplayOptions options =
        ReplayOptions.parse(
            new String[] {"--dir", directory.toString(), "--broker", "tcp://localhost:1883"});
    assertNull(options.dumpUrl());
  }

  @Test
  void parsesDumpUrl() {
    String url = "http://localhost:8080/v1/debug/recorder/dump";
    ReplayOptions options =
        ReplayOptions.parse(
            new String[] {
              "--dir", directory.toString(), "--broker", "tcp://localhost:1883", "--dump-url", url
            });
    assertEquals(URI.create(url), options.dumpUrl());
  }

  @Test
  void rejectsNonHttpDumpUrl() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            ReplayOptions.parse(
                new String[] {
                  "--dir",
                  directory.toString(),
                  "--broker",
                  "tcp://localhost:1883",
                  "--dump-url",
                  "tcp://localhost:1883"
                }));
  }

  @Test
  void rejectsMissingDumpUrl() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            ReplayOptions.parse(
                new String[] {
                  "--dir", directory.toString(), "--broker", "tcp://localhost:1883", "--dump-url"
                }));
  }
}
