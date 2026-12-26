package com.sqube.pagade;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.LongAdder;

public final class EngineTest {
    static final LongAdder checks = new LongAdder();

    static void check(boolean ok, String what) {
        checks.increment();
        if (!ok) throw new AssertionError(what);
    }

    static Engine two(int game) {
        return new Engine(game, new int[] {1, 0, 1, 0}, false, 1, 0);
    }

    static Engine.Move find(Engine e, int token, int dice, boolean pair) {
        for (Engine.Move m : e.moves()) if (m.token == token && m.dice == dice && (m.partner >= 0) == pair) return m;
        return null;
    }

    @org.junit.Test public void everything() { main(new String[0]); }

    public static void main(String[] args) {
        List<Runnable> parts = new ArrayList<>();
        parts.add(EngineTest::routes);
        parts.add(EngineTest::mysuru);
        parts.add(EngineTest::others);
        for (int g = 0; g < Rules.COUNT; g++) {
            int game = g;
            parts.add(() -> saves(game));
            parts.add(() -> strength(game));
            for (int mode = 2; mode <= 5; mode++) {
                int m = mode;
                parts.add(() -> games(game, m, 400));
            }
        }
        parts.parallelStream().forEach(Runnable::run);
        System.out.println("PASS " + checks.sum() + " checks");
    }

    static void routes() {
        Rules r = Rules.of(Rules.MYSURU);
        check(r.square(0, 7) == 0 && r.square(0, 75) == 0, "route closes at the arm tip");
        check(r.square(0, 6) == r.square(0, 76) && r.square(0, 0) == r.square(0, 82), "same middle row out and home");
        check(r.square(1, 7) == 17 && r.square(0, 24) == 17, "seats are a quarter apart");
        Rules c = Rules.of(Rules.CHOWKA);
        for (int s = 0; s < 4; s++) {
            boolean[] seen = new boolean[24];
            for (int p = 0; p < 24; p++) seen[c.square(s, p)] = true;
            for (boolean b : seen) check(b, "chowka visits all squares");
        }
    }

    static void mysuru() {
        Engine e = two(Rules.MYSURU);
        check(e.roll(3, 6) == Engine.Result.CHOOSE, "pawns start on the board");
        check(find(e, 0, 3, false).to == 14, "one pawn can use the total");
        e.play(find(e, 0, 1, false));
        check(e.turn == 0 && e.dice[1] == 6, "second dice is still to play");
        e.play(find(e, 1, 2, false));
        check(e.turn == 2, "then the turn passes");
        e = two(Rules.MYSURU);
        e.roll(4, 4);
        Engine.Move pair = find(e, 2, 3, true);
        check(pair != null && pair.to == 15, "pair moves on doubles");
        e.play(pair);
        check(e.pos[0][2] == 15 && e.pos[0][3] == 15 && e.turn == 2, "both move, no extra throw");

        e = two(Rules.MYSURU);
        e.pos[0][0] = 20;
        e.pos[2][0] = 23 + 34; // the square 3 ahead of red
        check(e.rules.square(2, 57) == e.rules.square(0, 23), "test position");
        e.roll(3, 1);
        Engine.Move cut = find(e, 0, 1, false);
        e.play(cut);
        check(cut.cut.size() == 1 && e.pos[2][0] == -1 && e.hasCut[0], "cut");
        e.dice[1] = 0;
        e.turn = 2;
        e.roll(4, 6);
        for (Engine.Move m : e.moves()) check(m.from == -1, "cut pawn comes back first");
        e.play(find(e, 0, 1, false));
        check(e.pos[2][0] == 3 && !e.moves().isEmpty(), "enters on the square shown");

        e = two(Rules.MYSURU);
        e.pos[0] = new int[] {20, 5, 6, 0};
        e.pos[2] = new int[] {57, 57, 5, 6};
        e.roll(3, 1);
        check(find(e, 0, 1, false) == null, "single pawn cannot cut or join a rival pair");
        e.dice[0] = e.dice[1] = 0;
        e.pos[0][1] = 20;
        e.roll(3, 3);
        check(find(e, 0, 1, false) == null && find(e, 0, 3, true) != null, "a pair can cut a pair");
        Engine.Move m = find(e, 0, 3, true);
        e.play(m);
        check(m.cut.size() == 2, "both are cut");

        e = two(Rules.MYSURU);
        e.pos[0] = new int[] {74, 5, 6, 0};
        e.roll(3, 1);
        check(find(e, 0, 1, false).to == 9, "without a cut the pawn goes round again");
        e.hasCut[0] = true;
        check(find(e, 0, 1, false).to == 77, "after a cut it turns for home");
        e.pos[0][0] = 81;
        check(find(e, 0, 1, false) == null, "exact number for home");
        e.pos[0][0] = 80;
        check(find(e, 0, 1, false).to == 83, "home");

        e = new Engine(Rules.MYSURU, new int[] {1, 1, 1, 1}, true, 1, 0);
        e.pos[0][0] = 20;
        e.pos[2][0] = 57;
        e.roll(3, 1);
        Engine.Move mate = find(e, 0, 1, false);
        e.play(mate);
        check(mate.cut.isEmpty() && e.pos[2][0] == 57, "partners are not cut");
    }

    static void others() {
        Engine e = two(Rules.SAADA);
        check(e.roll(3, 4) == Engine.Result.NEED_DOUBLE && e.turn == 2, "doubles to start");
        e.turn = 0;
        check(e.roll(3, 3) == Engine.Result.CHOOSE, "started");
        e.play(find(e, 0, 3, false));
        check(e.pos[0][0] == 5 && e.turn == 0 && e.waiting(), "doubles throw again");
        e.pos[0][0] = 9;
        e.pos[2][0] = 12 + 34;
        check(e.rules.isSafe(e.rules.square(0, 12)), "crossed square");
        e.roll(3, 1);
        Engine.Move m = find(e, 0, 1, false);
        e.play(m);
        check(m.cut.isEmpty() && e.pos[2][0] == 46, "safe on a crossed square");

        e = two(Rules.PACHISI);
        check(e.roll(3, 0) == Engine.Result.CHOOSE && e.moves().get(0).to == 2, "first pawn enters on any throw");
        e.play(e.moves().get(0));
        e.turn = 0;
        e.roll(2, 0);
        check(e.moves().size() == 1, "others need a special throw");
        e.play(e.moves().get(0));
        e.turn = 0;
        e.roll(25, 0);
        check(e.moves().size() == 2, "enter or move");
        e.play(find(e, 1, 1, false));
        check(e.pos[0][1] == 0 && e.turn == 0, "placed on square one, throws again");

        e = two(Rules.CHOWKA);
        e.roll(8, 0);
        e.play(e.moves().get(0));
        e.roll(4, 0);
        e.play(find(e, 1, 1, false));
        check(e.roll(8, 0) == Engine.Result.TURN_LOST && e.turn == 2, "third special loses the turn");
        e = two(Rules.CHOWKA);
        e.pos[0][0] = 15;
        e.roll(2, 0);
        check(find(e, 0, 1, false).to == 1, "stays outside without a cut");
        e.hasCut[0] = true;
        check(find(e, 0, 1, false).to == 17, "goes inside after a cut");
    }

    static void step(Engine e, Random r) {
        if (e.waiting()) {
            int[][] all = e.rules.throwsList();
            int[] t = all[r.nextInt(all.length)];
            if (e.roll(t[0], t[1]) != Engine.Result.CHOOSE) return;
        }
        e.play(Bot.choose(e, r));
    }

    static void saves(int game) {
        String good = two(game).encode();
        check(Engine.decode(good) != null, "round trip");
        for (String s : new String[] {null, "", "x", good + ",1", "2" + good.substring(1), good.replace(",1,", ",9,")}) {
            check(Engine.decode(s) == null, "rejects " + s);
        }
        Random r = new Random(game);
        int usable = 0;
        for (int i = 0; i < 60000; i++) {
            String[] parts = good.split(",");
            for (int k = 0; k < 4; k++) parts[r.nextInt(42)] = String.valueOf(r.nextInt(4) > 0 ? r.nextInt(5) - 1 : r.nextInt(90) - 2);
            Engine e = Engine.decode(String.join(",", parts));
            if (e == null) continue;
            usable++;
            for (int k = 0; k < 15 && !e.over; k++) step(e, r); // must never crash or hang
        }
        check(usable > 0, "some altered saves are valid");
    }

    static void games(int game, int mode, int count) {
        Random r = new Random(game * 10 + mode);
        boolean teams = mode == 5;
        long total = 0;
        int longest = 0;
        for (int g = 0; g < count; g++) {
            int[] kinds = mode == 2 ? new int[] {1, 0, 1, 0} : new int[] {1, 1, 1, mode == 3 ? 0 : 1};
            Engine e = new Engine(game, kinds, teams, g % 3, 0);
            int n = 0;
            while (!e.over) {
                step(e, r);
                check(++n < 60000, "game ends: " + e.encode());
                if (e.over) break;
                String s = e.encode();
                Engine back = Engine.decode(s);
                check(back != null && back.encode().equals(s), "every position saves: " + s);
                squares(e);
            }
            for (int i = 0; i < Math.min(mode, 4); i++) check(e.order[i] >= 0, "all ranked");
            if (teams) check((e.order[0] + e.order[1]) % 2 == 0, "partners win together");
            total += n;
            longest = Math.max(longest, n);
        }
        System.out.printf("game %d, %s: average %d moves, longest %d%n", game, teams ? "2v2" : mode + " players", total / count, longest);
    }

    static void squares(Engine e) {
        for (int a = 0; a < 16; a++) {
            int c = a / 4, s = e.rules.square(c, e.pos[c][a % 4]);
            if (e.kind[c] == 0 || s < 0 || s >= Rules.PRIVATE) continue;
            int same = 0;
            for (int b = 0; b < 16; b++) {
                int d = b / 4;
                if (e.kind[d] == 0 || e.rules.square(d, e.pos[d][b % 4]) != s) continue;
                same++;
                check(e.rules.isSafe(s) || e.friends(c, d), "rivals share an unsafe square");
            }
            if (e.rules.pairs && !e.rules.isSafe(s)) check(same <= 2, "at most a pair on a square");
        }
    }

    static void strength(int game) {
        for (int[] pair : new int[][] {{1, 0}, {2, 1}}) {
            Random r = new Random(5);
            int wins = 0, n = 1000;
            for (int g = 0; g < n; g++) {
                Engine e = new Engine(game, new int[] {1, 0, 1, 0}, false, 0, g % 2 * 2);
                while (!e.over) {
                    e.level = e.turn == 0 ? pair[0] : pair[1];
                    step(e, r);
                }
                if (e.order[0] == 0) wins++;
            }
            System.out.printf("game %d: level %d beats level %d in %.0f%%%n", game, pair[0], pair[1], 100.0 * wins / n);
            check(wins > n / 2, "stronger level wins more: game " + game);
        }
    }
}
