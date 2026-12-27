package com.mosul.adhan;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * التنبيه على النسخ الجديدة من موقع التطبيق.
 *
 * مرة باليوم (وكل ما ينفتح التطبيق) يقرا version.json من الموقع. إذا اكو نسخة أحدث يطلّع إشعار،
 * والضغطة عليه تنزّل الملف بالمتصفح.
 *
 * التطبيق ما ينصّب التحديث بنفسه عن قصد: صلاحية REQUEST_INSTALL_PACKAGES تخلي حماية Play Protect
 * تشك بالتطبيقات اللي من برّه المتجر، والنسخة 1.2 اللي جانت بيها ما تنصّبت على تلفون حقيقي.
 */
public final class Updater {

    static final String SITE = "https://dwzr6kgm5k-coder.github.io/mosul-adhan/";
    public static final String VERSION_URL = SITE + "version.json";
    private static final String CHANNEL_ID = "updates";
    private static final int NOTIF_ID = 200;
    private static final String PREFS = "updater";

    private Updater() {}

    /** اسم النسخة الأحدث إذا موجودة بالموقع، أو null. */
    public static String pendingVersionName(Context ctx) {
        SharedPreferences sp = sp(ctx);
        return sp.getInt("code", 0) > installedCode(ctx) ? sp.getString("name", "") : null;
    }

    /** يحدّث جدول الأوقات ويفحص النسخة بخيط منفصل. onDone ينادى على الخيط الرئيسي من يخلص. */
    public static void checkAsync(Context context, final boolean fromUi, final Runnable onDone) {
        final Context ctx = context.getApplicationContext();
        new Thread(new Runnable() {
            @Override public void run() {
                updateTimes(ctx);
                if (checkNow(ctx) && !fromUi) notifyOnce(ctx);
                new Handler(Looper.getMainLooper()).post(onDone);
            }
        }, "update-check").start();
    }

    private static void updateTimes(Context ctx) {
        try {
            if (TimesTable.save(ctx, new String(fetch(TimesTable.URL), "UTF-8"))) AlarmScheduler.scheduleNext(ctx);
        } catch (Exception ignored) { } // نبقى على آخر جدول عندنا
    }

    /** يرجّع true إذا اكو نسخة أحدث بالموقع. */
    static boolean checkNow(Context ctx) {
        try {
            deleteOldDownloads(ctx);
            return accept(ctx, new JSONObject(new String(fetch(VERSION_URL), "UTF-8")));
        } catch (Exception e) {
            return false; // ماكو إنترنت أو الموقع واكف: نحاول باجر
        }
    }

    static boolean accept(Context ctx, JSONObject json) throws Exception {
        int code = json.getInt("versionCode");
        String url = json.getString("apk");
        if (code <= installedCode(ctx) || !url.startsWith(SITE)) return false;
        sp(ctx).edit().putInt("code", code).putString("name", json.optString("versionName", ""))
                .putString("url", url).apply();
        return true;
    }

    /** يفتح رابط النسخة الجديدة بالمتصفح. */
    public static Intent downloadIntent(Context ctx) {
        return new Intent(Intent.ACTION_VIEW, Uri.parse(sp(ctx).getString("url", SITE)))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    /** إشعار واحد لكل نسخة، حتى ما نزعج المستخدم كل يوم. */
    private static void notifyOnce(Context ctx) {
        SharedPreferences sp = sp(ctx);
        int code = sp.getInt("code", 0);
        if (sp.getInt("notified", 0) >= code) return;
        sp.edit().putInt("notified", code).apply();

        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL_ID, "تحديثات التطبيق",
                NotificationManager.IMPORTANCE_DEFAULT));
        nm.notify(NOTIF_ID, new Notification.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("نسخة جديدة من أذان الموصل " + sp.getString("name", ""))
                .setContentText("اضغط هنا حتى تنزّلها، وبعدين نصّبها فوك القديمة")
                .setContentIntent(PendingIntent.getActivity(ctx, 3, downloadIntent(ctx),
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE))
                .setAutoCancel(true)
                .build());
    }

    public static void cancelNotification(Context ctx) {
        ((NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(NOTIF_ID);
    }

    /** فحص يومي بالخلفية. */
    public static void scheduleDaily(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = PendingIntent.getBroadcast(ctx, 5, new Intent(ctx, UpdateReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.setInexactRepeating(AlarmManager.RTC, System.currentTimeMillis() + AlarmManager.INTERVAL_HOUR * 3,
                AlarmManager.INTERVAL_DAY, pi);
    }

    // ===== مساعدات =====

    static String installedName(Context ctx) {
        PackageInfo info = info(ctx);
        return info == null ? "" : info.versionName;
    }

    static int installedCode(Context ctx) {
        PackageInfo info = info(ctx);
        return info == null ? Integer.MAX_VALUE : info.versionCode;
    }

    private static PackageInfo info(Context ctx) {
        try {
            return ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    /** النسخة 1.2 جانت تخزن ملفات التحديث داخل التطبيق. */
    private static void deleteOldDownloads(Context ctx) {
        File dir = new File(ctx.getFilesDir(), "update");
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) f.delete();
        dir.delete();
    }

    private static SharedPreferences sp(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static byte[] fetch(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url + "?t=" + System.currentTimeMillis()).openConnection();
        try {
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            c.setUseCaches(false);
            if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
            InputStream in = c.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            return out.toByteArray();
        } finally {
            c.disconnect();
        }
    }
}
