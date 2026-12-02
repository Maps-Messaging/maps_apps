package io.mapsmessaging.tools.mqttreplay;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MixedQosReplayTest {
  @TempDir Path directory;

  @Test
  void rotatesQosAcrossEvents() {
    for (long index = 0; index < 300; index++) {
      assertEquals(index % 3, MqttReplayMain.mixedQos(index));
    }
    assertEquals(0, MqttReplayMain.mixedQos(147_999_999));
  }

  @Test
  void mixedModeIsOptInAndRejectsExplicitQos() {
    ReplayOptions mixed = ReplayOptions.parse(new String[] {"--dir", directory.toString(), "--broker", "tcp://localhost:1883", "--qos-mixed"});
    assertTrue(mixed.qosMixed());
    assertThrows(IllegalArgumentException.class, () -> ReplayOptions.parse(
        new String[] {"--dir", directory.toString(), "--broker", "tcp://localhost:1883", "--qos-mixed", "--qos", "2"}));
  }
}
