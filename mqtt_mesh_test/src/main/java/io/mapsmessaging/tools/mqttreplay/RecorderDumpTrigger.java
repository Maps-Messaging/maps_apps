package io.mapsmessaging.tools.mqttreplay;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

final class RecorderDumpTrigger implements AutoCloseable {
  private record Route(String observer, String topic) {}
  private static final class Sequence {
    final ArrayDeque<String> expected = new ArrayDeque<>();
    final ArrayDeque<String> received = new ArrayDeque<>();
  }

  private final URI url;
  private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
  private final Map<Route, Sequence> sequences = new HashMap<>();
  private CompletableFuture<Void> request;

  RecorderDumpTrigger(URI url) { this.url = url; }

  static RecorderDumpTrigger fromUrl(URI url) {
    if (url == null) {
      System.out.println("Recorder REST trigger disabled (no --dump-url supplied)");
      return null;
    }
    System.out.println("Recorder REST trigger enabled: " + url);
    return new RecorderDumpTrigger(url);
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
    if (request != null) return;
    for (ValidationReport.ObserverResult observer : report.observers()) {
      for (ValidationReport.Mismatch mismatch : observer.mismatchSamples()) {
        trigger(new Route(observer.name(), mismatch.topic()), mismatch.payloadHash(), "final reconciliation mismatch");
        return;
      }
    }
  }

  private void trigger(Route route, String expected, String received) {
    System.err.printf("Recorder trigger: observer=%s topic=%s expected=%s received=%s%n",
        route.observer(), route.topic(), expected, received);
    sequences.clear();
    request = CompletableFuture.runAsync(() -> {
      try {
        HttpRequest.Builder builder = HttpRequest.newBuilder(dumpUri(url, route.topic())).timeout(Duration.ofSeconds(20));
        String authorization = System.getenv("MAPS_DEBUG_AUTHORIZATION");
        if (authorization != null && !authorization.isBlank()) builder.header("Authorization", authorization);
        HttpResponse<Void> response = client.send(builder.POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.discarding());
        if (response.statusCode() != 202) {
          System.err.println("Recorder dump failed: HTTP " + response.statusCode());
          return;
        }
        System.err.println("Recorder dump accepted: HTTP 202 (server writes the dump asynchronously)");
      } catch (Exception failure) {
        if (failure instanceof InterruptedException) Thread.currentThread().interrupt();
        System.err.println("Recorder dump failed: " + failure);
      }
    });
  }

  static URI dumpUri(URI url, String topic) {
    String separator = url.getRawQuery() == null ? "?" : "&";
    return URI.create(url.toASCIIString() + separator + "topic=" + URLEncoder.encode(topic, StandardCharsets.UTF_8));
  }

  @Override
  public void close() {
    CompletableFuture<Void> pending;
    synchronized (this) { pending = request; }
    if (pending != null) {
      try {
        pending.get(25, TimeUnit.SECONDS);
      } catch (InterruptedException failure) {
        Thread.currentThread().interrupt();
      } catch (Exception failure) {
        System.err.println("Recorder dump did not complete: " + failure);
      }
    }
  }
}
