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

import com.googlecode.lanterna.graphics.TextGraphics;
import io.mapsmessaging.app.top.formatters.ByteSizeFormatter;
import io.mapsmessaging.app.top.panes.PaneUpdate;
import io.mapsmessaging.dto.rest.ServerInfoDTO;
import io.mapsmessaging.dto.rest.ServerStatisticsDTO;
import java.util.Locale;

public class ThroughputPane extends PaneUpdate {

  private static final int HISTORY_SIZE = 60;
  private final Sparkline published = new Sparkline(HISTORY_SIZE);
  private final Sparkline delivered = new Sparkline(HISTORY_SIZE);
  private final Sparkline cpu = new Sparkline(HISTORY_SIZE);
  private final Sparkline heap = new Sparkline(HISTORY_SIZE);
  private final int startRow;
  private final int rows;
  private final int columns;
  private final TextGraphics text;
  private final TextGraphics header;
  private long lastUptime = -1;
  private long maxHeap;
  private final ThroughputRates rates = new ThroughputRates();

  public ThroughputPane(int startRow, int rows, int columns, TextGraphics text, TextGraphics header) {
    this.startRow = startRow;
    this.rows = rows;
    this.columns = columns;
    this.text = text;
    this.header = header;
  }

  @Override
  public void update(Object message) {
    if (message instanceof ServerStatisticsDTO stats) {
      ThroughputRates.Sample sample = rates.update(stats.getTotalPublishedMessages(), stats.getTotalDeliveredMessages(), System.nanoTime());
      if (sample.reset()) {
        published.clear();
        delivered.clear();
      }
      published.add(sample.published());
      delivered.add(sample.delivered());
    } else if (message instanceof ServerInfoDTO info) {
      if (lastUptime >= 0 && info.getUptime() < lastUptime) {
        published.clear();
        delivered.clear();
        cpu.clear();
        heap.clear();
        rates.clear();
      }
      lastUptime = info.getUptime();
      maxHeap = info.getMaxMemory();
      cpu.add(info.getCpuPercent());
      heap.add(info.getTotalMemory() - info.getFreeMemory());
    } else {
      return;
    }
    render();
  }

  public void render() {
    if (!enabled || startRow >= rows) {
      return;
    }
    for (int row = startRow; row < rows; row++) {
      text.putString(0, row, " ".repeat(columns));
    }
    int width = Math.max(0, Math.min(HISTORY_SIZE, columns - 46));
    write(header, startRow, String.format("%-12s %19s ", "METRIC", "Current") + io.mapsmessaging.app.top.formatters.DisplayColumns.cell("History", width, false) + String.format(" %12s", "Scale"));
    double trafficMaximum = Math.max(published.maximum(), delivered.maximum());
    draw(startRow + 1, "Published/s", published, trafficMaximum, false, false);
    draw(startRow + 2, "Delivered/s", delivered, trafficMaximum, false, false);
    draw(startRow + 3, "CPU %", cpu, Math.max(100, cpu.maximum()), false, true);
    draw(startRow + 4, "Heap used", heap, Math.max(maxHeap, heap.maximum()), true, false);
  }

  private void draw(int row, String label, Sparkline history, double maximum, boolean bytes, boolean percent) {
    if (row >= rows) {
      return;
    }
    String current = formatValue(history.latest(), bytes, percent);
    if (bytes && maxHeap > 0 && Double.isFinite(history.latest())) {
      current += String.format(Locale.ROOT, " (%.0f%%)", 100 * history.latest() / maxHeap);
    }
    String prefix = String.format("%-12s %19s ", label, current);
    String scale = String.format(" %12s", formatValue(maximum, bytes, percent));
    int width = Math.max(0, Math.min(HISTORY_SIZE, columns - prefix.length() - scale.length()));
    write(text, row, prefix + history.render(maximum, width) + scale);
  }

  private String formatValue(double value, boolean bytes, boolean percent) {
    if (!Double.isFinite(value)) {
      return "-";
    }
    if (bytes) {
      return ByteSizeFormatter.formatSize((long) value);
    }
    return String.format(Locale.ROOT, percent ? "%.1f%%" : "%,.0f", value);
  }

  private void write(TextGraphics graphics, int row, String value) {
    graphics.putString(0, row, value.substring(0, Math.min(value.length(), columns)));
  }
}
