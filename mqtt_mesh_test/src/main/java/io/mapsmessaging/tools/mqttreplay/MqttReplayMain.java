package io.mapsmessaging.tools.mqttreplay;

import java.util.logging.Level;
import java.util.logging.Logger;

public final class MqttReplayMain {
  private static final Logger PAHO_CLIENT_STATE_LOGGER =
      Logger.getLogger("org.eclipse.paho.mqttv5.client.internal.ClientState");

  private MqttReplayMain() {}

  static void main(String[] args) {
    PAHO_CLIENT_STATE_LOGGER.setLevel(Level.WARNING);
    try {
      ReplayOptions options = ReplayOptions.parse(args);
      if (options.extractMissing() != null) {
        MissingEventExtractor.extract(
            options.directory(), options.extractMissing(), options.outputDirectory());
      } else {
        replay(options);
      }
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      System.err.println("Replay interrupted");
      System.exit(130);
    } catch (Exception exception) {
      System.err.println("Replay failed: " + exception.getMessage());
      Throwable cause = exception.getCause();
      while (cause != null) {
        System.err.println(
            "Caused by: " + cause.getClass().getSimpleName() + ": " + cause.getMessage());
        cause = cause.getCause();
      }
      System.exit(1);
    }
  }

  static int mixedQos(long eventIndex) {
    return (int) (eventIndex % 3);
  }

  static void replay(ReplayOptions options) throws Exception {
    System.out.println("MQTT protocol version: " + options.mqttVersion());
    if ("5.0".equals(options.mqttVersion())) {
      System.out.println("Observer Topic Alias Maximum: " + options.topicAliasMaximum());
    }
    System.out.println(
        "RETAIN mode: " + options.retainMode().name().toLowerCase(java.util.Locale.ROOT));
    long count = 0;
    long lastCompleted = 0;
    long[] submittedByQos = new long[3];
    ReplayScheduler scheduler = new ReplayScheduler(options.speed(), options.noDelay());
    try (NdjsonReplayReader reader =
            new NdjsonReplayReader(options.directory(), options.qos(), options.retainMode());
        ValidationCoordinator validation =
            new ValidationCoordinator(options, reader.topicCounts());
        MqttReplayPublisher publisher =
            new MqttReplayPublisher(
                options.broker(),
                options.sessionPerTopic(),
                options.sessionPrefix(),
                options.sessionIdleMillis(),
                options.sessions(),
                options.queueDepth(),
                event -> {
                  if (!options.observeUrls().isEmpty()) {
                    validation.published(event);
                  }
                },
                options.mqttVersion(),
                options.maxInflight(),
                options.publishTimeoutSeconds())) {
      validation.start();
      if (options.sessions() > 0) {
        System.out.println(
            "Publishing with a fixed session pool; published counts indicate client publish completion, not broker ingestion at QoS 0");
      }
      long lastReportNanos = System.nanoTime();
      ReplayEvent event;
      while ((event = reader.next()) != null) {
        if (options.qosMixed())
          event =
              new ReplayEvent(
                  event.timestamp(),
                  event.topic(),
                  event.payload(),
                  mixedQos(count),
                  event.retain());
        scheduler.await(event.timestamp());
        validation.requireHealthyObservers();
        validation.submitted(event);
        publisher.publish(event);
        if (options.qosMixed()) submittedByQos[event.qos()]++;
        if (options.sessions() == 0 && !options.observeUrls().isEmpty()) {
          validation.published(event);
        }
        count++;
        if (count % 10000 == 0) {
          long now = System.nanoTime();
          long completed = options.sessions() == 0 ? count : publisher.completedCount();
          double eventsPerSecond =
              (completed - lastCompleted) * 1_000_000_000.0 / Math.max(1L, now - lastReportNanos);
          long totalRecords = reader.totalRecords();
          long recordsRead = reader.recordsRead();
          double progress = totalRecords == 0 ? 100.0 : 100.0 * recordsRead / totalRecords;
          System.out.printf(
              "Published %,d events using %d sessions (MQTT %s) (%,.0f events/sec) (%.1f%% read: %,d/%,d records)%s%n",
              completed,
              publisher.sessionCount(),
              options.mqttVersion(),
              eventsPerSecond,
              progress,
              recordsRead,
              totalRecords,
              options.observeUrls().isEmpty() ? "" : validation.progress());
          lastCompleted = completed;
          lastReportNanos = now;
        }
      }
      validation.requireHealthyObservers();
      publisher.drain();
      validation.requireHealthyObservers();
      if (options.sessions() > 0 && count != publisher.completedCount()) {
        throw new IllegalStateException("Publishing pool did not complete all accepted events");
      }
      System.out.printf(
          "Completed: %,d events, %,d invalid records skipped, %d sessions%n",
          count, reader.skippedRecords(), publisher.sessionCount());
      if (options.qosMixed())
        System.out.printf(
            "Mixed QoS submitted: 0=%,d 1=%,d 2=%,d%n",
            submittedByQos[0], submittedByQos[1], submittedByQos[2]);
      if (!options.observeUrls().isEmpty() && !validation.finish().successful()) {
        throw new IllegalStateException("One or more MQTT observation points failed validation");
      }
    }
  }
}
