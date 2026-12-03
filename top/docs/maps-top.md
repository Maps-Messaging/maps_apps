# MAPS Top

`maps-top` is a terminal-oriented live operational view of a MAPS Messaging server. It provides a compact view of server statistics for operators and developers without requiring a browser-based administration interface.

## Installation

Install the `maps-apps` Debian package. The package installs `maps-top` and its section 1 manual page.

```bash
man maps-top
```

## Use

Run `maps-top` with the connection and authentication options described by `maps-top --help` and the installed manual page. The display is intended for interactive terminal use and can be used during development, field testing and operational diagnosis.

## Panels and keyboard controls

The lower panel rotates automatically every ten seconds (after the initial three seconds). Press 1 for destinations, 2 for interfaces, 3 for connections, or 4 for throughput history. Selecting a panel holds it on screen. Space toggles automatic rotation; q quits.

The connections panel estimates RX/TX bytes per second from successive distinct server snapshots, using the change in server-reported connection age as the sample interval. Repeated cached snapshots retain the last measured rate; a dash indicates that a rate is not yet available. Rates describe the last measurement interval, not instantaneous traffic. Cumulative RX/TX bytes and connection age are displayed alongside the rates.

The history panel retains the latest 60 REST samples for published and delivered events/sec and CPU percentage, even when another panel is selected. Published and delivered rates are calculated from successive cumulative counters using elapsed sample time and share a scale; CPU uses its own scale. The current value and scale are displayed next to each graph. The active panel is marked with brackets. Sampling follows the existing polling cycle, not a fixed real-time axis. No server changes are required.

The header groups uptime, CPU, connections, heap, build, thread states and cumulative message/network counters. Interface and connection traffic columns show rates. Destination counters remain totals or current depths, but ordering uses observed recent publish/delivery activity (cached snapshots can delay changes). Compact headings are used at narrower terminal widths; the selected panel is marked in green and brackets.

The dashboard targets 80 columns by 25 rows, with resource values aligned below labels, a heap usage bar, separate messaging and network totals, and build information and cumulative CPU time in the footer. Larger terminals provide additional panel rows.

The clock shares the resource header. The destination, interface and connection summaries are shown only on their corresponding panels. History has no summary block; heap utilisation is displayed only in the permanent resource header.
