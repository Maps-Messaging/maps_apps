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

  private final TextGraphics text;
  private final UptimeFormatter uptime = new UptimeFormatter(24, false);

  public ServerDetailsPane(TextGraphics labelText, TextGraphics valueText) {
    text = valueText;
  }

  @Override
  public void update(Object obj) {
    if (!(obj instanceof ServerInfoDTO info)) {
      return;
    }
    int columns = text.getSize().getColumns();
    boolean wide = columns >= 110;
    String used = ByteSizeFormatter.formatSize(info.getTotalMemory() - info.getFreeMemory());
    String free = ByteSizeFormatter.formatSize(info.getFreeMemory());
    String max = ByteSizeFormatter.formatSize(info.getMaxMemory());
    String percent = info.getMaxMemory() > 0 ? String.format(Locale.ROOT, " (%.0f%%)", 100.0 * (info.getTotalMemory() - info.getFreeMemory()) / info.getMaxMemory()) : "";
    String cpu = String.format(Locale.ROOT, "%.1f%%", info.getCpuPercent());
    DisplayColumns.line(text, 0, LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")) + "  Uptime " + uptime.format(info.getUptime()).trim() + "  CPU " + cpu + (wide ? "  Connections " : "  Conn ") + DisplayColumns.count(info.getConnections()) + "  Storage " + ByteSizeFormatter.formatSize(info.getStorageSize()));
    DisplayColumns.line(text, 1, "Heap " + used + "/" + max + percent + "  Free " + free + "  CPU time " + uptime.format(info.getCpuTime() / 1_000_000L).trim());
    DisplayColumns.line(text, 2, "Build " + info.getVersion() + "  " + info.getBuildDate() + "  Destinations " + DisplayColumns.count(info.getDestinations()));
    Map<String, Integer> states = info.getThreadState();
    DisplayColumns.line(text, 3, "Threads: " + (wide ? "Runnable " : "Run ") + states.getOrDefault("RUNNABLE", 0) + "  Wait " + states.getOrDefault("WAITING", 0) + "  Timed " + states.getOrDefault("TIMED_WAITING", 0) + "  Blocked " + states.getOrDefault("BLOCKED", 0) + "  New " + states.getOrDefault("NEW", 0) + "  End " + states.getOrDefault("TERMINATED", 0));
  }
}
