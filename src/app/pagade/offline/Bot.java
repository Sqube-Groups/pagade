package app.pagade.offline;

import java.util.List;
import java.util.Random;

/** Computer player. It sees only the board and the current throw, never future throws. */
final class Bot {
    static final int EASY = 0, NORMAL = 1, HARD = 2;

    private Bot() {}

    static Engine.Move choose(Engine e, Random random) {
        List<Engine.Move> moves = e.moves();
        if (e.level == EASY && random.nextInt(3) > 0) return moves.get(random.nextInt(moves.size()));
        Engine.Move best = null;
        double top = 0;
        for (Engine.Move m : moves) {
            Engine after = new Engine(e);
            Engine.Move copy = null;
            for (Engine.Move o : after.moves()) {
                if (o.token == m.token && o.partner == m.partner && o.dice == m.dice) copy = o;
            }
            after.play(copy);
            double score = e.level == HARD ? value(after, e.turn) : simple(e, copy);
            if (best == null || score > top) {
                best = m;
                top = score;
            }
        }
        return best;
    }

    private static double simple(Engine e, Engine.Move m) {
        double s = m.to * .1 + m.cut.size() * 50 + (m.partner >= 0 ? 3 : 0);
        if (m.to == e.rules.home) s += 35;
        if (m.from == Engine.YARD) s += 20;
        if (m.to < m.from) s -= 25;
        int square = e.rules.square(m.color, m.to);
        if (square < 0 || e.rules.isSafe(square)) s += 10;
        return s;
    }

    private static double value(Engine e, int me) {
        double mine = 0, theirs = 0;
        int foes = 0;
        for (int c = 0; c < 4; c++) {
            if (e.kind[c] == Engine.OFF) continue;
            if (e.friends(c, me)) {
                mine += side(e, c) * (c == me ? 1 : .8);
            } else {
                theirs += e.progress(c);
                foes++;
            }
        }
        return mine - theirs / Math.max(1, foes);
    }

    private static double side(Engine e, int c) {
        Rules r = e.rules;
        double scale = r.home / 56.0, s = r.mustCut && e.hasCut[c] ? 30 * scale : 0;
        for (int t = 0; t < 4; t++) {
            int p = e.pos[c][t];
            if (p == Engine.YARD) continue;
            s += p + 8 * scale;
            if (p == r.home) {
                s += 14 * scale;
                continue;
            }
            int square = r.square(c, p);
            if (r.isSafe(square)) {
                s += 4 * scale;
                continue;
            }
            boolean paired = false;
            for (int u = 0; u < 4; u++) paired |= u != t && e.pos[c][u] == p;
            s -= danger(e, c, square, paired && r.pairs) * (p + 12 * scale);
            if (paired && r.pairs) s += 2;
        }
        return s;
    }

    /** Approximate chance that a rival lands on this square with one throw. */
    private static double danger(Engine e, int me, int square, boolean paired) {
        Rules r = e.rules;
        int[][] all = r.throwsList();
        double escape = 1;
        for (int c = 0; c < 4; c++) {
            if (e.kind[c] == Engine.OFF || e.friends(c, me)) continue;
            int hits = 0;
            for (int[] d : all) {
                boolean hit = false;
                for (int t = 0; t < 4 && !hit; t++) {
                    int p = e.pos[c][t];
                    if (p == Engine.YARD || p == r.home) continue;
                    if (paired) {
                        boolean pair = false;
                        for (int u = 0; u < 4; u++) pair |= u != t && e.pos[c][u] == p;
                        hit = pair && d[0] == d[1] && reaches(r, c, p, d[0], square);
                    } else {
                        hit = reaches(r, c, p, d[0], square)
                            || (d[1] > 0 && (reaches(r, c, p, d[1], square) || reaches(r, c, p, d[0] + d[1], square)));
                    }
                }
                if (hit) hits++;
            }
            escape *= 1 - hits / (double) all.length;
        }
        return 1 - escape;
    }

    private static boolean reaches(Rules r, int c, int p, int count, int square) {
        return p + count <= r.lapEnd && r.square(c, p + count) == square;
    }
}
