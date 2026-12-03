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

final class ThroughputRates {

  record Sample(double published, double delivered, boolean reset) {
  }

  private boolean initialized;
  private long previousPublished;
  private long previousDelivered;
  private long previousTime;

  Sample update(long published, long delivered, long now) {
    boolean reset = initialized && (published < previousPublished || delivered < previousDelivered);
    long elapsed = now - previousTime;
    double publishedRate = Double.NaN;
    double deliveredRate = Double.NaN;
    if (initialized && !reset && elapsed > 0) {
      double seconds = elapsed / 1_000_000_000.0;
      publishedRate = (published - previousPublished) / seconds;
      deliveredRate = (delivered - previousDelivered) / seconds;
    }
    initialized = true;
    previousPublished = published;
    previousDelivered = delivered;
    previousTime = now;
    return new Sample(publishedRate, deliveredRate, reset);
  }

  void clear() {
    initialized = false;
  }
}
