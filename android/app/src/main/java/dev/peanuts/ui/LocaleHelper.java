package dev.peanuts.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.os.LocaleList;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public final class LocaleHelper {
    public static final String LANG_SYSTEM = "";
    public static final String LANG_ZH_CN = "zh-CN";
    public static final String LANG_EN = "en";

    private static final String FILE_NAME = "app_lang.txt";
    private static final Locale SYSTEM_LOCALE = Locale.getDefault();

    private LocaleHelper() {}

    public static String getLanguage(Context context) {
        if (context == null) return LANG_SYSTEM;
        File f = new File(context.getFilesDir(), FILE_NAME);
        if (!f.isFile()) return LANG_SYSTEM;
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[32];
            int n = in.read(buf);
            return n > 0 ? new String(buf, 0, n, StandardCharsets.UTF_8).trim() : LANG_SYSTEM;
        } catch (Exception e) {
            return LANG_SYSTEM;
        }
    }

    public static void setLanguage(Context context, String langTag) {
        if (context == null) return;
        File f = new File(context.getFilesDir(), FILE_NAME);
        if (langTag == null || langTag.isEmpty()) {
            f.delete();
            return;
        }
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(langTag.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {}
    }

    public static boolean isZh(Context context) {
        if (context == null) return false;
        String lang = getLanguage(context);
        if (LANG_ZH_CN.equals(lang)) return true;
        if (LANG_EN.equals(lang)) return false;
        Locale sys = context.getResources().getConfiguration().getLocales().get(0);
        return sys != null && "zh".equalsIgnoreCase(sys.getLanguage());
    }

    public static Context wrap(Context base) {
        String lang = getLanguage(base);
        if (lang.isEmpty()) {
            Locale.setDefault(SYSTEM_LOCALE);
            return base;
        }

        Locale locale = Locale.forLanguageTag(lang);
        Locale.setDefault(locale);

        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocales(new LocaleList(locale));
        return base.createConfigurationContext(config);
    }
}
