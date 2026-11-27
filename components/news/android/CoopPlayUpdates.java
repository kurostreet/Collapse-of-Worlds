package me.nillerusr;

import android.app.Activity;

/** Local APK delivery never guesses Play eligibility. */
final class CoopPlayUpdates {
    static void check(Activity activity, CoopReleaseNews.UpdateResult result) {
        result.complete(0);
    }

    static void open(Activity activity) {}
}
