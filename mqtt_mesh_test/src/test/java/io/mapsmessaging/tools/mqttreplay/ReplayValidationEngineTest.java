package io.mapsmessaging.tools.mqttreplay;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ReplayValidationEngineTest {
  private static byte[] data(String value) {
    return value.getBytes(StandardCharsets.UTF_8);
  }

  @Test
  void matchesIndependentTopicsDespiteReorderedObservations() {
    ReplayValidationEngine engine = new ReplayValidationEngine(List.of("s1", "s3"));
    engine.published("/a", data("1"));
    engine.published("/b", data("2"));
    engine.received("s1", "/b", data("2"));
    engine.received("s1", "/a", data("1"));
    engine.received("s3", "/a", data("1"));
    engine.received("s3", "/b", data("2"));
    ValidationReport report = engine.snapshot(Map.of());
    assertEquals(2, report.published());
    assertTrue(report.successful());
    assertEquals(2, report.observers().get(0).matched());
    assertEquals(2, report.observers().get(1).matched());
  }

  @Test
  void reportsMissingAndUnmatchedReceivedOccurrences() {
    ReplayValidationEngine engine = new ReplayValidationEngine(List.of("s1"));
    engine.published("/a", data("same"));
    engine.published("/a", data("same"));
    engine.published("/b", data("missing"));
    engine.received("s1", "/a", data("same"));
    engine.received("s1", "/a", data("same"));
    engine.received("s1", "/a", data("same"));
    engine.received("s1", "/other", data("unexpected"));
    ValidationReport.ObserverResult result = engine.snapshot(Map.of()).observers().get(0);
    assertEquals(4, result.received());
    assertEquals(2, result.matched());
    assertEquals(1, result.missing());
    assertEquals(0, result.excess());
    assertEquals(2, result.unexpected());
    assertFalse(result.successful());
  }

  @Test
  void reconcilesReceivedBeforePublishedAndReleasesMatchedKeys() {
    ReplayValidationEngine engine = new ReplayValidationEngine(List.of("s1", "s3"));
    engine.received("s1", "/a", data("same"));
    engine.published("/a", data("same"));
    assertEquals(0, engine.pendingKeyCount("s1"));
    assertEquals(1, engine.pendingKeyCount("s3"));

    engine.received("s3", "/a", data("same"));
    assertEquals(0, engine.pendingKeyCount("s3"));
    ValidationReport report = engine.snapshot(Map.of());
    assertTrue(report.successful());
    assertEquals(1, report.observers().get(0).matched());
    assertEquals(1, report.observers().get(1).matched());
  }

  @Test
  void releasesManyUniqueFullyMatchedKeys() {
    ReplayValidationEngine engine = new ReplayValidationEngine(List.of("s1"));
    for (int i = 0; i < 20000; i++) {
      String topic = "/sensor/" + i;
      engine.published(topic, data("reading-" + i));
      engine.received("s1", topic, data("reading-" + i));
    }
    assertEquals(0, engine.pendingKeyCount("s1"));
    ValidationReport report = engine.snapshot(Map.of());
    assertEquals(20000, report.observers().get(0).matched());
    assertTrue(report.successful());
  }

  @Test
  void reconcilesRepeatedIdenticalEventsWithObservationsFirst() {
    ReplayValidationEngine engine = new ReplayValidationEngine(List.of("s1"));
    engine.received("s1", "/a", data("repeat"));
    engine.received("s1", "/a", data("repeat"));
    engine.published("/a", data("repeat"));
    assertEquals(1, engine.pendingKeyCount("s1"));
    engine.published("/a", data("repeat"));
    assertEquals(0, engine.pendingKeyCount("s1"));
    assertTrue(engine.snapshot(Map.of()).successful());
  }

  @Test
  void reportsSubscriberProgressIndependentlyForEachObserver() {
    ReplayValidationEngine engine = new ReplayValidationEngine(List.of("s1", "s3"));
    engine.published("/a", data("1"));
    engine.received("s1", "/a", data("1"));
    engine.received("s1", "/unexpected", data("x"));

    List<ReplayValidationEngine.ObserverProgress> progress = engine.progress();
    assertEquals("s1", progress.get(0).name());
    assertEquals(2L, progress.get(0).received());
    assertEquals(1L, progress.get(0).matched());
    assertEquals("s3", progress.get(1).name());
    assertEquals(0L, progress.get(1).received());
    assertEquals(0L, progress.get(1).matched());
  }

  @Test
  void verifiesConcurrentRepeatedOccurrencesWithoutRemovingCounters() throws Exception {
    ReplayValidationEngine engine = new ReplayValidationEngine(List.of("s1"), true);
    int iterations = 100000;
    byte[] payload = data("repeat");
    engine.received("s1", "/a", payload);
    try (java.util.concurrent.ExecutorService executor =
        java.util.concurrent.Executors.newFixedThreadPool(4)) {
      java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
      java.util.concurrent.Future<?> p1 =
          executor.submit(
              () -> {
                start.await();
                for (int i = 0; i < iterations; i++) {
                  engine.published("/a", payload);
                }
                return null;
              });
      java.util.concurrent.Future<?> p2 =
          executor.submit(
              () -> {
                start.await();
                for (int i = 0; i < iterations; i++) {
                  engine.published("/a", payload);
                }
                return null;
              });
      java.util.concurrent.Future<?> s1 =
          executor.submit(
              () -> {
                start.await();
                for (int i = 0; i < iterations; i++) {
                  engine.received("s1", "/a", payload);
                }
                return null;
              });
      java.util.concurrent.Future<?> s2 =
          executor.submit(
              () -> {
                start.await();
                for (int i = 0; i < iterations - 4; i++) {
                  engine.received("s1", "/a", payload);
                }
                return null;
              });
      start.countDown();
      p1.get();
      p2.get();
      s1.get();
      s2.get();
    }
    ReplayValidationEngine.CountVerification counts = engine.verifyCounts().get(0);
    assertEquals(200000, counts.published());
    assertEquals(199997, counts.received());
    assertEquals(3, counts.missing());
    assertEquals(1, counts.keys());
    assertEquals(0, counts.disagreements());
    assertTrue(counts.agrees(engine.snapshot(Map.of()).observers().get(0)));
    for (int i = 0; i < 3; i++) {
      engine.received("s1", "/a", payload);
    }
    assertEquals(0, engine.pendingKeyCount("s1"));
    assertEquals(1, engine.verifyCounts().get(0).keys());
    assertEquals(200000, engine.verifyCounts().get(0).matched());
  }

  @Test
  void verifiesUnexpectedAndIndependentObserverCounts() {
    ReplayValidationEngine engine = new ReplayValidationEngine(List.of("s1", "s2"), true);
    engine.published("/a", data("x"), List.of("s1"));
    engine.received("s1", "/a", data("x"));
    engine.received("s2", "/a", data("x"));
    List<ReplayValidationEngine.CountVerification> checks = engine.verifyCounts();
    assertEquals(1, checks.get(0).matched());
    assertEquals(0, checks.get(0).missing());
    assertEquals(1, checks.get(1).unexpected());
    assertEquals(0, checks.get(1).published());
    assertTrue(checks.get(1).agrees(engine.snapshot(Map.of()).observers().get(1)));
    assertTrue(new ReplayValidationEngine(List.of("s1")).verifyCounts().isEmpty());
  }

  @Test
  void recordsObserverErrors() {
    ReplayValidationEngine engine = new ReplayValidationEngine(List.of("s1"));
    ValidationReport.ObserverResult result =
        engine.snapshot(Map.of("s1", "Connection lost")).observers().get(0);
    assertEquals("Connection lost", result.error());
    assertFalse(result.successful());
  }
}
