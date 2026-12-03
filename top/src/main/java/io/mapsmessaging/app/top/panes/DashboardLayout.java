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

import io.mapsmessaging.app.top.formatters.ByteSizeFormatter;
import io.mapsmessaging.app.top.formatters.DisplayColumns;
import java.util.Locale;

final class DashboardLayout {

  private DashboardLayout() {
  }

  static String columns(int width, String... values) {
    StringBuilder result = new StringBuilder();
    for (int i = 0; i < values.length; i++) {
      int start = i * width / values.length;
      int end = (i + 1) * width / values.length;
      int available = end - start;
      if (available == 0) {
        continue;
      }
      String value = values[i] == null ? "-" : values[i];
      int contentWidth = available - 1;
      result.append(' ').append(value, 0, Math.min(contentWidth, value.length()));
      result.append(" ".repeat(Math.max(0, contentWidth - value.length())));
    }
    return result.toString();
  }

  static String heap(int width, long used, long maximum, long free) {
    String usage = ByteSizeFormatter.formatSize(used) + "/" + ByteSizeFormatter.formatSize(maximum);
    String details = "  " + (maximum > 0 ? String.format(Locale.ROOT, "%.0f%%", 100.0 * used / maximum) : "-") + "  " + usage + "  Free " + ByteSizeFormatter.formatSize(free);
    int barWidth = Math.min(30, Math.max(0, width - details.length() - 8));
    int filled = maximum > 0 ? (int) Math.round(barWidth * Math.max(0, Math.min(1.0, (double) used / maximum))) : 0;
    return " Heap [" + "█".repeat(filled) + "░".repeat(barWidth - filled) + "]" + details;
  }

  static String title(int width, String time) {
    return " MAPS TOP" + " ".repeat(Math.max(1, width - 10 - time.length())) + time + " ";
  }
}
