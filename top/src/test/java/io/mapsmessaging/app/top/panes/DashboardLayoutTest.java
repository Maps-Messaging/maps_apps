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

package io.mapsmessaging.app.top.panes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DashboardLayoutTest {

  @Test
  void alignsSixColumnsWithinEightyCharacters() {
    String labels = DashboardLayout.columns(80, "Destinations", "Published", "Delivered", "Subscribed", "Retrieved", "No interest");
    String values = DashboardLayout.columns(80, "4.3K", "71M", "71M", "71M", "71M", "0");
    assertEquals(80, labels.length());
    assertEquals(80, values.length());
    assertEquals(labels.indexOf("Published"), values.indexOf("71M"));
    assertEquals(labels.indexOf("No interest"), values.lastIndexOf("0"));
  }

  @Test
  void alignsClockWithResourceValues() {
    String labels = DashboardLayout.columns(80, "Time", "Uptime", "CPU usage", "Connections", "Storage");
    String values = DashboardLayout.columns(80, "13:58:56", "02:24:44", "24.3%", "60", "831");
    assertEquals(80, labels.length());
    assertEquals(80, values.length());
    assertEquals(labels.indexOf("Time"), values.indexOf("13:58:56"));
    assertEquals(labels.indexOf("Uptime"), values.indexOf("02:24:44"));
    assertEquals(labels.indexOf("Storage"), values.indexOf("831"));
  }

  @Test
  void fitsHeapWithinEightyCharacters() {
    long gb = 1024L * 1024 * 1024;
    String heap = DashboardLayout.heap(80, 10 * gb, 16 * gb, 5 * gb);
    assertTrue(heap.length() <= 80);
    assertTrue(heap.contains("63%"));
    assertTrue(heap.contains("Free 5.0 GB"));
  }
}
