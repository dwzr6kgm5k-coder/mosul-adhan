package com.mosul.adhan;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Locale;

/**
 * جدول أوقات جاهز لكل يوم، من docs/times.json بالموقع، ونسخة منه مدمجة بالتطبيق (res/raw/times.json).
 * الجدول هو المعتمد حتى تطلع الأوقات نفس صفحة المواقيت بالضبط، وتصحيحه بالموقع يوصل لكل التلفونات بدون نسخة جديدة.
 * اليوم اللي ما موجود بالجدول ينحسب فلكياً (PrayerTimes).
 */
final class TimesTable {

    static final String URL = Updater.SITE + "times.json";
    private static final String PREFS = "times_table";
    /** إذا صف بالجدول يفرق عن الحساب الفلكي أكثر من هيچ، فهو غلط كتابة وما ناخذه. */
    private static final int MAX_DIFF = 6;

    private static JSONObject bundled, downloaded;

    private TimesTable() {}

    /** أوقات اليوم الستة بالدقائق من منتصف الليل بتوقيت العراق. */
    static synchronized int[] minutes(Context ctx, int year, int month, int day) {
        load(ctx);
        int[] computed = PrayerTimes.computeMinutes(year, month, day);
        String key = String.format(Locale.US, "%04d-%02d-%02d", year, month, day);
        int[] row = row(downloaded, key, computed);
        if (row == null) row = row(bundled, key, computed);
        return row == null ? computed : row;
    }

    /** يحفظ جدول نزل من الموقع. يرجّع true إذا تغيّر عن المحفوظ. */
    static synchronized boolean save(Context ctx, String text) throws JSONException {
        JSONObject json = new JSONObject(text);
        SharedPreferences sp = sp(ctx);
        if (text.equals(sp.getString("json", null))) return false;
        sp.edit().putString("json", text).apply();
        downloaded = json;
        return true;
    }

    static int[] row(JSONObject table, String key, int[] computed) {
        JSONArray a = table.optJSONArray(key);
        if (a == null || a.length() != computed.length) return null;
        int[] m = new int[computed.length];
        for (int i = 0; i < m.length; i++) {
            m[i] = a.optInt(i, -1);
            if (Math.abs(m[i] - computed[i]) > MAX_DIFF) return null;
        }
        return m;
    }

    private static void load(Context ctx) {
        if (bundled == null) bundled = parse(readBundled(ctx));
        if (downloaded == null) downloaded = parse(sp(ctx).getString("json", "{}"));
    }

    private static JSONObject parse(String text) {
        try {
            return new JSONObject(text);
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    private static String readBundled(Context ctx) {
        try {
            InputStream in = ctx.getResources().openRawResource(R.raw.times);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            return out.toString("UTF-8");
        } catch (Exception e) {
            return "{}";
        }
    }

    private static SharedPreferences sp(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
