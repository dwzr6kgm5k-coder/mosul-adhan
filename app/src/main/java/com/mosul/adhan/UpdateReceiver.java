package com.mosul.adhan;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** الفحص اليومي للأوقات والنسخة الجديدة (من AlarmManager). */
public class UpdateReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        final PendingResult result = goAsync(); // يخلي النظام ينتظر الخيط لحد ما يخلص التنزيل
        Updater.checkAsync(ctx, false, new Runnable() {
            @Override public void run() { result.finish(); }
        });
    }
}
