package io.mapsmessaging.tools.mqttreplay;

public enum RetainMode {
  ORIGINAL,
  FALSE,
  TRUE;

  static RetainMode parse(String value) {
    return switch (value) {
      case "original" -> ORIGINAL;
      case "false" -> FALSE;
      case "true" -> TRUE;
      default -> throw new IllegalArgumentException("--retain must be original, false or true");
    };
  }
}
