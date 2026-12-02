package io.mapsmessaging.tools.mqttreplay;

import com.google.gson.Gson;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Offline extraction of all original occurrences of reported missing message keys. */
final class MissingEventExtractor {
  private MissingEventExtractor() {}

  static void extract(Path input, Path report, Path output) throws IOException {
    Map<MessageKey, Long> missing = readMissing(report);
    if (missing.isEmpty()) {
      throw new IllegalArgumentException("Validation report contains no missing message samples");
    }

    Path source = input.toRealPath();
    Path destination = output.toAbsolutePath().normalize();
    // Resolve existing ancestors as well, so a symlink cannot put output into the source tree.
    Path ancestor = destination;
    while (!Files.exists(ancestor)) {
      ancestor = ancestor.getParent();
    }
    Path resolved = ancestor.toRealPath().resolve(ancestor.relativize(destination)).normalize();
    if (resolved.startsWith(source)) {
      throw new IllegalArgumentException("--output-dir must be outside the input directory");
    }
    if (Files.exists(destination)) {
      throw new IllegalArgumentException("--output-dir must not already exist");
    }
    List<Path> files = NdjsonReplayReader.inputFiles(source);
    Files.createDirectories(destination.getParent());
    Files.createDirectory(destination);

    Set<String> topics = new HashSet<>();
    for (MessageKey key : missing.keySet()) {
      topics.add(key.topic());
    }
    System.out.printf(
        "Extracting %,d missing keys across %,d topics from %,d files%n",
        missing.size(), topics.size(), files.size());
    List<Scan> scans =
        NdjsonReplayReader.scanFiles(
            files,
            file ->
                scan(file, destination.resolve(source.relativize(file)), topics, missing.keySet()));
    Map<MessageKey, Long> found = new HashMap<>();
    long total = 0;
    long invalid = 0;
    for (Scan scan : scans) {
      total += scan.records();
      invalid += scan.invalid();
      scan.found().forEach((key, count) -> found.merge(key, count, Long::sum));
    }
    long matchedKeys = 0;
    for (Map.Entry<MessageKey, Long> entry : missing.entrySet()) {
      MessageKey key = entry.getKey();
      long count = found.getOrDefault(key, 0L);
      if (count > 0) {
        matchedKeys++;
      }
      System.out.printf(
          "topic=%s hash=%s reportedMissing=%,d sourceOccurrences=%,d%n",
          key.topic(), key.payloadHash(), entry.getValue(), count);
      if (count < entry.getValue()) {
        System.err.printf(
            "WARNING: fewer source occurrences than reported missing for %s %s%n",
            key.topic(), key.payloadHash());
      }
    }
    System.out.printf(
        "Extraction complete: %,d original records, %,d/%d keys found, %,d invalid source records skipped, output=%s%n",
        total, matchedKeys, missing.size(), invalid, destination);
    if (matchedKeys != missing.size()) {
      System.err.printf(
          "WARNING: %,d missing keys were not found in source logs%n",
          missing.size() - matchedKeys);
    }
  }

  static Map<MessageKey, Long> readMissing(Path report) throws IOException {
    ValidationReport validation;
    try (BufferedReader reader = Files.newBufferedReader(report, StandardCharsets.UTF_8)) {
      validation = new Gson().fromJson(reader, ValidationReport.class);
    }
    if (validation == null || validation.observers() == null) {
      throw new IllegalArgumentException("Invalid validation report");
    }
    Map<MessageKey, Long> missing = new HashMap<>();
    // Observer aggregates may cap samples; use both lists and union keys, never sum observer
    // duplicates.
    for (ValidationReport.ObserverResult observer : validation.observers()) {
      addSamples(observer, missing);
    }
    if (validation.sessions() != null) {
      for (ValidationReport.SessionResult session : validation.sessions()) {
        addSamples(session.validation(), missing);
      }
    }
    return Map.copyOf(missing);
  }

  private static void addSamples(
      ValidationReport.ObserverResult observer, Map<MessageKey, Long> missing) {
    if (observer == null || observer.mismatchSamples() == null) {
      throw new IllegalArgumentException("Invalid observer validation report");
    }
    if (observer.mismatchKeys() > observer.mismatchSamples().size()) {
      System.err.printf(
          "WARNING: %s report contains %,d of %,d mismatch keys; additional session samples may be available%n",
          observer.name(), observer.mismatchSamples().size(), observer.mismatchKeys());
    }
    for (ValidationReport.Mismatch sample : observer.mismatchSamples()) {
      if (sample.expected() <= sample.received()) {
        continue;
      }
      if (sample.topic() == null
          || sample.topic().isBlank()
          || sample.payloadHash() == null
          || !sample.payloadHash().matches("[0-9a-fA-F]{64}")) {
        throw new IllegalArgumentException("Invalid missing-message sample in " + observer.name());
      }
      MessageKey key =
          new MessageKey(sample.topic(), sample.payloadHash().toLowerCase(Locale.ROOT));
      missing.merge(key, sample.expected() - sample.received(), Math::max);
    }
  }

  private static Scan scan(Path input, Path output, Set<String> topics, Set<MessageKey> keys)
      throws IOException {
    // Keep source relative paths and names, including gzip suffix, to preserve timestamp tie
    // ordering.
    Map<MessageKey, Long> found = new HashMap<>();
    long records = 0;
    long invalid = 0;
    BufferedWriter writer = null;
    try (BufferedReader reader = NdjsonReplayReader.open(input)) {
      try {
        String line;
        while ((line = reader.readLine()) != null) {
          if (Thread.currentThread().isInterrupted()) {
            throw new IOException("Interrupted while extracting " + input);
          }
          if (line.isBlank()) {
            continue;
          }
          ReplayEvent event;
          try {
            event = NdjsonReplayDecoder.decode(line, null);
          } catch (RuntimeException exception) {
            invalid++;
            continue;
          }
          if (!topics.contains(event.topic())) {
            continue;
          }
          MessageKey key = MessageKey.of(event.topic(), event.payload());
          if (!keys.contains(key)) {
            continue;
          }
          if (writer == null) {
            Files.createDirectories(output.getParent());
            writer = openOutput(output);
          }
          writer.write(line);
          writer.newLine();
          records++;
          found.merge(key, 1L, Long::sum);
        }
      } finally {
        if (writer != null) {
          writer.close();
        }
      }
    }
    System.out.printf("Scanned %s: %,d matching records%n", input, records);
    return new Scan(records, invalid, found);
  }

  private static BufferedWriter openOutput(Path output) throws IOException {
    if (output.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".gz")) {
      java.io.OutputStream stream =
          Files.newOutputStream(output, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
      try {
        return new BufferedWriter(
            new java.io.OutputStreamWriter(
                new java.util.zip.GZIPOutputStream(stream), StandardCharsets.UTF_8));
      } catch (IOException | RuntimeException exception) {
        try {
          stream.close();
        } catch (IOException cleanup) {
          exception.addSuppressed(cleanup);
        }
        throw exception;
      }
    }
    return Files.newBufferedWriter(
        output, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
  }

  private record Scan(long records, long invalid, Map<MessageKey, Long> found) {}
}
