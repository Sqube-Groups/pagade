package app.pagade.offline;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Rules and state for all four games. Contains no Android code so it can be tested on a computer.
 * Seats run anticlockwise, the way pawns travel: 0 red, 1 green, 2 black, 3 yellow.
 */
final class Engine {
    static final int OFF = 0, HUMAN = 1, BOT = 2, YARD = Rules.YARD;

    enum Result { CHOOSE, NO_MOVE, NEED_DOUBLE, TURN_LOST }

    static final class Move {
        int color, token, from, to;
        /** Second pawn when a pair moves together, otherwise -1. */
        int partner = -1;
        /** Which dice are used: 1 the first, 2 the second, 3 both. */
        int dice;
        /** Squares moved by each pawn. */
        int count;
        /** Positions passed, ending at the destination. */
        int[] steps;
        /** Filled in when played: {color, token, position}. */
        final List<int[]> cut = new ArrayList<>();
        boolean finished;
    }

    final Rules rules;
    final boolean teams;
    final int[] kind = new int[4];
    final int[][] pos = new int[4][];
    final boolean[] hasCut = new boolean[4], started = new boolean[4];
    final int[] order = {-1, -1, -1, -1};
    /** Values still to be played, 0 when used. */
    final int[] dice = new int[2];
    int level, turn, streak;
    boolean special, extra, over;

    Engine(int game, int[] kinds, boolean teams, int level, int first) {
        rules = Rules.of(game);
        this.teams = teams;
        this.level = level;
        System.arraycopy(kinds, 0, kind, 0, 4);
        for (int c = 0; c < 4; c++) pos[c] = rules.startCopy();
        turn = first;
        int n = players();
        if (n < 2 || kind[first] == OFF || (teams && n != 4)) throw new IllegalArgumentException("players");
    }

    Engine(Engine o) {
        rules = o.rules;
        teams = o.teams;
        System.arraycopy(o.kind, 0, kind, 0, 4);
        for (int c = 0; c < 4; c++) {
            pos[c] = o.pos[c].clone();
            hasCut[c] = o.hasCut[c];
            started[c] = o.started[c];
            order[c] = o.order[c];
        }
        dice[0] = o.dice[0];
        dice[1] = o.dice[1];
        level = o.level;
        turn = o.turn;
        streak = o.streak;
        special = o.special;
        extra = o.extra;
        over = o.over;
    }

    int players() {
        int n = 0;
        for (int k : kind) if (k != OFF) n++;
        return n;
    }

    boolean friends(int a, int b) {
        return a == b || (teams && (a + b) % 2 == 0);
    }

    boolean waiting() {
        return dice[0] == 0 && dice[1] == 0;
    }

    int homeCount(int c) {
        int n = 0;
        for (int p : pos[c]) if (p == rules.home) n++;
        return n;
    }

    int place(int c) {
        for (int i = 0; i < 4; i++) if (order[i] == c) return i;
        return -1;
    }

    int progress(int c) {
        int s = 0;
        for (int p : pos[c]) s += p + 1;
        return s;
    }

    private boolean playing(int c) {
        return kind[c] != OFF && homeCount(c) < 4;
    }

    // ---- Throwing ----

    Result roll(int a, int b) {
        if (over || !waiting()) throw new IllegalStateException("not waiting for a throw");
        boolean known = false;
        for (int[] t : rules.throwsList()) known |= t[0] == a && t[1] == b;
        if (!known) throw new IllegalArgumentException("throw");
        special = rules.special(a, b);
        extra = false;
        streak = special && rules.threeVoid ? streak + 1 : 0;
        if (rules.threeVoid && streak == 3) {
            nextTurn();
            return Result.TURN_LOST;
        }
        if (rules.doubleToStart && !started[turn]) {
            if (!special) {
                nextTurn();
                return Result.NEED_DOUBLE;
            }
            started[turn] = true;
        }
        extra = special && rules.extraOnSpecial;
        dice[0] = a;
        dice[1] = b;
        if (!moves().isEmpty()) return Result.CHOOSE;
        endThrow();
        return Result.NO_MOVE;
    }

    // ---- Moving ----

    List<Move> moves() {
        List<Move> out = new ArrayList<>();
        if (over || waiting()) return out;
        int yard = 0;
        for (int p : pos[turn]) if (p == YARD) yard++;
        boolean both = dice[0] > 0 && dice[1] > 0;
        for (int t = 0; t < 4; t++) {
            int p = pos[turn][t];
            if (p == rules.home) continue;
            if (rules.enterFirst && yard > 0 && p != YARD) continue;
            if (dice[0] > 0) add(out, t, -1, 1, dice[0]);
            if (dice[1] > 0 && !(both && dice[0] == dice[1])) add(out, t, -1, 2, dice[1]);
            // Both cut pawns must come back, one for each dice, before a total can be used.
            if (both && !(rules.enterFirst && yard > 1)) add(out, t, -1, 3, dice[0] + dice[1]);
            if (both && rules.pairs && dice[0] == dice[1] && p != YARD) {
                for (int u = t + 1; u < 4; u++) if (pos[turn][u] == p) add(out, t, u, 3, dice[0]);
            }
        }
        return out;
    }

    private void add(List<Move> out, int token, int partner, int use, int count) {
        int p = pos[turn][token];
        int[] steps;
        if (p == YARD && rules.id == Rules.PACHISI) {
            // Special throws place a pawn on the first square. With none in play, any throw brings one in.
            if (special) {
                steps = new int[] {0};
            } else {
                for (int q : pos[turn]) if (q != YARD && q != rules.home) return;
                steps = walk(p, count);
            }
        } else {
            steps = walk(p, count);
        }
        if (steps == null) return;
        int to = steps[steps.length - 1], pawns = partner < 0 ? 1 : 2;
        if (!canLand(token, partner, to, pawns)) return;
        for (Move m : out) {
            // Pawns standing together are interchangeable.
            if (m.from == p && m.dice == use && (m.partner < 0) == (partner < 0)) return;
        }
        Move m = new Move();
        m.color = turn;
        m.token = token;
        m.partner = partner;
        m.dice = use;
        m.count = count;
        m.from = p;
        m.to = to;
        m.steps = steps;
        out.add(m);
    }

    /** Follows the route. Without a cut, a pawn passes its way home and goes round again. */
    private int[] walk(int p, int count) {
        int[] steps = new int[count];
        for (int i = 0; i < count; i++) {
            if (p == rules.lapEnd && rules.mustCut && !hasCut[turn]) p -= rules.lap;
            if (++p > rules.home) return null;
            steps[i] = p;
        }
        return steps;
    }

    private boolean canLand(int token, int partner, int to, int pawns) {
        if (rules.isDeadEnd(to)) return false;
        int square = rules.square(turn, to);
        if (square < 0 || square >= Rules.PRIVATE) return true;
        int own = 0, friends = 0, foes = 0;
        for (int c = 0; c < 4; c++) {
            for (int t = 0; t < 4; t++) {
                if (c == turn && (t == token || t == partner)) continue;
                if (kind[c] == OFF || rules.square(c, pos[c][t]) != square) continue;
                if (c == turn) own++;
                if (friends(c, turn)) friends++; else foes++;
            }
        }
        boolean safe = rules.isSafe(square);
        if (rules.pairs) {
            if (safe) return own + pawns <= 2;
            return friends + pawns <= 2 && (foes < 2 || pawns == 2);
        }
        return !(rules.id == Rules.PACHISI && safe && foes > 0);
    }

    void play(Move m) {
        boolean legal = false;
        for (Move o : moves()) {
            legal |= o.token == m.token && o.partner == m.partner && o.dice == m.dice && o.to == m.to;
        }
        if (!legal || m.color != turn) throw new IllegalStateException("illegal move");
        pos[turn][m.token] = m.to;
        if (m.partner >= 0) pos[turn][m.partner] = m.to;
        if ((m.dice & 1) != 0) dice[0] = 0;
        if ((m.dice & 2) != 0) dice[1] = 0;
        int square = rules.square(turn, m.to);
        if (square >= 0 && !rules.isSafe(square)) {
            for (int c = 0; c < 4; c++) {
                if (friends(c, turn) || kind[c] == OFF) continue;
                for (int t = 0; t < 4; t++) {
                    if (rules.square(c, pos[c][t]) != square) continue;
                    m.cut.add(new int[] {c, t, pos[c][t]});
                    pos[c][t] = rules.cutTo;
                }
            }
        }
        if (!m.cut.isEmpty()) {
            hasCut[turn] = true;
            if (rules.extraOnCut) extra = true;
        }
        m.finished = homeCount(turn) == 4;
        if (m.finished) {
            rank(turn);
            extra = false;
            dice[0] = dice[1] = 0;
            finishIfDecided();
        }
        if (!over && moves().isEmpty()) endThrow();
    }

    private void endThrow() {
        dice[0] = dice[1] = 0;
        if (!extra) nextTurn();
    }

    private void nextTurn() {
        streak = 0;
        extra = false;
        do turn = (turn + 1) % 4; while (!playing(turn));
    }

    private void rank(int c) {
        for (int i = 0; i < 4; i++) {
            if (order[i] < 0) {
                order[i] = c;
                return;
            }
        }
    }

    private void finishIfDecided() {
        if (teams) {
            int mate = (turn + 2) % 4;
            if (homeCount(mate) < 4) return;
            Arrays.fill(order, -1);
            order[0] = turn;
            order[1] = mate;
        } else {
            int left = 0, humans = 0;
            for (int c = 0; c < 4; c++) {
                if (!playing(c)) continue;
                left++;
                if (kind[c] == HUMAN) humans++;
            }
            if (left > 1 && humans > 0) return;
        }
        while (true) {
            int best = -1;
            for (int c = 0; c < 4; c++) {
                if (kind[c] != OFF && place(c) < 0 && (best < 0 || progress(c) > progress(best))) best = c;
            }
            if (best < 0) break;
            rank(best);
        }
        over = true;
    }

    // ---- Saving ----

    String encode() {
        StringBuilder s = new StringBuilder("1");
        int[] head = {rules.id, teams ? 1 : 0, level, turn, streak, special ? 1 : 0, extra ? 1 : 0, dice[0], dice[1]};
        for (int v : head) s.append(',').append(v);
        for (int c = 0; c < 4; c++) {
            s.append(',').append(kind[c]).append(',').append(order[c]);
            s.append(',').append(hasCut[c] ? 1 : 0).append(',').append(started[c] ? 1 : 0);
            for (int p : pos[c]) s.append(',').append(p);
        }
        return s.toString();
    }

    /** Restores a saved game. Returns null unless every value describes a playable position. */
    static Engine decode(String text) {
        if (text == null || text.length() > 300) return null;
        try {
            String[] parts = text.split(",", -1);
            if (parts.length != 42 || !parts[0].equals("1")) return null;
            int[] v = new int[42];
            for (int i = 0; i < 42; i++) v[i] = Integer.parseInt(parts[i]);
            int[] max = {1, Rules.COUNT - 1, 1, 2, 3, 2, 1, 1, 25, 6};
            for (int i = 0; i < 10; i++) if (v[i] < 0 || v[i] > max[i]) return null;
            int[] kinds = {v[10], v[18], v[26], v[34]};
            for (int k : kinds) if (k < OFF || k > BOT) return null;
            Engine e = new Engine(v[1], kinds, v[2] == 1, v[3], v[4]);
            e.streak = v[5];
            e.special = v[6] == 1;
            e.extra = v[7] == 1;
            e.dice[0] = v[8];
            e.dice[1] = v[9];
            int finished = 0, ranked = 0, left = 0, humans = 0;
            for (int c = 0; c < 4; c++) {
                int at = 10 + c * 8;
                e.order[c] = v[at + 1];
                if (v[at + 2] < 0 || v[at + 2] > 1 || v[at + 3] < 0 || v[at + 3] > 1) return null;
                e.hasCut[c] = v[at + 2] == 1;
                e.started[c] = v[at + 3] == 1;
                for (int t = 0; t < 4; t++) {
                    int p = v[at + 4 + t];
                    if (p < e.rules.cutTo || p > e.rules.home || e.rules.isDeadEnd(p)) return null;
                    if (p > e.rules.lapEnd && e.rules.mustCut && !e.hasCut[c]) return null;
                    e.pos[c][t] = p;
                }
                if (kinds[c] == OFF) continue;
                if (e.homeCount(c) == 4) finished++; else left++;
                if (kinds[c] == HUMAN) humans++;
            }
            for (int i = 0; i < 4; i++) {
                int c = e.order[i];
                if (c < -1 || c > 3) return null;
                if (c == -1) continue;
                if (i != ranked || kinds[c] == OFF || e.homeCount(c) < 4 || e.place(c) != i) return null;
                ranked++;
            }
            if (finished != ranked || left < 2 || humans < 1 || !e.playing(e.turn)) return null;
            if (e.teams && e.homeCount(0) + e.homeCount(2) == 8) return null;
            if (e.teams && e.homeCount(1) + e.homeCount(3) == 8) return null;
            for (int i = 0; i < 2; i++) {
                boolean known = e.dice[i] == 0;
                for (int[] t : e.rules.throwsList()) known |= t[i] == e.dice[i];
                if (!known) return null;
            }
            if (!e.waiting() && e.moves().isEmpty()) return null;
            return e;
        } catch (IllegalArgumentException bad) {
            return null;
        }
    }
}
