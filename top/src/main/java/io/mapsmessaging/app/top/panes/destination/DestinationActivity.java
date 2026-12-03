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

import io.mapsmessaging.dto.rest.destination.DestinationDTO;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class DestinationActivity {

  private record Counters(long published, long delivered, double rate, long time) {
  }

  private Map<String, Counters> previous = new HashMap<>();

  List<DestinationDTO> update(List<DestinationDTO> destinations, long now) {
    Map<String, Counters> current = new HashMap<>();
    List<DestinationDTO> ordered = new ArrayList<>(destinations);
    for (DestinationDTO destination : destinations) {
      String name = destination.getName();
      long published = destination.getPublishedMessages();
      long delivered = destination.getDeliveredMessages();
      Counters prior = previous.get(name);
      double rate = 0;
      long time = now;
      if (prior != null && published >= prior.published() && delivered >= prior.delivered()) {
        if (published == prior.published() && delivered == prior.delivered()) {
          rate = now - prior.time() <= 30_000_000_000L ? prior.rate() : 0;
          time = prior.time();
        } else if (now > prior.time()) {
          rate = ((double) (published - prior.published()) + (delivered - prior.delivered())) * 1_000_000_000.0 / (now - prior.time());
        }
      }
      current.put(name, new Counters(published, delivered, rate, time));
    }
    previous = current;
    ordered.sort((left, right) -> {
      int result = Double.compare(current.get(right.getName()).rate(), current.get(left.getName()).rate());
      return result != 0 ? result : Long.compare(right.getPendingMessages(), left.getPendingMessages());
    });
    return ordered;
  }
}
