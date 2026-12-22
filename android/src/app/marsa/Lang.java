package app.marsa;

import android.app.Application;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.view.View;
import java.util.Locale;

/** Shared by the foreground UI, player and background download service on API 29+. */
public final class Lang extends Application {
    private static volatile Resources strings;

    static Context localized(Context context) {
        String code = Transfers.prefs(context).getString("language", "ar");
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.setLocale(Locale.forLanguageTag(code));
        return context.createConfigurationContext(config);
    }

    @Override public void onCreate() {
        super.onCreate();
        Updates.worker.execute(()->Updates.clean(this));
        strings = localized(this).getResources();
    }

    static void select(Context context, String code) {
        Transfers.prefs(context).edit().putString("language", code).apply();
        strings = localized(context).getResources();
    }

    static boolean arabic() {
        return strings.getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
    }

    static String t(int id) { return strings.getString(id); }
}
