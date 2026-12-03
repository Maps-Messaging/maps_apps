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

package io.mapsmessaging.app.top.panes.connections;

import com.googlecode.lanterna.graphics.TextGraphics;
import io.mapsmessaging.app.top.formatters.ByteSizeFormatter;
import io.mapsmessaging.app.top.network.ServerConnectionsRequest.Snapshot;
import io.mapsmessaging.app.top.panes.PaneUpdate;
import io.mapsmessaging.dto.rest.endpoint.EndPointSummaryDTO;
import java.util.List;

public class ConnectionsPane extends PaneUpdate {

  private final int startRow;
  private final int rows;
  private final int columns;
  private final TextGraphics text;
  private final TextGraphics header;
  private final ConnectionRates rates = new ConnectionRates();
  private List<ConnectionRates.Row> connections = List.of();

  public ConnectionsPane(int startRow, int rows, int columns, TextGraphics text, TextGraphics header) {
    this.startRow = startRow;
    this.rows = rows;
    this.columns = columns;
    this.text = text;
    this.header = header;
  }

  @Override
  public void update(Object message) {
    if (message instanceof Snapshot snapshot) {
      connections = rates.update(snapshot);
      render();
    }
  }

  public void render() {
    if (!enabled || startRow >= rows) {
      return;
    }
    for (int row = startRow; row < rows; row++) {
      text.putString(0, row, " ".repeat(columns));
    }
    int nameWidth = Math.max(8, columns - 58);
    String format = "%-" + nameWidth + "." + nameWidth + "s %-12.12s %10s %10s %6s %7s %7s";
    write(header, startRow, String.format(format, "CONNECTION", "PROTOCOL", "RX B/s", "TX B/s", "Age", "RX idle", "TX idle"));
    int row = startRow + 1;
    long now = System.currentTimeMillis();
    for (ConnectionRates.Row connection : connections) {
      if (row >= rows) {
        break;
      }
      EndPointSummaryDTO endpoint = connection.endpoint();
      String protocol = endpoint.getProtocolName() + " " + endpoint.getProtocolVersion();
      write(text, row++, String.format(format, endpoint.getName(), protocol, formatRate(connection.receivedPerSecond()), formatRate(connection.sentPerSecond()), duration(endpoint.getConnectedTimeMs()), idle(now, endpoint.getLastRead()), idle(now, endpoint.getLastWrite())));
    }
  }

  private String formatRate(long rate) {
    return rate < 0 ? "-" : ByteSizeFormatter.formatSize(rate);
  }

  private String idle(long now, long timestamp) {
    return timestamp <= 0 || timestamp > now ? "-" : duration(now - timestamp);
  }

  private String duration(long millis) {
    long seconds = Math.max(0, millis / 1000);
    if (seconds >= 3600) {
      return seconds / 3600 + "h";
    }
    if (seconds >= 60) {
      return seconds / 60 + "m";
    }
    return seconds + "s";
  }

  private void write(TextGraphics graphics, int row, String value) {
    graphics.putString(0, row, value.substring(0, Math.min(value.length(), columns)));
  }
}
