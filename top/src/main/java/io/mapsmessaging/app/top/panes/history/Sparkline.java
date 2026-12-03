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

import java.util.ArrayDeque;
import java.util.Deque;

final class Sparkline {

  private static final String LEVELS = "▁▂▃▄▅▆▇█";
  private final int capacity;
  private final Deque<Double> values = new ArrayDeque<>();

  Sparkline(int capacity) {
    this.capacity = capacity;
  }

  void add(double value) {
    if (values.size() == capacity) {
      values.removeFirst();
    }
    values.addLast(Double.isFinite(value) && value >= 0 ? value : Double.NaN);
  }

  double latest() {
    return values.isEmpty() ? Double.NaN : values.getLast();
  }

  double maximum() {
    double maximum = 0;
    for (double value : values) {
      if (Double.isFinite(value)) {
        maximum = Math.max(maximum, value);
      }
    }
    return maximum;
  }

  void clear() {
    values.clear();
  }

  String render(double maximum, int width) {
    StringBuilder result = new StringBuilder();
    int skip = Math.max(0, values.size() - width);
    for (double value : values) {
      if (skip > 0) {
        skip--;
      } else if (!Double.isFinite(value)) {
        result.append(' ');
      } else {
        int index = maximum > 0 ? (int) Math.round(Math.min(1, value / maximum) * (LEVELS.length() - 1)) : 0;
        result.append(LEVELS.charAt(Math.max(0, index)));
      }
    }
    return result + " ".repeat(Math.max(0, width - result.length()));
  }
}
