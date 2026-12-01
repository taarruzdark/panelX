package tr.yerelpanel;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.os.Build;
import java.io.IOException;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.json.JSONObject;

/**
 * Tablet updates arrive from the paired Mac, never from the internet: the Mac has already checked the release
 * signature, and the tablet checks the APK digest again before handing it to Android's own installer, which
 * asks the user to confirm.
 */
final class TabletUpdate {
    static final String STATUS_ACTION = "tr.yerelpanel.INSTALL_STATUS";

    private TabletUpdate() {}

    static int installedCode(Context context) {
        try {
            return context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionCode;
        } catch (PackageManager.NameNotFoundException impossible) {
            return 0;
        }
    }

    /** The update the Mac offers, when it is newer than this app; otherwise null. */
    static JSONObject offered(Context context, JSONObject status) {
        JSONObject update = status == null ? null : status.optJSONObject("update");
        if (update == null || update.optInt("versionCode") <= installedCode(context)) return null;
        return update;
    }

    static String sha256(byte[] data) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(data);
            StringBuilder text = new StringBuilder();
            for (byte b : digest) text.append(String.format("%02x", b & 0xff));
            return text.toString();
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    /** Writes the APK into an install session; Android then shows its confirmation screen. */
    static void install(Activity activity, byte[] apk) throws IOException {
        PackageInstaller installer = activity.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(activity.getPackageName());
        int id = installer.createSession(params);
        try (PackageInstaller.Session session = installer.openSession(id)) {
            try (OutputStream out = session.openWrite("kumanda.apk", 0, apk.length)) {
                out.write(apk);
                session.fsync(out);
            }
            Intent status = new Intent(activity, MainActivity.class).setAction(STATUS_ACTION);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            PendingIntent pending = PendingIntent.getActivity(activity, id, status, flags);
            session.commit(pending.getIntentSender());
        }
    }

    /** Follows up an installer callback; returns a message to show, or null. */
    static String handle(Activity activity, Intent intent) {
        if (intent == null || !STATUS_ACTION.equals(intent.getAction())) return null;
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        switch (status) {
            case PackageInstaller.STATUS_PENDING_USER_ACTION:
                Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
                if (confirm != null) activity.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return null;
            case PackageInstaller.STATUS_SUCCESS:
                return L.t("Tablet uygulaması güncellendi.");
            case PackageInstaller.STATUS_FAILURE_ABORTED:
                return L.t("Güncelleme iptal edildi.");
            case PackageInstaller.STATUS_FAILURE_CONFLICT:
            case PackageInstaller.STATUS_FAILURE_INCOMPATIBLE:
                return L.t("Bu sürüm başka bir anahtarla imzalanmış. Tablet uygulamasını bir kez kaldırıp yeni sürümü kur.");
            default:
                return L.t("Güncelleme kurulamadı.");
        }
    }
}
