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

package io.mapsmessaging.app.top.panes.interfaces;

import com.googlecode.lanterna.graphics.TextGraphics;
import io.mapsmessaging.app.top.panes.PaneUpdate;
import io.mapsmessaging.app.top.formatters.DisplayColumns;
import io.mapsmessaging.app.top.formatters.ByteSizeFormatter;
import io.mapsmessaging.dto.rest.interfaces.InterfaceStatusDTO;
import io.mapsmessaging.rest.responses.InterfaceStatusResponse;
import java.util.List;

public class InterfacesPane extends PaneUpdate {

  private final int startRow;
  private final int maxRows;
  private final TextGraphics valueText;
  private final TextGraphics headerText;
  private final TextGraphics labelText;

  public InterfacesPane(
      int startRow,
      int maxRows,
      TextGraphics labelText,
      TextGraphics valueText,
      TextGraphics headerText) {
    this.startRow = startRow;
    this.maxRows = maxRows;
    this.headerText = headerText;
    this.labelText = labelText;
    this.valueText = valueText;
  }

  @Override
  public void update(Object obj) {
    if (!enabled) return;
    if (!(obj instanceof InterfaceStatusResponse statusMessage)) {
      return;
    }
    List<InterfaceStatusDTO> statusList = statusMessage.getData();
    sort(statusList);
    int columns = labelText.getSize().getColumns();
    int nameWidth = Math.max(8, columns - 54);
    for (int row = startRow; row < maxRows; row++) {
      DisplayColumns.line(labelText, row, "");
    }
    String format = "%-" + nameWidth + "s %5s %5s %9s %9s %10s %10s";
    DisplayColumns.line(headerText, startRow, String.format(format, "INTERFACE", "Conn", "Err", "RX pkt/s", "TX pkt/s", "RX B/s", "TX B/s"));
    int row = startRow + 1;
    for (InterfaceStatusDTO status : statusList) {
      if (row >= maxRows) {
        break;
      }
      DisplayColumns.line(valueText, row++, String.format(format, DisplayColumns.cell(status.getInterfaceName(), nameWidth, false), DisplayColumns.count(status.getConnections()), DisplayColumns.count(status.getErrors()), DisplayColumns.count((long) status.getMessagesReceived()), DisplayColumns.count((long) status.getMessagesSent()), ByteSizeFormatter.formatSize((long) status.getBytesReceived()), ByteSizeFormatter.formatSize((long) status.getBytesSent())));
    }
  }

  private void sort(List<InterfaceStatusDTO> list) {
    list.sort(
        (o1, o2) -> {
          float val1 =
              o1.getBytesReceived()
                  + o1.getBytesSent()
                  + o1.getMessagesSent()
                  + o1.getMessagesReceived()
                  + o1.getConnections();
          float val2 =
              o2.getBytesReceived()
                  + o2.getBytesSent()
                  + o2.getMessagesSent()
                  + o2.getMessagesReceived()
                  + o2.getConnections();
          return Float.compare(val2, val1);
        });
  }
}
