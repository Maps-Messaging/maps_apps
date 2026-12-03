package io.mapsmessaging.tools.mqttreplay;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReplayObserverOptionsTest {
  @TempDir Path directory;

  @Test
  void defaultsTo10240TopicAliasesAndAcceptsLegalLimits() {
    assertEquals(
        10240,
        ReplayOptions.parse(
                new String[] {"--dir", directory.toString(), "--broker", "tcp://localhost:1883"})
            .topicAliasMaximum());
    for (int maximum : new int[] {0, 1, 1024, 10240, 65535}) {
      assertEquals(
          maximum,
          ReplayOptions.parse(
                  new String[] {
                    "--dir",
                    directory.toString(),
                    "--broker",
                    "tcp://localhost:1883",
                    "--mqtt-version",
                    "5.0",
                    "--topic-alias-maximum",
                    Integer.toString(maximum)
                  })
              .topicAliasMaximum());
    }
    for (String invalid : new String[] {"-1", "65536", "invalid"}) {
      assertThrows(
          IllegalArgumentException.class,
          () ->
              ReplayOptions.parse(
                  new String[] {
                    "--dir",
                    directory.toString(),
                    "--broker",
                    "tcp://localhost:1883",
                    "--topic-alias-maximum",
                    invalid
                  }));
    }
    assertThrows(
        IllegalArgumentException.class,
        () ->
            ReplayOptions.parse(
                new String[] {
                  "--dir",
                  directory.toString(),
                  "--broker",
                  "tcp://localhost:1883",
                  "--topic-alias-maximum"
                }));
  }

  @Test
  void defaultsToReplayOnly() {
    ReplayOptions options =
        ReplayOptions.parse(
            new String[] {"--dir", directory.toString(), "--broker", "tcp://localhost:1883"});
    assertFalse(options.noDelay());
    assertEquals(60000L, options.sessionIdleMillis());
    assertEquals(0, options.observeUrls().size());
    assertEquals("#", options.observeTopic());
    assertEquals(5000, options.drainMillis());
  }

  @Test
  void defaultsToOriginalRetainAndAcceptsExplicitModes() {
    assertEquals(
        RetainMode.ORIGINAL,
        ReplayOptions.parse(
                new String[] {"--dir", directory.toString(), "--broker", "tcp://localhost:1883"})
            .retainMode());
    String[] values = {"original", "false", "true"};
    RetainMode[] modes = {RetainMode.ORIGINAL, RetainMode.FALSE, RetainMode.TRUE};
    for (int i = 0; i < values.length; i++) {
      assertEquals(
          modes[i],
          ReplayOptions.parse(
                  new String[] {
                    "--dir",
                    directory.toString(),
                    "--broker",
                    "tcp://localhost:1883",
                    "--retain",
                    values[i]
                  })
              .retainMode());
    }
    assertThrows(
        IllegalArgumentException.class,
        () ->
            ReplayOptions.parse(
                new String[] {
                  "--dir",
                  directory.toString(),
                  "--broker",
                  "tcp://localhost:1883",
                  "--retain",
                  "invalid"
                }));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            ReplayOptions.parse(
                new String[] {
                  "--dir", directory.toString(), "--broker", "tcp://localhost:1883", "--retain"
                }));
  }

  @Test
  void supportsMultipleIndependentObservers() {
    ReplayOptions options =
        ReplayOptions.parse(
            new String[] {
              "--dir",
              directory.toString(),
              "--broker",
              "tcp://s1:1883",
              "--observe",
              "tcp://s1:1883",
              "--observe",
              "tcp://s3:1883",
              "--observe-topic",
              "/repmus/#",
              "--drain-ms",
              "9000",
              "--report",
              "report.json"
            });
    assertEquals(2, options.observeUrls().size());
    assertEquals("/repmus/#", options.observeTopic());
    assertEquals(9000, options.drainMillis());
    assertEquals(Path.of("report.json"), options.report());
  }

  @Test
  void acceptsNoDelayAlongsideSpeed() {
    ReplayOptions options =
        ReplayOptions.parse(
            new String[] {
              "--dir",
              directory.toString(),
              "--broker",
              "tcp://localhost:1883",
              "--speed",
              "400",
              "--no-delay"
            });
    assertTrue(options.noDelay());
    assertEquals(400.0, options.speed());
  }

  @Test
  void configuresSessionIdleTimeout() {
    ReplayOptions options =
        ReplayOptions.parse(
            new String[] {
              "--dir",
              directory.toString(),
              "--broker",
              "tcp://localhost:1883",
              "--session-idle-ms",
              "120000"
            });
    assertEquals(120000L, options.sessionIdleMillis());
    assertThrows(
        IllegalArgumentException.class,
        () ->
            ReplayOptions.parse(
                new String[] {
                  "--dir",
                  directory.toString(),
                  "--broker",
                  "tcp://localhost:1883",
                  "--session-idle-ms",
                  "0"
                }));
  }

  @Test
  void rejectsNegativeDrainTime() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            ReplayOptions.parse(
                new String[] {
                  "--dir",
                  directory.toString(),
                  "--broker",
                  "tcp://localhost:1883",
                  "--drain-ms",
                  "-1"
                }));
  }

  @Test
  void distinguishesOmittedQosFromExplicitOverrides() {
    org.junit.jupiter.api.Assertions.assertNull(
        ReplayOptions.parse(
                new String[] {"--dir", directory.toString(), "--broker", "tcp://localhost:1883"})
            .qos());
    for (int qos = 0; qos <= 2; qos++) {
      assertEquals(
          Integer.valueOf(qos),
          ReplayOptions.parse(
                  new String[] {
                    "--dir",
                    directory.toString(),
                    "--broker",
                    "tcp://localhost:1883",
                    "--qos",
                    Integer.toString(qos)
                  })
              .qos());
    }
    for (String invalid : new String[] {"-1", "3"}) {
      assertThrows(
          IllegalArgumentException.class,
          () ->
              ReplayOptions.parse(
                  new String[] {
                    "--dir",
                    directory.toString(),
                    "--broker",
                    "tcp://localhost:1883",
                    "--qos",
                    invalid
                  }));
    }
  }
}
