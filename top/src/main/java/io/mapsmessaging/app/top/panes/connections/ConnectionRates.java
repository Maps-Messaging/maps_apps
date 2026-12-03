/*
 *
 *  Copyright [ 2020 - 2024 ] Matthew Buckton
 *  Copyright [ 2024 - 2026 ] MapsMessaging B.V.
 *
 *  Licensed under the Apache License, Version 2.0 with the Commons Clause
 *  (the "License"); you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at:
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *      https://commonsclause.com/
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */

package io.mapsmessaging.app.top.panes.connections;

import io.mapsmessaging.dto.rest.endpoint.EndPointSummaryDTO;
import io.mapsmessaging.app.top.network.ServerConnectionsRequest.Snapshot;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class ConnectionRates {

  record Row(EndPointSummaryDTO endpoint, long receivedPerSecond, long sentPerSecond) {
    long activity() {
      return Math.max(0, receivedPerSecond) + Math.max(0, sentPerSecond);
    }
  }

  private record Sample(long age, long received, long sent, long time, long receivedRate, long sentRate) {
  }

  private Map<Long, Sample> previous = new HashMap<>();

  List<Row> update(Snapshot snapshot) {
    Map<Long, Sample> current = new HashMap<>();
    List<Row> rows = new ArrayList<>();
    for (EndPointSummaryDTO endpoint : snapshot.connections()) {
      if (endpoint == null) {
        continue;
      }
      long age = endpoint.getConnectedTimeMs();
      long receivedBytes = endpoint.getTotalBytesRead();
      long sentBytes = endpoint.getTotalBytesWritten();
      Sample prior = previous.get(endpoint.getId());
      long received = -1;
      long sent = -1;
      if (prior != null && snapshot.sampleNanos() > prior.time() && age >= prior.age()
          && receivedBytes >= prior.received() && sentBytes >= prior.sent()) {
        if (age == prior.age() && receivedBytes == prior.received() && sentBytes == prior.sent()) {
          // An identical server snapshot is not a new measurement.
          current.put(endpoint.getId(), prior);
          rows.add(new Row(endpoint, prior.receivedRate(), prior.sentRate()));
          continue;
        }
        // Connection age is sampled on the server, so its delta excludes repeated cached responses.
        // Fall back to local elapsed time if a fresh counter arrives with an unchanged age.
        long elapsed = age > prior.age() ? (age - prior.age()) * 1_000_000L : snapshot.sampleNanos() - prior.time();
        received = rate(prior.received(), receivedBytes, elapsed);
        sent = rate(prior.sent(), sentBytes, elapsed);
      }
      current.put(endpoint.getId(), new Sample(age, receivedBytes, sentBytes, snapshot.sampleNanos(), received, sent));
      rows.add(new Row(endpoint, received, sent));
    }
    previous = current;
    rows.sort((left, right) -> Long.compare(right.activity(), left.activity()));
    return rows;
  }

  private long rate(long before, long after, long elapsed) {
    return after < before ? -1 : Math.round((after - before) * 1_000_000_000.0 / elapsed);
  }
}
