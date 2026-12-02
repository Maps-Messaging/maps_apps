package io.mapsmessaging.tools.mqttreplay;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public record ReplayOptions(
    Path directory,
    String broker,
    double speed,
    boolean sessionPerTopic,
    String sessionPrefix,
    Integer qos,
    List<String> observeUrls,
    String observeTopic,
    long drainMillis,
    Path report,
    boolean noDelay,
    long sessionIdleMillis,
    int sessions,
    int queueDepth,
    int subscriberSessions,
    String mqttVersion,
    int maxInflight,
    int publishTimeoutSeconds,
    Path extractMissing,
    Path outputDirectory,
    boolean verifyCounts,
    URI dumpUrl,
    RetainMode retainMode,
    boolean qosMixed,
    int topicAliasMaximum) {
  public static final int DEFAULT_TOPIC_ALIAS_MAXIMUM = 10240;

  public ReplayOptions {
    observeUrls = List.copyOf(observeUrls);
    if (qosMixed && qos != null)
      throw new IllegalArgumentException("--qos-mixed cannot be combined with --qos");
    java.util.Objects.requireNonNull(retainMode, "retainMode");
    if (dumpUrl != null
        && (!("http".equalsIgnoreCase(dumpUrl.getScheme())
                || "https".equalsIgnoreCase(dumpUrl.getScheme()))
            || dumpUrl.getHost() == null
            || dumpUrl.getFragment() != null
            || dumpUrl.getUserInfo() != null)) {
      throw new IllegalArgumentException(
          "--dump-url must be an absolute HTTP or HTTPS URL without credentials or fragment");
    }
    if ((extractMissing == null) != (outputDirectory == null)) {
      throw new IllegalArgumentException(
          "--extract-missing and --output-dir must be supplied together");
    }
    MqttWireClient.validateVersion(mqttVersion);
    if (topicAliasMaximum < 0 || topicAliasMaximum > 65535) {
      throw new IllegalArgumentException("--topic-alias-maximum must be between 0 and 65535");
    }
    if (publishTimeoutSeconds < 1) {
      throw new IllegalArgumentException("--publish-timeout must be positive");
    }
    if (maxInflight < 1 || maxInflight > 100) {
      throw new IllegalArgumentException("--max-inflight must be between 1 and 100");
    }
    if (subscriberSessions < 1) {
      throw new IllegalArgumentException("--subscriber-sessions must be positive");
    }
  }

  public ReplayOptions(
      Path directory,
      String broker,
      double speed,
      boolean sessionPerTopic,
      String sessionPrefix,
      Integer qos,
      List<String> observeUrls,
      String observeTopic,
      long drainMillis,
      Path report,
      boolean noDelay,
      long sessionIdleMillis,
      int sessions,
      int queueDepth,
      int subscriberSessions,
      String mqttVersion,
      int maxInflight,
      int publishTimeoutSeconds,
      Path extractMissing,
      Path outputDirectory,
      boolean verifyCounts,
      URI dumpUrl,
      RetainMode retainMode,
      boolean qosMixed) {
    this(
        directory,
        broker,
        speed,
        sessionPerTopic,
        sessionPrefix,
        qos,
        observeUrls,
        observeTopic,
        drainMillis,
        report,
        noDelay,
        sessionIdleMillis,
        sessions,
        queueDepth,
        subscriberSessions,
        mqttVersion,
        maxInflight,
        publishTimeoutSeconds,
        extractMissing,
        outputDirectory,
        verifyCounts,
        dumpUrl,
        retainMode,
        qosMixed,
        DEFAULT_TOPIC_ALIAS_MAXIMUM);
  }

  public ReplayOptions(
      Path directory,
      String broker,
      double speed,
      boolean sessionPerTopic,
      String sessionPrefix,
      Integer qos,
      List<String> observeUrls,
      String observeTopic,
      long drainMillis,
      Path report,
      boolean noDelay,
      long sessionIdleMillis,
      int sessions,
      int queueDepth,
      int subscriberSessions,
      String mqttVersion,
      int maxInflight,
      int publishTimeoutSeconds,
      Path extractMissing,
      Path outputDirectory,
      boolean verifyCounts,
      URI dumpUrl) {
    this(
        directory,
        broker,
        speed,
        sessionPerTopic,
        sessionPrefix,
        qos,
        observeUrls,
        observeTopic,
        drainMillis,
        report,
        noDelay,
        sessionIdleMillis,
        sessions,
        queueDepth,
        subscriberSessions,
        mqttVersion,
        maxInflight,
        publishTimeoutSeconds,
        extractMissing,
        outputDirectory,
        verifyCounts,
        dumpUrl,
        RetainMode.ORIGINAL,
        false);
  }

  public ReplayOptions(
      Path directory,
      String broker,
      double speed,
      boolean sessionPerTopic,
      String sessionPrefix,
      Integer qos,
      List<String> observeUrls,
      String observeTopic,
      long drainMillis,
      Path report,
      boolean noDelay,
      long sessionIdleMillis,
      int sessions,
      int queueDepth,
      int subscriberSessions,
      String mqttVersion,
      int maxInflight,
      int publishTimeoutSeconds,
      Path extractMissing,
      Path outputDirectory,
      boolean verifyCounts) {
    this(
        directory,
        broker,
        speed,
        sessionPerTopic,
        sessionPrefix,
        qos,
        observeUrls,
        observeTopic,
        drainMillis,
        report,
        noDelay,
        sessionIdleMillis,
        sessions,
        queueDepth,
        subscriberSessions,
        mqttVersion,
        maxInflight,
        publishTimeoutSeconds,
        extractMissing,
        outputDirectory,
        verifyCounts,
        null);
  }

  public ReplayOptions(
      Path directory,
      String broker,
      double speed,
      boolean sessionPerTopic,
      String sessionPrefix,
      Integer qos,
      List<String> observeUrls,
      String observeTopic,
      long drainMillis,
      Path report,
      boolean noDelay,
      long sessionIdleMillis,
      int sessions,
      int queueDepth,
      int subscriberSessions,
      String mqttVersion,
      int maxInflight,
      int publishTimeoutSeconds,
      Path extractMissing,
      Path outputDirectory) {
    this(
        directory,
        broker,
        speed,
        sessionPerTopic,
        sessionPrefix,
        qos,
        observeUrls,
        observeTopic,
        drainMillis,
        report,
        noDelay,
        sessionIdleMillis,
        sessions,
        queueDepth,
        subscriberSessions,
        mqttVersion,
        maxInflight,
        publishTimeoutSeconds,
        extractMissing,
        outputDirectory,
        false);
  }

  public ReplayOptions(
      Path directory,
      String broker,
      double speed,
      boolean sessionPerTopic,
      String sessionPrefix,
      Integer qos,
      List<String> observeUrls,
      String observeTopic,
      long drainMillis,
      Path report,
      boolean noDelay,
      long sessionIdleMillis,
      int sessions,
      int queueDepth,
      int subscriberSessions,
      String mqttVersion,
      int maxInflight,
      int publishTimeoutSeconds) {
    this(
        directory,
        broker,
        speed,
        sessionPerTopic,
        sessionPrefix,
        qos,
        observeUrls,
        observeTopic,
        drainMillis,
        report,
        noDelay,
        sessionIdleMillis,
        sessions,
        queueDepth,
        subscriberSessions,
        mqttVersion,
        maxInflight,
        publishTimeoutSeconds,
        null,
        null);
  }

  public ReplayOptions(
      Path directory,
      String broker,
      double speed,
      boolean sessionPerTopic,
      String sessionPrefix,
      Integer qos,
      List<String> observeUrls,
      String observeTopic,
      long drainMillis,
      Path report,
      boolean noDelay,
      long sessionIdleMillis,
      int sessions,
      int queueDepth,
      int subscriberSessions,
      String mqttVersion,
      int maxInflight) {
    this(
        directory,
        broker,
        speed,
        sessionPerTopic,
        sessionPrefix,
        qos,
        observeUrls,
        observeTopic,
        drainMillis,
        report,
        noDelay,
        sessionIdleMillis,
        sessions,
        queueDepth,
        subscriberSessions,
        mqttVersion,
        maxInflight,
        30);
  }

  public ReplayOptions(
      Path directory,
      String broker,
      double speed,
      boolean sessionPerTopic,
      String sessionPrefix,
      Integer qos,
      List<String> observeUrls,
      String observeTopic,
      long drainMillis,
      Path report,
      boolean noDelay,
      long sessionIdleMillis,
      int sessions,
      int queueDepth,
      int subscriberSessions,
      String mqttVersion) {
    this(
        directory,
        broker,
        speed,
        sessionPerTopic,
        sessionPrefix,
        qos,
        observeUrls,
        observeTopic,
        drainMillis,
        report,
        noDelay,
        sessionIdleMillis,
        sessions,
        queueDepth,
        subscriberSessions,
        mqttVersion,
        100);
  }

  public ReplayOptions(
      Path directory,
      String broker,
      double speed,
      boolean sessionPerTopic,
      String sessionPrefix,
      int qos,
      List<String> observeUrls,
      String observeTopic,
      long drainMillis,
      Path report,
      boolean noDelay,
      long sessionIdleMillis) {
    this(
        directory,
        broker,
        speed,
        sessionPerTopic,
        sessionPrefix,
        qos,
        observeUrls,
        observeTopic,
        drainMillis,
        report,
        noDelay,
        sessionIdleMillis,
        0,
        100);
  }

  public ReplayOptions(
      Path directory,
      String broker,
      double speed,
      boolean sessionPerTopic,
      String sessionPrefix,
      int qos,
      List<String> observeUrls,
      String observeTopic,
      long drainMillis,
      Path report,
      boolean noDelay,
      long sessionIdleMillis,
      int sessions,
      int queueDepth) {
    this(
        directory,
        broker,
        speed,
        sessionPerTopic,
        sessionPrefix,
        qos,
        observeUrls,
        observeTopic,
        drainMillis,
        report,
        noDelay,
        sessionIdleMillis,
        sessions,
        queueDepth,
        1);
  }

  public ReplayOptions(
      Path directory,
      String broker,
      double speed,
      boolean sessionPerTopic,
      String sessionPrefix,
      int qos,
      List<String> observeUrls,
      String observeTopic,
      long drainMillis,
      Path report,
      boolean noDelay,
      long sessionIdleMillis,
      int sessions,
      int queueDepth,
      int subscriberSessions) {
    this(
        directory,
        broker,
        speed,
        sessionPerTopic,
        sessionPrefix,
        qos,
        observeUrls,
        observeTopic,
        drainMillis,
        report,
        noDelay,
        sessionIdleMillis,
        sessions,
        queueDepth,
        subscriberSessions,
        "3.1.1");
  }

  public static ReplayOptions parse(String[] arguments) {
    Path directory = null;
    String broker = null;
    double speed = 1.0;
    boolean noDelay = false;
    long sessionIdleMillis = 60000;
    boolean sessionPerTopic = false;
    String sessionPrefix = null;
    Integer qos = null;
    int sessions = 0;
    int queueDepth = 100;
    int subscriberSessions = 1;
    String mqttVersion = "3.1.1";
    int maxInflight = 100;
    int publishTimeoutSeconds = 30;
    List<String> observeUrls = new ArrayList<>();
    String observeTopic = "#";
    long drainMillis = 5000;
    Path report = null;
    Path extractMissing = null;
    Path outputDirectory = null;
    boolean verifyCounts = false;
    URI dumpUrl = null;
    RetainMode retainMode = RetainMode.ORIGINAL;
    boolean qosMixed = false;
    int topicAliasMaximum = DEFAULT_TOPIC_ALIAS_MAXIMUM;

    for (int i = 0; i < arguments.length; i++) {
      String option = arguments[i];
      switch (option) {
        case "--dir" -> directory = Path.of(value(arguments, ++i, option));
        case "--broker" -> broker = BrokerUrl.normalize(value(arguments, ++i, option));
        case "--speed" -> speed = Double.parseDouble(value(arguments, ++i, option));
        case "--no-delay" -> noDelay = true;
        case "--session-per-topic" -> sessionPerTopic = true;
        case "--session-prefix" -> sessionPrefix = value(arguments, ++i, option);
        case "--session-idle-ms" ->
            sessionIdleMillis = Long.parseLong(value(arguments, ++i, option));
        case "--sessions" -> {
          sessions = Integer.parseInt(value(arguments, ++i, option));
          if (sessions <= 0) {
            throw new IllegalArgumentException("--sessions must be positive");
          }
        }
        case "--publish-timeout" ->
            publishTimeoutSeconds = Integer.parseInt(value(arguments, ++i, option));
        case "--max-inflight" -> maxInflight = Integer.parseInt(value(arguments, ++i, option));
        case "--mqtt-version" -> mqttVersion = value(arguments, ++i, option);
        case "--topic-alias-maximum" ->
            topicAliasMaximum = Integer.parseInt(value(arguments, ++i, option));
        case "--subscriber-sessions" ->
            subscriberSessions = Integer.parseInt(value(arguments, ++i, option));
        case "--queue-depth" -> queueDepth = Integer.parseInt(value(arguments, ++i, option));
        case "--qos" -> qos = Integer.parseInt(value(arguments, ++i, option));
        case "--qos-mixed" -> qosMixed = true;
        case "--retain" -> retainMode = RetainMode.parse(value(arguments, ++i, option));
        case "--observe" -> observeUrls.add(BrokerUrl.normalize(value(arguments, ++i, option)));
        case "--observe-topic" -> observeTopic = value(arguments, ++i, option);
        case "--drain-ms" -> drainMillis = Long.parseLong(value(arguments, ++i, option));
        case "--report" -> report = Path.of(value(arguments, ++i, option));
        case "--extract-missing" -> extractMissing = Path.of(value(arguments, ++i, option));
        case "--output-dir" -> outputDirectory = Path.of(value(arguments, ++i, option));
        case "--verify-counts" -> verifyCounts = true;
        case "--dump-url" -> dumpUrl = URI.create(value(arguments, ++i, option));
        default -> throw new IllegalArgumentException("Unknown argument: " + option);
      }
    }
    if (directory == null || !Files.isDirectory(directory)) {
      throw new IllegalArgumentException("--dir must name an existing directory");
    }
    if ((extractMissing == null) != (outputDirectory == null)) {
      throw new IllegalArgumentException(
          "--extract-missing and --output-dir must be supplied together");
    }
    if (extractMissing != null && !Files.isRegularFile(extractMissing)) {
      throw new IllegalArgumentException(
          "--extract-missing must name an existing validation report");
    }
    if (extractMissing == null && (broker == null || broker.isBlank())) {
      throw new IllegalArgumentException("--broker is required");
    }
    if (!Double.isFinite(speed) || speed <= 0) {
      throw new IllegalArgumentException("--speed must be finite and positive");
    }
    if (sessionPerTopic && sessionPrefix != null) {
      throw new IllegalArgumentException(
          "--session-per-topic and --session-prefix are mutually exclusive");
    }
    if (sessionPrefix != null) {
      if (sessionPrefix.isBlank()
          || sessionPrefix.equals("/")
          || sessionPrefix.contains("//")
          || sessionPrefix.contains("+")
          || sessionPrefix.contains("#")) {
        throw new IllegalArgumentException("--session-prefix must be a valid MQTT topic prefix");
      }
      while (sessionPrefix.endsWith("/")) {
        sessionPrefix = sessionPrefix.substring(0, sessionPrefix.length() - 1);
      }
    }
    if (queueDepth <= 0) {
      throw new IllegalArgumentException("--queue-depth must be positive");
    }
    if (sessions > 0 && (sessionPerTopic || sessionPrefix != null)) {
      throw new IllegalArgumentException(
          "--sessions cannot be combined with dynamic session modes");
    }
    if (qos != null && (qos < 0 || qos > 2)) {
      throw new IllegalArgumentException("--qos must be 0, 1 or 2");
    }
    if (sessionIdleMillis <= 0) {
      throw new IllegalArgumentException("--session-idle-ms must be positive");
    }
    if (drainMillis < 0) {
      throw new IllegalArgumentException("--drain-ms must be non-negative");
    }
    if (observeTopic.isBlank()) {
      throw new IllegalArgumentException("--observe-topic must not be blank");
    }
    return new ReplayOptions(
        directory,
        broker,
        speed,
        sessionPerTopic,
        sessionPrefix,
        qos,
        observeUrls,
        observeTopic,
        drainMillis,
        report,
        noDelay,
        sessionIdleMillis,
        sessions,
        queueDepth,
        subscriberSessions,
        mqttVersion,
        maxInflight,
        publishTimeoutSeconds,
        extractMissing,
        outputDirectory,
        verifyCounts,
        dumpUrl,
        retainMode,
        qosMixed,
        topicAliasMaximum);
  }

  private static String value(String[] arguments, int index, String option) {
    if (index >= arguments.length || arguments[index].isBlank()) {
      throw new IllegalArgumentException("Missing value for " + option);
    }
    return arguments[index];
  }
}
