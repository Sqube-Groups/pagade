package app.pagade.offline;

import java.util.Arrays;

/** The board route and rule differences of each game. */
final class Rules {
    static final int MYSURU = 0, SAADA = 1, PACHISI = 2, CHOWKA = 3, COUNT = 4;
    static final int YARD = -1;
    /** Private squares of a colour are numbered from here upwards. */
    static final int PRIVATE = 100;

    final int id;
    /** Cross board with long arms, or the 5 by 5 square board. */
    final boolean cross;
    /** Two stick dice, otherwise cowrie shells. */
    final boolean sticks;
    /** Two pawns of one side on a square protect each other and can move together. */
    final boolean pairs;
    final boolean mustCut, doubleToStart, enterFirst, extraOnCut, extraOnSpecial, threeVoid;
    /** Last position before the way home, squares in one lap, and the position that means home. */
    final int lapEnd, lap, home;
    /** Where pawns begin, and where a cut pawn goes. */
    final int[] start;
    final int cutTo;

    private static final Rules[] ALL = {new Rules(0), new Rules(1), new Rules(2), new Rules(3)};

    static Rules of(int id) {
        return ALL[id];
    }

    private Rules(int id) {
        this.id = id;
        cross = id != CHOWKA;
        sticks = id == MYSURU || id == SAADA;
        pairs = sticks;
        mustCut = id != PACHISI;
        doubleToStart = id == SAADA;
        enterFirst = id == MYSURU;
        extraOnCut = id != MYSURU;
        extraOnSpecial = id != MYSURU;
        threeVoid = id == CHOWKA;
        lapEnd = cross ? 75 : 15;
        lap = cross ? 68 : 16;
        home = cross ? 83 : 24;
        // Mysuru: single pawns on squares 6 and 7 and a pair on square 12.
        start = id == MYSURU ? new int[] {5, 6, 11, 11} : id == CHOWKA ? new int[4] : new int[] {YARD, YARD, YARD, YARD};
        cutTo = id == CHOWKA ? 0 : YARD;
    }

    /**
     * The square under a position. Shared squares are 0..67 on the cross and 0..23 on the 5 by 5
     * board. The middle row of each arm belongs to one colour. Returns -1 when off the board.
     */
    int square(int color, int p) {
        if (p < 0 || p >= home) return -1;
        if (!cross) return p < 16 ? (p + color * 4) % 16 : 16 + (p - 16 + 8 - color * 2) % 8;
        if (p < 7) return PRIVATE + color * 7 + p;
        if (p <= lapEnd) return (p - 7 + color * 17) % 68;
        return PRIVATE + color * 7 + (home - 1 - p);
    }

    boolean isSafe(int square) {
        if (square >= PRIVATE) return true;
        if (id == MYSURU) return false;
        if (id == CHOWKA) return square < 16 && square % 4 == 0;
        // The tip of each arm, and the outer rows four squares in from the tip.
        int s = square % 17;
        return s == 0 || s == 5 || s == 12;
    }

    /** One short of home in Pachisi: no cowrie throw is worth 1, so a pawn could never leave. */
    boolean isDeadEnd(int p) {
        return id == PACHISI && p == home - 1;
    }

    /** Every throw as {first value, second value or 0}; all entries are equally likely. */
    int[][] throwsList() {
        if (sticks) {
            int[] f = {1, 3, 4, 6};
            int[][] all = new int[16][];
            for (int i = 0; i < 16; i++) all[i] = new int[] {f[i / 4], f[i % 4]};
            return all;
        }
        int shells = id == PACHISI ? 6 : 4;
        int[][] all = new int[1 << shells][];
        for (int i = 0; i < all.length; i++) all[i] = new int[] {cowries(Integer.bitCount(i)), 0};
        return all;
    }

    /** Value of a cowrie throw with this many mouths facing up. */
    int cowries(int up) {
        if (id == PACHISI) return up == 0 ? 25 : up == 1 ? 10 : up;
        return up == 0 ? 8 : up;
    }

    /** A throw that earns another one: doubles, or the named cowrie throws. */
    boolean special(int a, int b) {
        if (sticks) return a == b;
        return id == PACHISI ? a == 6 || a == 10 || a == 25 : a == 4 || a == 8;
    }

    int[] startCopy() {
        return Arrays.copyOf(start, 4);
    }
}
