package io.mapsmessaging.tools.mqttreplay;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/** Reconciles observations as they arrive without retaining fully matched message keys. */
final class ReplayValidationEngine {
  private static final int MAX_MISMATCH_SAMPLES = 100;
  private final Map<String, ObserverState> observers = new LinkedHashMap<>();
  private final LongAdder sent = new LongAdder();
  private RecorderDumpTrigger diagnostic;

  ReplayValidationEngine(List<String> observerNames) {
    this(observerNames, false);
  }

  ReplayValidationEngine(List<String> observerNames, boolean verifyCounts) {
    for (String name : observerNames) {
      if (observers.putIfAbsent(name, new ObserverState(verifyCounts)) != null) {
        throw new IllegalArgumentException("Duplicate observer name: " + name);
      }
    }
  }

  void setDiagnostic(RecorderDumpTrigger diagnostic) {
    this.diagnostic = diagnostic;
  }

  void published(String topic, byte[] payload) {
    published(topic, payload, observers.keySet());
  }

  void published(String topic, byte[] payload, Iterable<String> targets) {
    MessageKey key = MessageKey.of(topic, payload);
    for (String target : targets) {
      ObserverState observer = observers.get(target);
      if (observer.cumulative != null) {
        observer
            .cumulative
            .computeIfAbsent(key, ignored -> new EventCounter())
            .published
            .increment();
      }
      observer.expected.increment();
      observer.pending.compute(
          key,
          (ignored, count) -> {
            long previous = count == null ? 0 : count;
            if (previous < 0) {
              observer.matched.increment();
            }
            long remaining = previous + 1;
            return remaining == 0 ? null : remaining;
          });
    }
    sent.increment();
  }

  void received(String observerName, String topic, byte[] payload) {
    ObserverState observer = observers.get(observerName);
    if (observer == null) {
      throw new IllegalArgumentException("Unknown observer: " + observerName);
    }
    MessageKey key = MessageKey.of(topic, payload);
    if (diagnostic != null) diagnostic.received(observerName, key);
    if (observer.cumulative != null) {
      observer.cumulative.computeIfAbsent(key, ignored -> new EventCounter()).received.increment();
    }
    observer.pending.compute(
        key,
        (ignored, count) -> {
          long previous = count == null ? 0 : count;
          if (previous > 0) {
            observer.matched.increment();
          }
          long remaining = previous - 1;
          return remaining == 0 ? null : remaining;
        });
    observer.received.increment();
  }

  ValidationReport snapshot(Map<String, String> observerErrors) {
    List<ValidationReport.ObserverResult> results = new ArrayList<>();
    for (Map.Entry<String, ObserverState> entry : observers.entrySet()) {
      String name = entry.getKey();
      ObserverState observer = entry.getValue();
      long missing = 0;
      long unexpected = 0;
      long mismatchKeys = 0;
      List<ValidationReport.Mismatch> samples = new ArrayList<>();
      for (Map.Entry<MessageKey, Long> item : observer.pending.entrySet()) {
        long difference = item.getValue();
        if (difference == 0) {
          continue;
        }
        mismatchKeys++;
        if (difference > 0) {
          missing += difference;
        } else {
          unexpected -= difference;
        }
        if (samples.size() < MAX_MISMATCH_SAMPLES) {
          samples.add(
              new ValidationReport.Mismatch(
                  item.getKey().topic(),
                  item.getKey().payloadHash(),
                  Math.max(0L, difference),
                  Math.max(0L, -difference)));
        }
      }
      results.add(
          new ValidationReport.ObserverResult(
              name,
              observer.received.sum(),
              observer.matched.sum(),
              missing,
              0,
              unexpected,
              observerErrors.get(name),
              mismatchKeys,
              samples));
    }
    return new ValidationReport(sent.sum(), results);
  }

  List<ObserverProgress> progress() {
    List<ObserverProgress> result = new ArrayList<>(observers.size());
    for (Map.Entry<String, ObserverState> entry : observers.entrySet()) {
      ObserverState observer = entry.getValue();
      result.add(
          new ObserverProgress(
              entry.getKey(),
              observer.received.sum(),
              observer.matched.sum(),
              observer.expected.sum()));
    }
    return result;
  }

  int pendingKeyCount(String observerName) {
    ObserverState observer = observers.get(observerName);
    if (observer == null) {
      throw new IllegalArgumentException("Unknown observer: " + observerName);
    }
    return observer.pending.size();
  }

  List<CountVerification> verifyCounts() {
    List<CountVerification> results = new ArrayList<>();
    for (Map.Entry<String, ObserverState> entry : observers.entrySet()) {
      ObserverState observer = entry.getValue();
      if (observer.cumulative == null) {
        continue;
      }
      long published = 0;
      long received = 0;
      long matched = 0;
      long missing = 0;
      long unexpected = 0;
      long disagreements = 0;
      List<CountDifference> differences = new ArrayList<>();
      for (Map.Entry<MessageKey, EventCounter> item : observer.cumulative.entrySet()) {
        MessageKey key = item.getKey();
        long pub = item.getValue().published.sum();
        long sub = item.getValue().received.sum();
        long difference = pub - sub;
        long pending = observer.pending.getOrDefault(key, 0L);
        published += pub;
        received += sub;
        matched += Math.min(pub, sub);
        missing += Math.max(0L, difference);
        unexpected += Math.max(0L, -difference);
        if (difference != pending) {
          disagreements++;
        }
        if (difference != 0 || difference != pending) {
          differences.add(new CountDifference(key.topic(), key.payloadHash(), pub, sub, pending));
        }
      }
      for (Map.Entry<MessageKey, Long> item : observer.pending.entrySet()) {
        if (!observer.cumulative.containsKey(item.getKey())) {
          disagreements++;
          differences.add(
              new CountDifference(
                  item.getKey().topic(), item.getKey().payloadHash(), 0, 0, item.getValue()));
        }
      }
      results.add(
          new CountVerification(
              entry.getKey(),
              published,
              received,
              matched,
              missing,
              unexpected,
              observer.cumulative.size(),
              disagreements,
              List.copyOf(differences)));
    }
    return List.copyOf(results);
  }

  record ObserverProgress(String name, long received, long matched, long expected) {}

  record CountDifference(
      String topic, String payloadHash, long published, long received, long pending) {}

  record CountVerification(
      String name,
      long published,
      long received,
      long matched,
      long missing,
      long unexpected,
      long keys,
      long disagreements,
      List<CountDifference> differences) {
    boolean agrees(ValidationReport.ObserverResult result) {
      return disagreements == 0
          && received == result.received()
          && matched == result.matched()
          && missing == result.missing()
          && unexpected == result.unexpected();
    }
  }

  private static final class EventCounter {
    private final LongAdder published = new LongAdder();
    private final LongAdder received = new LongAdder();
  }

  private static final class ObserverState {
    private final ConcurrentHashMap<MessageKey, EventCounter> cumulative;
    private final ConcurrentHashMap<MessageKey, Long> pending = new ConcurrentHashMap<>();
    private final LongAdder expected = new LongAdder();
    private final LongAdder received = new LongAdder();
    private final LongAdder matched = new LongAdder();
    private ObserverState(boolean verifyCounts) {
      cumulative = verifyCounts ? new ConcurrentHashMap<>() : null;
    }
  }
}
