package io.mapsmessaging.tools.mqttreplay;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

final class RecorderDumpTrigger implements AutoCloseable {
  private static final long FINAL_RETRY_SECONDS = 120;
  private final URI url;
  private final HttpClient client =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
  private final Map<Route, Sequence> sequences = new HashMap<>();
  private CompletableFuture<Void> request;
  private CompletableFuture<Void> finalRequest;
  private Route firstRoute;
  RecorderDumpTrigger(URI url) {
    this.url = url;
  }

  static RecorderDumpTrigger fromUrl(URI url) {
    if (url == null) {
      System.out.println("Recorder REST trigger disabled (no --dump-url supplied)");
      return null;
    }
    System.out.println("Recorder REST trigger enabled: " + url);
    return new RecorderDumpTrigger(url);
  }

  static URI dumpUri(URI url, String topic) {
    String separator = url.getRawQuery() == null ? "?" : "&";
    return URI.create(
        url.toASCIIString()
            + separator
            + "topic="
            + URLEncoder.encode(topic, StandardCharsets.UTF_8));
  }

  synchronized void submitted(MessageKey key, List<String> targets) {
    if (request != null) return;
    for (String observer : targets) {
      Route route = new Route(observer, key.topic());
      Sequence sequence = sequences.computeIfAbsent(route, ignored -> new Sequence());
      sequence.expected.add(key.payloadHash());
      compare(route, sequence);
      if (request != null) break;
    }
  }

  synchronized void received(String observer, MessageKey key) {
    if (request != null) return;
    Route route = new Route(observer, key.topic());
    Sequence sequence = sequences.computeIfAbsent(route, ignored -> new Sequence());
    sequence.received.add(key.payloadHash());
    compare(route, sequence);
  }

  private void compare(Route route, Sequence sequence) {
    while (!sequence.expected.isEmpty() && !sequence.received.isEmpty()) {
      String expected = sequence.expected.remove();
      String received = sequence.received.remove();
      if (!expected.equals(received)) {
        trigger(route, expected, received);
        return;
      }
    }
    if (sequence.expected.isEmpty() && sequence.received.isEmpty()) sequences.remove(route);
  }

  synchronized void finish(ValidationReport report) {
    if (finalRequest != null) return;
    Route route = null;
    String expected = null;
    for (ValidationReport.ObserverResult observer : report.observers()) {
      for (ValidationReport.Mismatch mismatch : observer.mismatchSamples()) {
        if (route == null || mismatch.expected() > mismatch.received()) {
          route = new Route(observer.name(), mismatch.topic());
          expected = mismatch.payloadHash();
        }
        if (mismatch.expected() > mismatch.received()) break;
      }
      if (route != null
          && expected != null
          && observer.mismatchSamples().stream()
              .anyMatch(mismatch -> mismatch.expected() > mismatch.received())) break;
    }
    if (route == null) route = firstRoute;
    if (route == null) return;
    Route finalRoute = route;
    System.err.printf(
        "Recorder final trigger: observer=%s topic=%s expected=%s%n",
        finalRoute.observer(), finalRoute.topic(), expected);
    sequences.clear();
    // Stop sequence comparison even if final reconciliation is the first trigger.
    if (request == null) request = CompletableFuture.completedFuture(null);
    finalRequest = request.thenRunAsync(() -> sendDump(finalRoute, true));
  }

  private void trigger(Route route, String expected, String received) {
    System.err.printf(
        "Recorder trigger: observer=%s topic=%s expected=%s received=%s%n",
        route.observer(), route.topic(), expected, received);
    firstRoute = route;
    sequences.clear();
    request = CompletableFuture.runAsync(() -> sendDump(route, false));
  }

  private void sendDump(Route route, boolean finalDump) {
    String label = finalDump ? "Recorder final dump" : "Recorder dump";
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(FINAL_RETRY_SECONDS);
    try {
      HttpRequest.Builder builder =
          HttpRequest.newBuilder(dumpUri(url, route.topic())).timeout(Duration.ofSeconds(20));
      String authorization = System.getenv("MAPS_DEBUG_AUTHORIZATION");
      if (authorization != null && !authorization.isBlank())
        builder.header("Authorization", authorization);
      HttpRequest post = builder.POST(HttpRequest.BodyPublishers.noBody()).build();
      while (true) {
        HttpResponse<Void> response = client.send(post, HttpResponse.BodyHandlers.discarding());
        if (response.statusCode() == 202) {
          System.err.println(label + " accepted: HTTP 202 (server writes the dump asynchronously)");
          return;
        }
        if (!finalDump || response.statusCode() != 409 || System.nanoTime() >= deadline) {
          System.err.println(label + " failed: HTTP " + response.statusCode());
          return;
        }
        System.err.println(label + " busy: HTTP 409, retrying in 2 seconds");
        TimeUnit.SECONDS.sleep(2);
      }
    } catch (Exception failure) {
      if (failure instanceof InterruptedException) Thread.currentThread().interrupt();
      System.err.println(label + " failed: " + failure);
    }
  }

  @Override
  public void close() {
    CompletableFuture<Void> pending;
    synchronized (this) {
      pending = finalRequest == null ? request : finalRequest;
    }
    if (pending != null) {
      try {
        pending.get(finalRequest == null ? 25 : FINAL_RETRY_SECONDS + 50, TimeUnit.SECONDS);
      } catch (InterruptedException failure) {
        Thread.currentThread().interrupt();
      } catch (Exception failure) {
        System.err.println("Recorder dump did not complete: " + failure);
      }
    }
  }

  private record Route(String observer, String topic) {}

  private static final class Sequence {
    final ArrayDeque<String> expected = new ArrayDeque<>();
    final ArrayDeque<String> received = new ArrayDeque<>();
  }
}
