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

package io.mapsmessaging.app.top.network;

import com.google.gson.JsonElement;
import io.mapsmessaging.dto.rest.endpoint.EndPointSummaryDTO;

public class ServerConnectionsRequest extends RestApiConnection {

  public record Snapshot(long sampleNanos, EndPointSummaryDTO[] connections) {
  }

  public ServerConnectionsRequest(String url) {
    super(url, "/api/v1/server/connections");
  }

  @Override
  public Object parse(JsonElement jsonElement) {
    JsonElement data = jsonElement.getAsJsonObject().get("data");
    if (data == null || !data.isJsonArray()) {
      throw new com.google.gson.JsonParseException("Expected connection array");
    }
    return new Snapshot(System.nanoTime(), gson.fromJson(data, EndPointSummaryDTO[].class));
  }
}
