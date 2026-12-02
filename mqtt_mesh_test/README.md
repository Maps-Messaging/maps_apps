# Maps MQTT mesh test

Replay recorded MQTT events from MAPS logger NDJSON logs, optionally validating delivery at any number of MQTT observation URLs. The first workload is the REPMUS archive; the test is independent of that dataset.

```bash
# Original replay-only behaviour (no subscribers)
maps-mqtt-mesh-test --dir /data/repmus --broker tcp://s1:1883 --speed 100

# Independently observe ingress, intermediate and egress brokers
maps-mqtt-mesh-test --dir /data/repmus --broker tcp://s1:1883 --speed 100 \
  --session-prefix /main_folder/sub_folder \
  --observe tcp://s1:1883 --observe tcp://s2:1883 --observe tcp://s3:1883 \
  --observe-topic '/#' --drain-ms 15000 --report results.json
```

Both `maps-mqtt-mesh-test` and the backwards-compatible `maps-mqtt-replay` launcher use the same shaded JAR and options.

## Options

- `--dir`: Directory of timestamp-ordered `.ndjson` and `.ndjson.gz` files (scanned recursively, streaming merge). The parallel startup scan counts records and reports the largest valid MQTT 3.1.1 PUBLISH packet, including topic, file and line number, before publishing begins. Packet size includes the MQTT fixed header, encoded remaining length, UTF-8 topic, QoS packet identifier and payload. The scan decodes each record once and may take longer than counting lines alone.
- `--broker`: MQTT publishing URL.
- `--mqtt-version 3.1|3.1.1|5.0`: Protocol for all publishing and observation sessions (default `3.1.1`). MQTT 5 uses clean start and zero session expiry; shared subscriptions are not enabled. The startup packet-size estimate remains the MQTT 3.1.1 encoding estimate.
- `--topic-alias-maximum N`: MQTT 5 observer receive Topic Alias Maximum (0–65535, default 1024). Zero disables server-to-observer aliases; ignored for MQTT 3.x. Publisher-to-server alias negotiation is unchanged.
- `--speed`: Replay factor, default `1.0`; existing timing and publish-session behaviour is unchanged.
- `--no-delay`: Publish events back-to-back, with no intentional timestamp-based waits. Overrides timing from `--speed` if both are supplied; MQTT publication itself can still block.
- `--session-per-topic`: One publishing session per complete topic.
- `--session-prefix`: One publishing session per immediate child beneath the configured path. Mutually exclusive with `--session-per-topic`.
- `--sessions N`: Fixed pool of N concurrent publishing sessions, selected by the full topic hash. Preserves per-topic publish order. Mutually exclusive with `--session-per-topic` and `--session-prefix`; when omitted, existing session modes apply.
- `--max-inflight N`: Application publication window per fixed-pool session (1–100, default 100). MQTT 3 uses a Paho limit of 1000; MQTT 5 respects the broker Receive Maximum. Completion callbacks release application credits, and successful publications are counted in submission order. The dynamic session modes remain sequential.
- `--publish-timeout N`: Fixed-pool publication completion and persistent in-flight pressure timeout in seconds (positive integer, default 30); for example, `--publish-timeout 300` allows five minutes for diagnostics. Connection, subscription and dynamic-session timeouts are unchanged.
- `--queue-depth N`: Maximum queued events per fixed-pool session (default 100). A full queue blocks the replay reader while workers continue publishing. Must be positive.
- `--session-idle-ms`: Close idle dynamic publishing connections after this many milliseconds (default `60000`); the session is recreated on its next event. The reported session count is the number of currently open dynamic connections or configured fixed sessions.
- `--qos 0|1|2`: Force the publication QoS for every replayed event. When omitted, preserve recorded QoS, defaulting to `0` if absent. Preflight reports the effective publication QoS counts.
- `--retain original|false|true`: Preserve the recorded RETAIN flag (default; missing flags are false), force every publication to non-retained, or force every publication to retained, respectively. A retained zero-length payload clears retained state on the broker.
- `--observe URL`: Repeatable. With no occurrences, replay-only mode has no validation overhead.
- `--subscriber-sessions N`: Independent subscriber sessions per observation broker (default 1). Larger pools partition recorded topics by event counts; no shared subscriptions.
- `--observe-topic`: One MQTT topic filter used on every observation point, default `#`. Use a filter that covers **every** published topic to avoid false missing-message results.
- `--drain-ms`: Additional receive time after the last publication, default `5000` ms.
- `--report`: Optional path for a pretty-printed JSON validation report; reports also go to stdout.

Fixed-pool publication progress counts successful client publish calls, not queue admissions. All accepted events are drained before final validation. QoS 0 completion does not confirm broker ingestion. Fixed-pool publications use the configured completion deadline (30 seconds by default). Paho in-flight pressure is sampled during publishing, warning at 200 and pausing at 500 (or the lower negotiated limit); persistent pressure fails after the same configured timeout. Periodic diagnostics include the sampled high-water mark. Degradation warnings are observational: a session with outstanding demand and throughput below 25% of its active peer median for 10 seconds is reported with its queue, last successful publish and backpressure metrics. No sessions are restarted or topics redistributed.

Each observer connects and completes its subscription before the first replay event is published. Successful subscriptions are logged, and every 10,000 admitted replay events the progress line includes each observer's cumulative received and matched counts. These live counters do not perform final missing-message validation; that still occurs after the drain period. The replayed topic and payload are matched using SHA-256 and occurrence counts; no ordering assumptions are made across topics. Matching is exact at the reconstructed MQTT payload-byte level. Reports include the total published and, per observer: received, matched, missing, unexpected (all unmatched received events), and connection loss errors. Matched occurrences are discarded immediately, so only unmatched topic/payload-hash keys remain in memory. The legacy `excess` report field remains for compatibility but is always zero: identifying a surplus copy of a previously matched key separately from an entirely unknown key would require retaining historical keys. Mismatch examples show remaining unmatched counts, not historical totals. Reports include up to 100 mismatch examples per observer and the number of outstanding mismatch keys. Any validation failure exits non-zero.

**Limitations:** MQTT 3.1.1 subscriptions cannot suppress retained messages, so stale retained messages or unrelated traffic can produce unexpected results. No event correlation ID is injected. Identical payloads on the same topic cannot be individually distinguished; counts can hide one loss offset by one duplicate. Memory use grows with outstanding unmatched topic/payload keys, not all successfully matched keys. Large delivery backlogs or unrelated traffic may still require memory profiling. Snapshotting occurs after the drain period; late arrivals count as missing. The tool does not determine topology, individual message routes or MAVLink command equivalence.

The original logger JSON conversion limitation remains: arbitrary binary payloads, original JSON whitespace, MQTT v5 properties and upstream client IDs are not recoverable from the recorded JSON alone. Use an isolated broker/test mesh before replaying operational commands or retained state.

## Extract missing events for targeted replay

```bash
maps-mqtt-mesh-test --dir /data/repmus --extract-missing results.json --output-dir /data/repmus-failed
maps-mqtt-mesh-test --dir /data/repmus-failed --broker tcp://localhost:1883 --no-delay --qos 1 --observe tcp://localhost:1883
```

Extraction is offline; no broker is required or contacted. Supply a JSON validation report (including per-session samples when available) and a new output directory outside the source directory. The parallel input scan copies every original record whose exact topic and reconstructed SHA-256 payload hash match a missing sample. Repeated occurrences are retained, but duplicate report keys are not multiplied. Relative source paths, gzip/plain format, original timestamps, QoS and retain flags are preserved. Only matched files are created. The tool reports source occurrence counts and missing keys not located; capped report samples may omit other failures. If extraction fails, discard the partially populated output directory before retrying. This mode does not change normal replay or subscription QoS.

### Independent occurrence verification

Add `--verify-counts` to an observed replay to retain separate cumulative publication-completion and receive-callback counts for each observer and topic/payload hash. The final console output reports actual totals for mismatched keys and compares them with the existing signed-count validator. Entries are never removed in this optional mode; memory grows with all distinct observed keys, so prefer the extracted subset. Both checks use the same application callbacks and payload hash; they cannot distinguish identical individual occurrences or verify packets that never reach the callbacks. Late callbacks during final reporting can cause transient disagreement. Existing JSON report and exit behaviour are unchanged.
