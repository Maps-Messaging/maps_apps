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
import io.mapsmessaging.dto.rest.ServerStatisticsDTO;

public class ServerStatusPane extends PaneUpdate {

  private final TextGraphics labels;
  private final TextGraphics text;
  private ServerStatisticsDTO latest;
  private String destinations = "-";
  private String connections = "-";
  private int panelIndex;

  public ServerStatusPane(TextGraphics labelText, TextGraphics valueText) {
    labels = labelText;
    text = valueText;
  }

  @Override
  public void update(Object obj) {
    if (!(obj instanceof ServerStatisticsDTO stats)) {
      return;
    }
    latest = stats;
    render();
  }

  public void updateServerCounts(long destinationCount, long connectionCount) {
    destinations = DisplayColumns.count(destinationCount);
    connections = DisplayColumns.count(connectionCount);
    render();
  }

  public void selectPanel(int index) {
    panelIndex = index;
    render();
  }

  public void render() {
    int columns = text.getSize().getColumns();
    ServerStatisticsDTO stats = latest;
    switch (panelIndex) {
      case 0:
        DisplayColumns.line(labels, 5, DashboardLayout.columns(columns, "Destinations", "Published", "Delivered", "Subscribed", "Retrieved", "No interest"));
        DisplayColumns.line(text, 6, DashboardLayout.columns(columns, destinations, stats == null ? "-" : DisplayColumns.count(stats.getTotalPublishedMessages()), stats == null ? "-" : DisplayColumns.count(stats.getTotalDeliveredMessages()), stats == null ? "-" : DisplayColumns.count(stats.getTotalSubscribedMessages()), stats == null ? "-" : DisplayColumns.count(stats.getTotalRetrievedMessages()), stats == null ? "-" : DisplayColumns.count(stats.getTotalNoInterestMessages())));
        break;
      case 1:
        DisplayColumns.line(labels, 5, DashboardLayout.columns(columns, "Packets RX", "Packets TX", "Bytes RX", "Bytes TX"));
        DisplayColumns.line(text, 6, DashboardLayout.columns(columns, stats == null ? "-" : DisplayColumns.count(stats.getPacketsReceived()), stats == null ? "-" : DisplayColumns.count(stats.getPacketsSent()), stats == null ? "-" : ByteSizeFormatter.formatSize(stats.getTotalReadBytes()), stats == null ? "-" : ByteSizeFormatter.formatSize(stats.getTotalWriteBytes())));
        break;
      case 2:
        DisplayColumns.line(labels, 5, DashboardLayout.columns(columns, "Active connections", "Total connections", "Total disconnections"));
        DisplayColumns.line(text, 6, DashboardLayout.columns(columns, connections, stats == null ? "-" : DisplayColumns.count(stats.getTotalConnections()), stats == null ? "-" : DisplayColumns.count(stats.getTotalDisconnections())));
        break;
      default:
        return;
    }
    DisplayColumns.line(labels, 7, "─".repeat(columns));
  }
}
