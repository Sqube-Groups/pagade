package app.pagade.offline;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** App texts in the chosen language, read from assets/lang. */
final class Lang {
    static final String[] CODES = {"kn", "en", "hi", "te", "ta", "ml", "mr", "gu", "bn", "pa", "or"};
    static final String[] NAMES = {"ಕನ್ನಡ", "English", "हिन्दी", "తెలుగు", "தமிழ்", "മലയാളം", "मराठी", "ગુજરાતી", "বাংলা", "ਪੰਜਾਬੀ", "ଓଡ଼ିଆ"};
    private static final String[] FONTS = {"balootamma2", "baloo2", "baloo2", "balootammudu2", "baloothambi2",
        "baloochettan2", "baloo2", "baloobhai2", "balooda2", "baloopaaji2", "baloobhaina2"};
    private static final Map<String, String> TEXT = new HashMap<>();
    static int current = 1;

    private Lang() {}

    static int index(String code) {
        for (int i = 0; i < CODES.length; i++) if (CODES[i].equals(code)) return i;
        return -1;
    }

    /** The phone's language when it is supported, otherwise English. */
    static int fromPhone() {
        return Math.max(index(Locale.getDefault().getLanguage()), index("en"));
    }

    static void use(Context c, int language) {
        String[] keys = lines(c, "keys"), values = lines(c, CODES[language]);
        for (int i = 0; i < keys.length; i++) TEXT.put(keys[i], values[i]);
        current = language;
    }

    static String font(int language) {
        return "fonts/" + FONTS[language] + ".ttf";
    }

    static String get(String key) {
        String s = TEXT.get(key);
        return s != null ? s : key;
    }

    private static String[] lines(Context c, String file) {
        try (InputStream in = c.getAssets().open("lang/" + file + ".txt")) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8).trim().split("\n");
        } catch (IOException e) {
            throw new IllegalStateException("missing language file", e);
        }
    }
}
