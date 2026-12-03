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

package io.mapsmessaging.app.top.panes.history;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ThroughputRatesTest {

  @Test
  void calculatesRatesUsingActualElapsedTime() {
    ThroughputRates rates = new ThroughputRates();
    ThroughputRates.Sample first = rates.update(100, 200, 1_000_000_000L);
    assertTrue(Double.isNaN(first.published()));
    assertTrue(Double.isNaN(first.delivered()));
    ThroughputRates.Sample next = rates.update(125, 250, 3_500_000_000L);
    assertEquals(10.0, next.published());
    assertEquals(20.0, next.delivered());
    assertFalse(next.reset());
    ThroughputRates.Sample idle = rates.update(125, 250, 4_500_000_000L);
    assertEquals(0.0, idle.published());
    assertEquals(0.0, idle.delivered());
  }

  @Test
  void resetsBaselineAfterCounterResetOrRestart() {
    ThroughputRates rates = new ThroughputRates();
    rates.update(100, 200, 1_000_000_000L);
    ThroughputRates.Sample reset = rates.update(10, 20, 2_000_000_000L);
    assertTrue(reset.reset());
    assertTrue(Double.isNaN(reset.published()));
    assertEquals(5.0, rates.update(15, 30, 3_000_000_000L).published());
    rates.clear();
    assertTrue(Double.isNaN(rates.update(20, 40, 4_000_000_000L).published()));
  }

  @Test
  void rejectsZeroElapsedInterval() {
    ThroughputRates rates = new ThroughputRates();
    rates.update(100, 200, 1_000_000_000L);
    assertTrue(Double.isNaN(rates.update(110, 220, 1_000_000_000L).published()));
  }
}
