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

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.mapsmessaging.app.top.network.ServerConnectionsRequest.Snapshot;
import io.mapsmessaging.dto.rest.endpoint.EndPointSummaryDTO;
import org.junit.jupiter.api.Test;

class ConnectionRatesTest {

  @Test
  void calculatesRatesAndHandlesResetAndRemoval() {
    ConnectionRates rates = new ConnectionRates();
    assertEquals(-1, rates.update(sample(1, 1000, 100, 200)).getFirst().receivedPerSecond());
    ConnectionRates.Row row = rates.update(sample(3, 3000, 500, 800)).getFirst();
    assertEquals(200, row.receivedPerSecond());
    assertEquals(300, row.sentPerSecond());
    assertEquals(-1, rates.update(sample(4, 100, 1, 1)).getFirst().receivedPerSecond());
    rates.update(new Snapshot(5_000_000_000L, new EndPointSummaryDTO[0]));
    assertEquals(-1, rates.update(sample(6, 2000, 100, 100)).getFirst().receivedPerSecond());
  }

  @Test
  void preservesRateAcrossCachedSnapshotsAndUsesServerSampleInterval() {
    ConnectionRates rates = new ConnectionRates();
    assertEquals(-1, rates.update(sample(1, 1000, 100, 200)).getFirst().receivedPerSecond());
    assertEquals(-1, rates.update(sample(7, 1000, 100, 200)).getFirst().receivedPerSecond());
    ConnectionRates.Row fresh = rates.update(sample(37, 31000, 3100, 6200)).getFirst();
    assertEquals(100, fresh.receivedPerSecond());
    assertEquals(200, fresh.sentPerSecond());
    ConnectionRates.Row cached = rates.update(sample(43, 31000, 3100, 6200)).getFirst();
    assertEquals(100, cached.receivedPerSecond());
    assertEquals(200, cached.sentPerSecond());
    ConnectionRates.Row idle = rates.update(sample(67, 61000, 3100, 6200)).getFirst();
    assertEquals(0, idle.receivedPerSecond());
    assertEquals(0, idle.sentPerSecond());
  }

  @Test
  void calculatesRateWhenCountersChangeWithoutAgeChange() {
    ConnectionRates rates = new ConnectionRates();
    rates.update(sample(1, 1000, 100, 200));
    ConnectionRates.Row row = rates.update(sample(3, 1000, 500, 800)).getFirst();
    assertEquals(200, row.receivedPerSecond());
    assertEquals(300, row.sentPerSecond());
  }

  @Test
  void resetsRateWhenCountersDecrease() {
    ConnectionRates rates = new ConnectionRates();
    rates.update(sample(1, 1000, 100, 200));
    rates.update(sample(3, 3000, 500, 800));
    ConnectionRates.Row row = rates.update(sample(5, 5000, 10, 20)).getFirst();
    assertEquals(-1, row.receivedPerSecond());
    assertEquals(-1, row.sentPerSecond());
    assertEquals(100, rates.update(sample(7, 7000, 210, 420)).getFirst().receivedPerSecond());
  }

  private Snapshot sample(long seconds, long age, long received, long sent) {
    EndPointSummaryDTO endpoint = new EndPointSummaryDTO();
    endpoint.setId(1);
    endpoint.setConnectedTimeMs(age);
    endpoint.setTotalBytesRead(received);
    endpoint.setTotalBytesWritten(sent);
    return new Snapshot(seconds * 1_000_000_000L, new EndPointSummaryDTO[]{endpoint});
  }
}
