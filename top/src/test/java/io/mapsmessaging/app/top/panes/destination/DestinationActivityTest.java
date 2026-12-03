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

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.mapsmessaging.dto.rest.destination.DestinationDTO;
import java.util.List;
import org.junit.jupiter.api.Test;

class DestinationActivityTest {

  @Test
  void ranksRecentTrafficAboveLifetimeTotals() {
    DestinationActivity activity = new DestinationActivity();
    activity.update(List.of(destination("old", 100000), destination("new", 1)), 1_000_000_000L);
    List<DestinationDTO> ranked = activity.update(List.of(destination("old", 100000), destination("new", 101)), 7_000_000_000L);
    assertEquals("new", ranked.getFirst().getName());
    ranked = activity.update(List.of(destination("old", 100000), destination("new", 101)), 13_000_000_000L);
    assertEquals("new", ranked.getFirst().getName());
  }

  private DestinationDTO destination(String name, long published) {
    DestinationDTO dto = new DestinationDTO();
    dto.setName(name);
    dto.setPublishedMessages(published);
    return dto;
  }
}
