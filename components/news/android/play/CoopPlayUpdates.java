package me.nillerusr;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.widget.Toast;

import com.google.android.play.core.appupdate.AppUpdateInfo;
import com.google.android.play.core.appupdate.AppUpdateManagerFactory;
import com.google.android.play.core.install.model.UpdateAvailability;

/** Play supplies account/device eligibility. Installation is initiated in the store. */
final class CoopPlayUpdates {
    static void check(Activity activity, CoopReleaseNews.UpdateResult result) {
        try {
            int installed = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0).versionCode;
            AppUpdateManagerFactory.create(activity).getAppUpdateInfo().addOnCompleteListener(task -> {
                AppUpdateInfo info = task.isSuccessful() ? task.getResult() : null;
                result.complete(info != null && info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE
                        && info.availableVersionCode() > installed ? info.availableVersionCode() : 0);
            });
        } catch (PackageManager.NameNotFoundException | RuntimeException unavailable) {
            result.complete(0);
        }
    }

    static void open(Activity activity) {
        String id = Uri.encode(activity.getPackageName());
        Intent market = new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + id));
        market.setPackage("com.android.vending");
        try {
            activity.startActivity(market);
        } catch (ActivityNotFoundException unavailable) {
            try {
                activity.startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://play.google.com/store/apps/details?id=" + id)));
            } catch (ActivityNotFoundException missingBrowser) {
                Toast.makeText(activity, "Google Play", Toast.LENGTH_SHORT).show();
            }
        }
    }
}
