package io.mapsmessaging.tools.mqttreplay;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.IMqttActionListener;
import org.eclipse.paho.client.mqttv3.IMqttToken;
import org.eclipse.paho.client.mqttv3.MqttAsyncClient;
import org.eclipse.paho.client.mqttv3.MqttCallback;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;

final class Paho3WireClient implements MqttWireClient {
  private final MqttAsyncClient client;
  private final String version;
  private final long timeout;
  private final boolean publisher;
  private int maxInflight;

  Paho3WireClient(
      String version,
      String url,
      String id,
      long timeout,
      MqttWireClient.QosReceiver received,
      Consumer<String> disconnected)
      throws Exception {
    this.version = version;
    this.timeout = timeout;
    publisher = received == null;
    client = new MqttAsyncClient(url, id, new MemoryPersistence());
    if (received != null) {
      client.setCallback(
          new MqttCallback() {
            public void connectionLost(Throwable cause) {
              disconnected.accept(
                  cause == null ? "Connection lost" : "Connection lost: " + cause.getMessage());
            }

            public void messageArrived(String topic, MqttMessage message) {
              received.received(topic, message.getPayload(), message.getQos());
            }

            public void deliveryComplete(IMqttDeliveryToken token) {}
          });
    }
  }

  private void await(IMqttToken token) throws Exception {
    if (timeout < 0) {
      token.waitForCompletion();
    } else {
      token.waitForCompletion(timeout);
    }
  }

  public void connect() throws Exception {
    MqttConnectOptions options = new MqttConnectOptions();
    options.setMqttVersion(
        "3.1".equals(version)
            ? MqttConnectOptions.MQTT_VERSION_3_1
            : MqttConnectOptions.MQTT_VERSION_3_1_1);
    options.setCleanSession(true);
    options.setAutomaticReconnect(false);
    if (publisher) {
      options.setMaxInflight(1000);
    }
    maxInflight = options.getMaxInflight();
    await(client.connect(options));
  }

  public void publish(ReplayEvent event) throws Exception {
    CompletableFuture<Void> result = publishAsync(event);
    if (timeout < 0) {
      result.get();
    } else {
      result.get(timeout, TimeUnit.MILLISECONDS);
    }
  }

  public CompletableFuture<Void> publishAsync(ReplayEvent event) throws Exception {
    CompletableFuture<Void> result = new CompletableFuture<>();
    client.publish(
        event.topic(),
        event.payload(),
        event.qos(),
        event.retain(),
        null,
        new IMqttActionListener() {
          public void onSuccess(IMqttToken token) {
            result.complete(null);
          }

          public void onFailure(IMqttToken token, Throwable failure) {
            result.completeExceptionally(failure);
          }
        });
    return result;
  }

  public int outboundLimit() {
    return maxInflight;
  }

  public int inFlightCount() {
    return client.getInFlightMessageCount();
  }

  public void subscribe(String filter, int qos) throws Exception {
    IMqttToken token = client.subscribe(filter, qos);
    await(token);
    MqttWireClient.requireSuback(filter, qos, token.getGrantedQos());
  }

  public String publicationDiagnostics() {
    try {
      IMqttDeliveryToken[] tokens = client.getPendingDeliveryTokens();
      String ids =
          java.util.Arrays.stream(tokens)
              .map(token -> token.getMessageId() + ":" + token.isComplete())
              .collect(java.util.stream.Collectors.joining(","));
      return "client="
          + client.getClientId()
          + ", connected="
          + client.isConnected()
          + ", pending="
          + tokens.length
          + ", inFlight="
          + client.getInFlightMessageCount()
          + ", maxInflight="
          + maxInflight
          + ", tokens(id:complete)=["
          + ids
          + "]";
    } catch (RuntimeException failure) {
      return "diagnostics unavailable: " + failure;
    }
  }

  public boolean isConnected() {
    return client.isConnected();
  }

  public void close() throws Exception {
    try {
      if (client.isConnected()) {
        await(client.disconnect());
      }
    } finally {
      client.close();
    }
  }
}
