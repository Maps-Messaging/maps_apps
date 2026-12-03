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

package io.mapsmessaging.app.top;

import com.googlecode.lanterna.TextColor;
import com.googlecode.lanterna.graphics.TextGraphics;
import com.googlecode.lanterna.input.KeyStroke;
import com.googlecode.lanterna.screen.Screen;
import com.googlecode.lanterna.screen.TerminalScreen;
import com.googlecode.lanterna.terminal.DefaultTerminalFactory;
import com.googlecode.lanterna.terminal.Terminal;
import io.mapsmessaging.app.top.network.RestRequestManager;
import io.mapsmessaging.app.top.panes.PaneUpdate;
import io.mapsmessaging.app.top.panes.connections.ConnectionsPane;
import io.mapsmessaging.app.top.panes.history.ThroughputPane;
import io.mapsmessaging.rest.responses.InterfaceStatusResponse;
import io.mapsmessaging.dto.rest.ServerInfoDTO;
import io.mapsmessaging.app.top.panes.ServerDetailsPane;
import io.mapsmessaging.app.top.panes.ServerStatusPane;
import io.mapsmessaging.app.top.panes.destination.DestinationPane;
import io.mapsmessaging.app.top.panes.interfaces.InterfacesPane;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;

public class TerminalTop {

  private static final int SUMMARY_START = 5;
  private static final int NAVIGATION_ROW = 8;
  private static final int PANEL_START = 9;
  private static final int HISTORY_NAVIGATION_ROW = 5;
  private static final int HISTORY_START = 6;

  private final RestRequestManager restConnection;

  private final ServerDetailsPane serverDetailsPane;
  private final ServerStatusPane serverStatusPane;
  private final DestinationPane destinationPane;
  private final InterfacesPane interfacesPane;
  private final ConnectionsPane connectionsPane;
  private final ThroughputPane throughputPane;
  private final TextGraphics navigationText;
  private final int rows;
  private final int columns;
  private Object lastInterfaces;
  private boolean automatic = true;

  private final Screen screen;
  private final AtomicBoolean runFlag;
  private final PaneUpdate[] panels;
  private boolean disconnected = false;
  private int idx = 0;
  private long switchDisplay = System.currentTimeMillis() + 3000;

  @SuppressWarnings(
      "java:S2095") // Yes we create a resource for the terminal, but will close on exit
  public TerminalTop(String url, String username, String password) throws IOException {
    runFlag = new AtomicBoolean(true);
    restConnection = RestRequestManager.getInstance();
    restConnection.initialize(url, username, password);

    // Setup terminal and screen layers
    Terminal terminal = new DefaultTerminalFactory().createTerminal();
    screen = new TerminalScreen(terminal);
    screen.startScreen();
    screen.clear();
    rows = terminal.getTerminalSize().getRows();
    columns = terminal.getTerminalSize().getColumns();
    TextGraphics normalText = screen.newTextGraphics();
    TextGraphics boldText = screen.newTextGraphics();
    TextGraphics headerText = screen.newTextGraphics();
    headerText.setBackgroundColor(TextColor.ANSI.WHITE);
    headerText.setForegroundColor(TextColor.ANSI.BLACK);
    normalText.setForegroundColor(TextColor.ANSI.WHITE);
    boldText.setForegroundColor(TextColor.ANSI.WHITE_BRIGHT);
    serverDetailsPane = new ServerDetailsPane(normalText, boldText, rows - 1);
    serverStatusPane = new ServerStatusPane(normalText, boldText);
    destinationPane = new DestinationPane(PANEL_START, rows - 1, normalText, boldText, headerText);
    interfacesPane = new InterfacesPane(PANEL_START, rows - 1, normalText, boldText, headerText);
    connectionsPane = new ConnectionsPane(PANEL_START, rows - 1, columns, normalText, headerText);
    throughputPane = new ThroughputPane(HISTORY_START, rows - 1, columns, normalText, headerText);
    navigationText = normalText;
    panels = new PaneUpdate[]{destinationPane, interfacesPane, connectionsPane, throughputPane};
    panels[0].enable();
    drawNavigation();
    runLoop();
  }

  public void stop() {
    runFlag.set(false);
  }

  private void runLoop() throws IOException {
    Object message;
    long nextUpdate = System.currentTimeMillis() + 60000;
    while (runFlag.get()) {
      nextUpdate = waitForSomething(nextUpdate);
      if (!runFlag.get()) {
        break;
      }
      message = restConnection.getUpdate();
      if (message != null) {
        if (disconnected) {
          disconnected = false;
          screen.clear();
          serverStatusPane.selectPanel(idx);
        }
        serverDetailsPane.update(message);
        serverStatusPane.update(message);
        if (message instanceof ServerInfoDTO && serverDetailsPane.hasSample()) {
          serverStatusPane.updateServerCounts(serverDetailsPane.getDestinations(), serverDetailsPane.getConnections());
        }
        if (message instanceof InterfaceStatusResponse) {
          lastInterfaces = message;
        }
        destinationPane.update(message);
        interfacesPane.update(message);
        connectionsPane.update(message);
        throughputPane.update(message);
        drawNavigation();
        screen.refresh();
        nextUpdate = System.currentTimeMillis() + 60000;
      }
    }
    try {
      screen.stopScreen(); // Properly stop the screen when done
      restConnection.close();
    } catch (IOException e) {
      // ignore since it is an expected exceptio that we handle
    }
  }

  private long waitForSomething(long nextUpdate) {
    while (restConnection.isQueueEmpty()) {
      if (!runFlag.get()) {
        return 0;
      }
      if (automatic && System.currentTimeMillis() > switchDisplay) {
        selectPanel((idx + 1) % panels.length);
      }
      if (!restConnection.isConnected() && System.currentTimeMillis() > nextUpdate) {
        disconnectDisplay();
        nextUpdate = System.currentTimeMillis() + 60000;
      }
      try {
        Thread.sleep(10);
        KeyStroke keyStroke = screen.pollInput();
        if (keyStroke != null) {
          Character character = keyStroke.getCharacter();
          if (character != null) {
            if (character == 'q') {
              runFlag.set(false);
              System.exit(0);
              return 0;
            }
            if (character >= '1' && character <= '4') {
              automatic = false;
              selectPanel(character - '1');
            } else if (character == ' ') {
              automatic = !automatic;
              switchDisplay = System.currentTimeMillis() + 10000;
              if (!disconnected) {
                drawNavigation();
                screen.refresh();
              }
            }
          }
        }
      } catch (IOException e) {
        // ignore
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        return nextUpdate;
      }
    }
    return nextUpdate;
  }

  private void selectPanel(int index) {
    panels[idx].disable();
    idx = index;
    switchDisplay = System.currentTimeMillis() + 10000;
    if (!disconnected) {
      for (int row = SUMMARY_START; row < rows - 1; row++) {
        navigationText.putString(0, row, " ".repeat(columns));
      }
    }
    panels[idx].enable();
    if (disconnected) {
      return;
    }
    serverStatusPane.selectPanel(idx);
    if (idx == 0) {
      destinationPane.render();
    } else if (idx == 1 && lastInterfaces != null) {
      interfacesPane.update(lastInterfaces);
    } else if (idx == 2) {
      connectionsPane.render();
    } else if (idx == 3) {
      throughputPane.render();
    }
    drawNavigation();
    try {
      screen.refresh();
    } catch (IOException e) {
      // Preserve the existing handling of terminal refresh failures.
    }
  }

  private void drawNavigation() {
    int navigationRow = idx == 3 ? HISTORY_NAVIGATION_ROW : NAVIGATION_ROW;
    if (rows <= navigationRow + 1) {
      return;
    }
    String[] names = {"1 Dest", "2 Interfaces", "3 Connections", "4 History"};
    for (int index = 0; index < names.length; index++) {
      names[index] = index == idx ? "[" + names[index] + "]" : " " + names[index] + " ";
    }
    String text = String.join(" ", names) + "  SPACE " + (automatic ? "Auto" : "Hold") + "  q Quit";
    navigationText.putString(0, navigationRow, text.substring(0, Math.min(columns, text.length())));
    int activeColumn = 0;
    for (int index = 0; index < idx; index++) {
      activeColumn += names[index].length() + 1;
    }
    if (activeColumn < columns) {
      navigationText.setForegroundColor(TextColor.ANSI.GREEN_BRIGHT);
      navigationText.putString(activeColumn, navigationRow, names[idx].substring(0, Math.min(names[idx].length(), columns - activeColumn)));
      navigationText.setForegroundColor(TextColor.ANSI.WHITE);
    }
    if (text.length() < columns) {
      navigationText.putString(text.length(), navigationRow, " ".repeat(columns - text.length()));
    }
  }

  public void disconnectDisplay() {
    try {
      screen.clear();
      TextGraphics invertTextGraphics = screen.newTextGraphics();
      invertTextGraphics.setForegroundColor(TextColor.ANSI.BLACK);
      invertTextGraphics.setBackgroundColor(TextColor.ANSI.WHITE);
      invertTextGraphics.putString(
          0, 0, "No Data received from server                                                  ");
      screen.refresh();
      disconnected = true;
    } catch (IOException e) {
      // Ignore
    }
  }
}
