package io.mapsmessaging.tools.mqttreplay;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/** A dedicated subscription at one independently configured observation point. */
final class MqttObservationClient implements AutoCloseable {
  private static final long OPERATION_TIMEOUT_MS = 15_000;
  private final String name;
  private final String version;
  private final int subscriptionQos;
  private final MqttWireClient client;
  private final AtomicReference<String> failure = new AtomicReference<>();
  private final AtomicLong lastReceived = new AtomicLong();

  MqttObservationClient(String name, String url, ReplayValidationEngine engine) throws Exception {
    this(name, url, engine, "3.1.1", false, null);
  }

  MqttObservationClient(String name, String url, ReplayValidationEngine engine, String version)
      throws Exception {
    this(name, url, engine, version, false, null);
  }

  MqttObservationClient(
      String name,
      String url,
      ReplayValidationEngine engine,
      String version,
      boolean mixed,
      java.util.function.Consumer<ReceivedQosEvent> qosObserver)
      throws Exception {
    this(name, url, engine, version, mixed, qosObserver, ReplayOptions.DEFAULT_TOPIC_ALIAS_MAXIMUM);
  }

  MqttObservationClient(
      String name,
      String url,
      ReplayValidationEngine engine,
      String version,
      boolean mixed,
      java.util.function.Consumer<ReceivedQosEvent> qosObserver,
      int topicAliasMaximum)
      throws Exception {
    subscriptionQos = mixed ? 2 : 1;
    this.name = name;
    this.version = version;
    client =
        MqttWireClient.createWithQos(
            version,
            url,
            "maps-mqtt-mesh-observer-" + UUID.randomUUID(),
            OPERATION_TIMEOUT_MS,
            (topic, payload, qos) -> {
              lastReceived.set(System.nanoTime());
              engine.received(name, topic, payload);
              if (qosObserver != null)
                qosObserver.accept(new ReceivedQosEvent(name, topic, payload, qos));
            },
            this::recordFailure,
            topicAliasMaximum);
  }

  private void recordFailure(String message) {
    String detail = "MQTT " + version + ": " + message;
    if (failure.compareAndSet(null, detail)) {
      System.err.println(name + ": " + detail);
    }
  }

  void start(List<String> filters) throws Exception {
    try {
      client.connect();
      for (String filter : filters) {
        client.subscribe(filter, subscriptionQos);
      }
    } catch (Exception exception) {
      recordFailure(exception.getMessage());
      throw new IllegalStateException(name + ": " + failure.get(), exception);
    }
  }

  boolean connected() {
    return client.isConnected();
  }

  long lastReceived() {
    return lastReceived.get();
  }

  record ReceivedQosEvent(String observer, String topic, byte[] payload, int qos) {}

  String failure() {
    return failure.get();
  }

  @Override
  public void close() throws Exception {
    client.close();
  }
}
