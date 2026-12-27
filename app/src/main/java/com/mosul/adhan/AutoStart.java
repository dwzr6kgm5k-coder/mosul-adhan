package com.mosul.adhan;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import java.util.Locale;

/**
 * شركات مثل شاومي وأوبو وريلمي وتكنو توقف التطبيقات بالخلفية وما تخليها تشتغل بعد إعادة التشغيل
 * إلا إذا المستخدم سمح بـ "التشغيل التلقائي". ماكو طريقة رسمية نعرف بيها إذا مسموح، فنفتحله الشاشة ونسأله مرة وحدة.
 */
final class AutoStart {

    private static final String[][] SCREENS = {
            {"xiaomi redmi poco", "com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"},
            {"oppo realme oneplus", "com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"},
            {"oppo realme oneplus", "com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"},
            {"oppo realme oneplus", "com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"},
            {"vivo iqoo", "com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"},
            {"vivo iqoo", "com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"},
            {"huawei honor", "com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
            {"huawei honor", "com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"},
            {"tecno infinix itel", "com.transsion.phonemaster", "com.cyin.himgr.autostart.AutoStartActivity"},
    };

    private AutoStart() {}

    static boolean isNeeded() {
        String maker = Build.MANUFACTURER.toLowerCase(Locale.US);
        for (String[] s : SCREENS) if (matches(s, maker)) return true;
        return false;
    }

    /** يفتح شاشة التشغيل التلقائي للشركة، وإذا ما موجودة يفتح معلومات التطبيق. */
    static void open(Activity a) {
        String maker = Build.MANUFACTURER.toLowerCase(Locale.US);
        for (String[] s : SCREENS) {
            if (!matches(s, maker)) continue;
            try {
                a.startActivity(new Intent().setComponent(new ComponentName(s[1], s[2])));
                return;
            } catch (Exception ignored) { } // الشاشة ما موجودة بهالإصدار أو ممنوعة
        }
        a.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + a.getPackageName())));
    }

    private static boolean matches(String[] screen, String maker) {
        return maker.length() > 0 && (" " + screen[0] + " ").contains(" " + maker + " ");
    }
}
