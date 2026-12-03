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

  private final TextGraphics text;

  public ServerStatusPane(TextGraphics labelText, TextGraphics valueText) {
    text = valueText;
  }

  @Override
  public void update(Object obj) {
    if (!(obj instanceof ServerStatisticsDTO stats)) {
      return;
    }
    boolean wide = text.getSize().getColumns() >= 110;
    DisplayColumns.line(text, 4, (wide ? "Totals: Published " : "Total: Pub ") + DisplayColumns.count(stats.getTotalPublishedMessages()) + (wide ? "  Delivered " : "  Del ") + DisplayColumns.count(stats.getTotalDeliveredMessages()) + (wide ? "  Subscribed " : "  Sub ") + DisplayColumns.count(stats.getTotalSubscribedMessages()) + "  No interest " + DisplayColumns.count(stats.getTotalNoInterestMessages()) + (wide ? "  Retrieved " : "  Ret ") + DisplayColumns.count(stats.getTotalRetrievedMessages()));
    DisplayColumns.line(text, 5, "Packets RX " + DisplayColumns.count(stats.getPacketsReceived()) + "  TX " + DisplayColumns.count(stats.getPacketsSent()) + "  Bytes RX " + ByteSizeFormatter.formatSize(stats.getTotalReadBytes()) + "  TX " + ByteSizeFormatter.formatSize(stats.getTotalWriteBytes()));
  }
}
