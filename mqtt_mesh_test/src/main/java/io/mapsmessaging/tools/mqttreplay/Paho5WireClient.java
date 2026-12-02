package io.mapsmessaging.tools.mqttreplay;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.eclipse.paho.mqttv5.client.MqttActionListener;
import org.eclipse.paho.mqttv5.client.IMqttToken;
import org.eclipse.paho.mqttv5.client.MqttAsyncClient;
import org.eclipse.paho.mqttv5.client.MqttCallback;
import org.eclipse.paho.mqttv5.client.MqttConnectionOptions;
import org.eclipse.paho.mqttv5.client.MqttDisconnectResponse;
import org.eclipse.paho.mqttv5.client.persist.MemoryPersistence;
import org.eclipse.paho.mqttv5.common.MqttException;
import org.eclipse.paho.mqttv5.common.MqttMessage;
import org.eclipse.paho.mqttv5.common.packet.MqttProperties;

final class Paho5WireClient implements MqttWireClient {
  private final MqttAsyncClient client;
  private final long timeout;
  private final int topicAliasMaximum;
  private int maxInflight = 65535;

  Paho5WireClient(String url, String id, long timeout,
                  MqttWireClient.QosReceiver received, Consumer<String> disconnected) throws Exception {
    this(url, id, timeout, received, disconnected, received == null ? 0 : ReplayOptions.DEFAULT_TOPIC_ALIAS_MAXIMUM);
  }

  Paho5WireClient(String url, String id, long timeout,
                  MqttWireClient.QosReceiver received, Consumer<String> disconnected, int topicAliasMaximum) throws Exception {
    this.timeout = timeout;
    this.topicAliasMaximum = topicAliasMaximum;
    client = new MqttAsyncClient(url, id, new MemoryPersistence());
    if (received != null) {
      client.setCallback(new MqttCallback() {
        public void disconnected(MqttDisconnectResponse response) {
          disconnected.accept("Connection lost: " + response);
        }

        public void mqttErrorOccurred(MqttException exception) {
          disconnected.accept("MQTT error: " + exception.getMessage());
        }

        public void messageArrived(String topic, MqttMessage message) {
          received.received(topic, message.getPayload(), message.getQos());
        }

        public void deliveryComplete(IMqttToken token) {
        }

        public void connectComplete(boolean reconnect, String serverURI) {
        }

        public void authPacketArrived(int reasonCode, MqttProperties properties) {
        }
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
    MqttConnectionOptions options = new MqttConnectionOptions();
    options.setCleanStart(true);
    options.setSessionExpiryInterval(0L);
    options.setAutomaticReconnect(false);
    options.setTopicAliasMaximum(topicAliasMaximum);
    IMqttToken token = client.connect(options);
    await(token);
    MqttProperties properties = token.getResponseProperties();
    if (properties != null && properties.getReceiveMaximum() != null) {
      maxInflight = properties.getReceiveMaximum();
    }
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
    client.publish(event.topic(), event.payload(), event.qos(), event.retain(), null, new MqttActionListener() {
      public void onSuccess(IMqttToken token) {
        int[] reasons = token.getReasonCodes();
        if (reasons != null) {
          for (int reason : reasons) {
            if (reason >= 128) {
              result.completeExceptionally(new IllegalStateException("MQTT 5.0 publish rejected, reason code " + reason));
              return;
            }
          }
        }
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
    MqttWireClient.requireSuback(filter, qos, token.getReasonCodes());
  }

  public String publicationDiagnostics() {
    try {
      IMqttToken[] tokens = client.getPendingTokens();
      String ids = java.util.Arrays.stream(tokens)
          .map(token -> token.getMessageId() + ":" + token.isComplete())
          .collect(java.util.stream.Collectors.joining(","));
      return "client=" + client.getClientId() + ", connected=" + client.isConnected()
          + ", pending=" + tokens.length + ", inFlight=" + client.getInFlightMessageCount()
          + ", serverReceiveMaximum=" + maxInflight + ", tokens(id:complete)=[" + ids + "]";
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
