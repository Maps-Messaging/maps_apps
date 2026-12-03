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

package io.mapsmessaging.app.top.panes.destination;

import com.googlecode.lanterna.graphics.TextGraphics;
import io.mapsmessaging.app.top.formatters.DisplayColumns;
import io.mapsmessaging.app.top.panes.PaneUpdate;
import io.mapsmessaging.dto.rest.destination.DestinationDTO;
import io.mapsmessaging.rest.responses.DestinationResponse;
import java.util.List;

public class DestinationPane extends PaneUpdate {

  private final int startRow;
  private final int maxRows;
  private final TextGraphics headerText;
  private final TextGraphics labelText;
  private final TextGraphics valueText;
  private final DestinationActivity activity = new DestinationActivity();
  private List<DestinationDTO> ordered = List.of();

  public DestinationPane(int startRow, int maxRows, TextGraphics labelText, TextGraphics valueText, TextGraphics headerText) {
    this.startRow = startRow;
    this.maxRows = maxRows;
    this.headerText = headerText;
    this.labelText = labelText;
    this.valueText = valueText;
  }

  @Override
  public void update(Object obj) {
    if (obj instanceof DestinationResponse response && response.getData() != null) {
      ordered = activity.update(response.getData(), System.nanoTime());
      render();
    }
  }

  public void render() {
    if (!enabled || startRow >= maxRows) {
      return;
    }
    int columns = labelText.getSize().getColumns();
    boolean wide = columns >= 150;
    int metricWidth = wide ? 11 : 4;
    int latencyWidth = wide ? 10 : 7;
    int nameWidth = Math.max(8, columns - 8 * (metricWidth + 1) - 3 * (latencyWidth + 1));
    for (int row = startRow; row < maxRows; row++) {
      DisplayColumns.line(labelText, row, "");
    }
    String[] labels = wide ? new String[]{"Published", "Delivered", "Stored", "No interest", "Pending", "Retrieved", "Expired", "Delayed"} : new String[]{"Pub", "Del", "Stor", "NoIn", "Pend", "Ret", "Exp", "Dly"};
    StringBuilder heading = new StringBuilder(DisplayColumns.cell(wide ? "DESTINATION" : "NAME", nameWidth, false));
    for (String label : labels) {
      heading.append(' ').append(DisplayColumns.cell(label, metricWidth, true));
    }
    for (String label : wide ? new String[]{"Read avg", "Write avg", "Delete avg"} : new String[]{"Read", "Write", "Delete"}) {
      heading.append(' ').append(DisplayColumns.cell(label, latencyWidth, true));
    }
    DisplayColumns.line(headerText, startRow, heading.toString());
    int row = startRow + 1;
    for (DestinationDTO destination : ordered) {
      if (row >= maxRows) {
        break;
      }
      StringBuilder line = new StringBuilder(DisplayColumns.cell(destination.getName(), nameWidth, false));
      long[] values = {destination.getPublishedMessages(), destination.getDeliveredMessages(), destination.getStoredMessages(), destination.getNoInterestMessages(), destination.getPendingMessages(), destination.getRetrievedMessages(), destination.getExpiredMessages(), destination.getDelayedMessages()};
      for (long value : values) {
        line.append(' ').append(DisplayColumns.cell(DisplayColumns.count(value), metricWidth, true));
      }
      for (long latency : new long[]{destination.getReadTimeAveNs(), destination.getWriteTimeAveNs(), destination.getDeleteTimeAveNs()}) {
        line.append(' ').append(DisplayColumns.cell(formatLatency(latency), latencyWidth, true));
      }
      DisplayColumns.line(valueText, row++, line.toString());
    }
  }

  private String formatLatency(long nanos) {
    if (nanos < 1000) {
      return nanos + " ns";
    }
    if (nanos < 1_000_000) {
      return nanos / 1000 + " µs";
    }
    if (nanos < 1_000_000_000) {
      return nanos / 1_000_000 + " ms";
    }
    return nanos / 1_000_000_000 + " s";
  }
}
