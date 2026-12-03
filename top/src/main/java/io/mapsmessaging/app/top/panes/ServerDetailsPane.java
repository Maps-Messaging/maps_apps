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

import com.googlecode.lanterna.graphics.TextGraphics;
import io.mapsmessaging.app.top.formatters.ByteSizeFormatter;
import io.mapsmessaging.app.top.formatters.DisplayColumns;
import io.mapsmessaging.app.top.formatters.UptimeFormatter;
import io.mapsmessaging.dto.rest.ServerInfoDTO;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

public class ServerDetailsPane extends PaneUpdate {

  private final TextGraphics labels;
  private final TextGraphics text;
  private final int footerRow;
  private ServerInfoDTO latest;
  private final UptimeFormatter uptime = new UptimeFormatter(24, false);

  public ServerDetailsPane(TextGraphics labelText, TextGraphics valueText, int footerRow) {
    labels = labelText;
    text = valueText;
    this.footerRow = footerRow;
  }

  public long getDestinations() {
    return latest == null ? 0 : latest.getDestinations();
  }

  public boolean hasSample() {
    return latest != null;
  }

  @Override
  public void update(Object obj) {
    if (!(obj instanceof ServerInfoDTO info)) {
      return;
    }
    latest = info;
    render();
  }

  public void render() {
    if (latest == null) {
      return;
    }
    ServerInfoDTO info = latest;
    int columns = text.getSize().getColumns();
    String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
    DisplayColumns.line(text, 0, DashboardLayout.title(columns, time));
    DisplayColumns.line(labels, 1, "─".repeat(columns));
    DisplayColumns.line(labels, 2, DashboardLayout.columns(columns, "Uptime", "CPU usage", "Connections", "Storage"));
    DisplayColumns.line(text, 3, DashboardLayout.columns(columns, uptime.format(info.getUptime()).trim(), String.format(Locale.ROOT, "%.1f%%", info.getCpuPercent()), DisplayColumns.count(info.getConnections()), ByteSizeFormatter.formatSize(info.getStorageSize())));
    DisplayColumns.line(text, 4, DashboardLayout.heap(columns, info.getTotalMemory() - info.getFreeMemory(), info.getMaxMemory(), info.getFreeMemory()));
    Map<String, Integer> states = info.getThreadState();
    DisplayColumns.line(labels, 5, " Threads: Run " + states.getOrDefault("RUNNABLE", 0) + "  Wait " + states.getOrDefault("WAITING", 0) + "  Timed " + states.getOrDefault("TIMED_WAITING", 0) + "  Blocked " + states.getOrDefault("BLOCKED", 0) + "  New " + states.getOrDefault("NEW", 0) + "  End " + states.getOrDefault("TERMINATED", 0));
    DisplayColumns.line(labels, 6, "─".repeat(columns));
    DisplayColumns.line(labels, footerRow, " " + info.getVersion() + "  " + info.getBuildDate() + "  CPU time " + uptime.format(info.getCpuTime()).trim());
  }
}
