// SPDX-License-Identifier: Apache-2.0
package local.kiosktmux;

import java.util.List;

/** Parsed on the worker and published as a unit. Never mutate a published grid. */
final class Snapshot {
    static final Snapshot WAITING = new Snapshot("Kiosk Terminal", "Waiting for SSH");
    // Render caches retain this identity, not hidden terminal text or cells.
    final Object revision = new Object();
    final String header, text;
    final List<List<Ansi.Cell>> rows;
    final int columns;

    Snapshot(String header, String text) {
        this.header = header;
        this.text = text;
        rows = Ansi.parse(text);
        int max = 1;
        for (List<Ansi.Cell> row : rows) {
            int width = 0;
            for (Ansi.Cell cell : row) width += cell.width;
            max = Math.max(width, max);
        }
        columns = max;
    }
}
