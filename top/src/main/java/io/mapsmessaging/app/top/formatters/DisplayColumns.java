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

package io.mapsmessaging.app.top.formatters;

import com.googlecode.lanterna.graphics.TextGraphics;
import java.util.Locale;

public final class DisplayColumns {

  private DisplayColumns() {
  }

  public static String cell(String value, int width, boolean right) {
    if (width <= 0) {
      return "";
    }
    String text = value == null ? "-" : value;
    if (text.length() > width) {
      text = right ? text.substring(0, width) : width == 1 ? "~" : "~" + text.substring(text.length() - width + 1);
    }
    String padding = " ".repeat(width - text.length());
    return right ? padding + text : text + padding;
  }

  public static String count(long value) {
    if (value < 1000) {
      return Long.toString(value);
    }
    String[] units = {"K", "M", "G", "T", "P", "E"};
    double scaled = value;
    int unit = -1;
    while (scaled >= 1000 && unit < units.length - 1) {
      scaled /= 1000;
      unit++;
    }
    return String.format(Locale.ROOT, scaled < 10 ? "%.1f%s" : "%.0f%s", scaled, units[unit]);
  }

  public static void line(TextGraphics graphics, int row, String value) {
    int columns = graphics.getSize().getColumns();
    if (row >= 0 && row < graphics.getSize().getRows()) {
      graphics.putString(0, row, value.length() > columns ? value.substring(0, columns) : value + " ".repeat(columns - value.length()));
    }
  }

}
