package io.mapsmessaging.tools.mqttreplay;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.GZIPOutputStream;
import static org.junit.jupiter.api.Assertions.*;

class MissingEventExtractorTest {
  @TempDir Path temp;

  private static ValidationReport.Mismatch mismatch(
      String topic, String payload, long expected, long received) {
    return new ValidationReport.Mismatch(
        topic,
        MessageKey.of(topic, payload.getBytes(StandardCharsets.UTF_8)).payloadHash(),
        expected,
        received);
  }

  @Test
  void extractsOriginalOccurrencesFromPlainAndGzipIncludingSessionOnlyKeys() throws Exception {
    Path input = Files.createDirectory(temp.resolve("input"));
    Path output = temp.resolve("output");
    String first =
        "{\"timestamp\":\"2026-01-01T00:00:00Z\",\"topic\":\"a\",\"payload\":\"x\",\"qos\":1,\"retain\":true}";
    String second =
        "{\"timestamp\":\"2026-01-01T00:00:00Z\",\"topic\":\"a\",\"opaqueData\":\"eA==\",\"qos\":0}";
    String third =
        "{\"timestamp\":\"2026-01-01T00:00:01Z\",\"topic\":\"b\",\"payload\":\"y\",\"qos\":2}";
    String other = "{\"timestamp\":\"2026-01-01T00:00:02Z\",\"topic\":\"a\",\"payload\":\"other\"}";
    Files.writeString(input.resolve("a.ndjson"), first + "\n" + other + "\n");
    Path nested = Files.createDirectory(input.resolve("nested"));
    try (GZIPOutputStream gzip =
        new GZIPOutputStream(Files.newOutputStream(nested.resolve("b.ndjson.gz")))) {
      gzip.write((second + "\n" + third + "\n").getBytes(StandardCharsets.UTF_8));
    }
    ValidationReport.Mismatch x = mismatch("a", "x", 1, 0);
    ValidationReport.Mismatch y = mismatch("b", "y", 1, 0);
    ValidationReport.ObserverResult aggregate = observer("observer", 2, List.of(x));
    ValidationReport.ObserverResult session = observer("session", 2, List.of(x, y));
    Path report =
        writeReport(
            new ValidationReport(
                4,
                List.of(aggregate),
                List.of(new ValidationReport.SessionResult("session", 2, 2, 4, 4, true, session))));
    MissingEventExtractor.extract(input, report, output);
    assertEquals(List.of(first), Files.readAllLines(output.resolve("a.ndjson")));
    try (java.io.BufferedReader reader =
        NdjsonReplayReader.open(output.resolve("nested/b.ndjson.gz"))) {
      assertEquals(second, reader.readLine());
      assertEquals(third, reader.readLine());
      assertNull(reader.readLine());
    }
    try (NdjsonReplayReader reader = new NdjsonReplayReader(output, null)) {
      assertEquals(3, reader.totalRecords());
      ReplayEvent a = reader.next();
      assertEquals(1, a.qos());
      assertEquals(0, reader.next().qos());
      assertEquals(2, reader.next().qos());
      assertNull(reader.next());
    }
  }

  @Test
  void ignoresUnexpectedKeysAndUnionsRepeatedSamples() throws Exception {
    ValidationReport.Mismatch x = mismatch("a", "x", 3, 1);
    Path report =
        writeReport(
            new ValidationReport(
                3,
                List.of(
                    observer("a", 2, List.of(x, mismatch("b", "y", 0, 1))),
                    observer("b", 1, List.of(x)))));
    assertEquals(
        java.util.Map.of(MessageKey.of("a", "x".getBytes(StandardCharsets.UTF_8)), 2L),
        MissingEventExtractor.readMissing(report));
  }

  @Test
  void rejectsOutputInsideInputOrExistingDirectory() throws Exception {
    Path input = Files.createDirectory(temp.resolve("input"));
    Path report =
        writeReport(
            new ValidationReport(1, List.of(observer("a", 1, List.of(mismatch("a", "x", 1, 0))))));
    assertThrows(
        IllegalArgumentException.class,
        () -> MissingEventExtractor.extract(input, report, input.resolve("output")));
    assertThrows(
        IllegalArgumentException.class, () -> MissingEventExtractor.extract(input, report, temp));
  }

  @Test
  void extractionOptionsDoNotRequireBroker() throws Exception {
    Path input = Files.createDirectory(temp.resolve("input"));
    Path report = writeReport(new ValidationReport(0, List.of()));
    Path output = temp.resolve("output");
    ReplayOptions options =
        ReplayOptions.parse(
            new String[] {
              "--dir",
              input.toString(),
              "--extract-missing",
              report.toString(),
              "--output-dir",
              output.toString()
            });
    assertNull(options.broker());
    assertEquals(report, options.extractMissing());
    assertEquals(output, options.outputDirectory());
    assertThrows(
        IllegalArgumentException.class,
        () -> ReplayOptions.parse(new String[] {"--dir", input.toString()}));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            ReplayOptions.parse(
                new String[] {"--dir", input.toString(), "--extract-missing", report.toString()}));
  }

  private Path writeReport(ValidationReport report) throws Exception {
    Path path = temp.resolve("report.json");
    Files.writeString(path, new Gson().toJson(report));
    return path;
  }

  private static ValidationReport.ObserverResult observer(
      String name, long keys, List<ValidationReport.Mismatch> samples) {
    return new ValidationReport.ObserverResult(name, 0, 0, 1, 0, 0, null, keys, samples);
  }
}
