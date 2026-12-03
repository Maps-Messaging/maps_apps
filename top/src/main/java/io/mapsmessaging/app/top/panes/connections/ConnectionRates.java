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

  private record Sample(long age, long received, long sent, long time) {
  }

  private Map<Long, Sample> previous = new HashMap<>();

  List<Row> update(Snapshot snapshot) {
    Map<Long, Sample> current = new HashMap<>();
    List<Row> rows = new ArrayList<>();
    for (EndPointSummaryDTO endpoint : snapshot.connections()) {
      if (endpoint == null) {
        continue;
      }
      Sample sample = new Sample(endpoint.getConnectedTimeMs(), endpoint.getTotalBytesRead(), endpoint.getTotalBytesWritten(), snapshot.sampleNanos());
      Sample prior = previous.get(endpoint.getId());
      long received = -1;
      long sent = -1;
      if (prior != null && sample.age() > prior.age() && sample.time() > prior.time()) {
        long elapsed = sample.time() - prior.time();
        received = rate(prior.received(), sample.received(), elapsed);
        sent = rate(prior.sent(), sample.sent(), elapsed);
      }
      current.put(endpoint.getId(), sample);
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
