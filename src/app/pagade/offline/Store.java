package app.pagade.offline;

import android.content.Context;
import android.content.SharedPreferences;

/** Settings and the current game, kept in the app's private storage. */
final class Store {
    static final int NAME_LIMIT = 12;
    private final SharedPreferences prefs;
    boolean sound, vibrate, fast, autoMove;
    /** Chosen language, or -1 before the first choice. */
    int language, lastGame;

    Store(Context c) {
        prefs = c.getSharedPreferences("pagade", Context.MODE_PRIVATE);
        sound = prefs.getBoolean("sound", true);
        vibrate = prefs.getBoolean("vibrate", true);
        fast = prefs.getBoolean("fast", false);
        autoMove = prefs.getBoolean("autoMove", true);
        language = Lang.index(prefs.getString("language", ""));
        lastGame = Math.max(0, Math.min(Rules.COUNT - 1, prefs.getInt("lastGame", 0)));
    }

    void saveSettings() {
        prefs.edit().putBoolean("sound", sound).putBoolean("vibrate", vibrate)
            .putBoolean("fast", fast).putBoolean("autoMove", autoMove)
            .putString("language", language < 0 ? "" : Lang.CODES[language]).putInt("lastGame", lastGame).apply();
    }

    Engine loadGame() {
        return Engine.decode(prefs.getString("game", null));
    }

    void saveGame(Engine e) {
        if (e.over) prefs.edit().remove("game").apply();
        else prefs.edit().putString("game", e.encode()).apply();
    }

    String[] loadNames() {
        String[] names = new String[4];
        for (int c = 0; c < 4; c++) names[c] = clean(prefs.getString("name" + c, ""));
        return names;
    }

    /** Name to show: the typed one, or the colour in the current language. */
    static String shown(String[] names, int c) {
        return names[c].isEmpty() ? Lang.get(Ui.NAME_KEYS[c]) : names[c];
    }

    void saveNames(String[] names) {
        SharedPreferences.Editor e = prefs.edit();
        for (int c = 0; c < 4; c++) e.putString("name" + c, names[c]);
        e.apply();
    }

    static String clean(String s) {
        s = s.replaceAll("\\p{Cntrl}", "").trim();
        if (s.length() > NAME_LIMIT) s = s.substring(0, NAME_LIMIT).trim();
        return s;
    }
}
