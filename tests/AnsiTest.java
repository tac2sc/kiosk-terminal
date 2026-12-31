// Modified for v0.2.0: include controls, widths and bounded parsing.
package local.kiosktmux;

public class AnsiTest {
    public static void main(String[] args) {
        var row = Ansi.parse("\033[31mA\033[0mB").get(0);
        assert row.get(0).fg == Ansi.color(1) && row.get(1).fg == Ansi.FG;
        assert Ansi.parse("\033[38;2;1;2;3mX").get(0).get(0).fg == 0xff010203;
        assert Ansi.parse("\033[48;5;196mX").get(0).get(0).bg == 0xffff0000;
        assert Ansi.parse("a\nb\n").size() == 2;
        assert Ansi.parse("\033]0;title\007X").get(0).size() == 1;
        var cell = Ansi.parse("\033[1;4;7;92;104mX").get(0).get(0);
        assert cell.bold && cell.under && cell.fg == Ansi.color(12) && cell.bg == Ansi.color(10);
        assert Ansi.color(255) == 0xffeeeeee && Ansi.color(16) == Ansi.BG;
        assert Ansi.parse("\033[38;2;999;1;1mX").get(0).get(0).fg == Ansi.FG;
        assert Ansi.parse("\033[" + ";".repeat(100000) + "mX").get(0).size() == 1;
        assert Ansi.parse("\033Pdiscard\033\\\u009dmore\u009c\u202eX\033]unterminated").get(0).size() == 1;
        assert new Snapshot("", "A界e\u0301👩‍💻").columns == 6;
        assert new Snapshot("", "a\n\n").rows.size() == 2;
        assert Ansi.parse("x" + "\u0301".repeat(5000)).get(0).get(0).s.length() <= 16;
        for (String oversized : new String[]{"x".repeat(513), "\n".repeat(257), ("x".repeat(512) + "\n").repeat(65)}) {
            try {
                Ansi.parse(oversized);
                throw new AssertionError();
            } catch (Ansi.Limit expected) { }
        }
        String pane = ("\033[38;5;211m" + "w".repeat(169) + "\n").repeat(40);
        long start = System.nanoTime();
        for (int i = 0; i < 50; i++) assert new Snapshot("", pane).columns == 169;
        System.out.println("ANSI, widths, limits PASS; 50 x 169x40 JVM parses (ms): " + (System.nanoTime() - start) / 1_000_000);
    }
}
