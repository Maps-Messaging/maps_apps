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

import org.junit.jupiter.api.Test;

class SparklineTest {

  @Test
  void keepsLatestSamplesAndScalesThem() {
    Sparkline history = new Sparkline(3);
    history.add(0);
    history.add(10);
    history.add(20);
    history.add(30);
    assertEquals("▃▆█", history.render(30, 3));
    assertEquals("▆█", history.render(30, 2));
    assertEquals(30.0, history.maximum());
    assertEquals(30.0, history.latest());
  }

  @Test
  void handlesEmptyAndInvalidSamples() {
    Sparkline history = new Sparkline(3);
    assertEquals("   ", history.render(0, 3));
    history.add(0);
    history.add(Double.NaN);
    assertEquals(" ▁ ", history.render(0, 3));
    history.clear();
    assertEquals("   ", history.render(0, 3));
  }
}
