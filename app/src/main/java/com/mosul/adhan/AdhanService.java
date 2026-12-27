package com.mosul.adhan;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

/**
 * خدمة أمامية (Foreground Service) تشغّل صوت الأذان وتعرض إشعار بيه زر إيقاف.
 * الصوت ينلعب على مستوى صوت المنبه، فيشتغل حتى إذا التلفون على الصامت.
 */
public class AdhanService extends Service {

    private static final String CHANNEL_ID = "adhan";
    private static final String FALLBACK_CHANNEL_ID = "adhan_fallback";
    private static final int NOTIF_ID = 100;
    private static final String ACTION_STOP = "com.mosul.adhan.STOP";
    private static final String EXTRA_PRAYER = "prayer";
    private static final long MAX_PLAY_MS = 10 * 60_000L;

    private MediaPlayer player;
    private PowerManager.WakeLock wakeLock;
    private int currentPrayer;

    // مصادر الصوت بالترتيب: إذا واحد ما اشتغل ننتقل للي بعده
    static final int SOURCE_CUSTOM = 0, SOURCE_BUNDLED = 1, SOURCE_RINGTONE = 2;
    private int source;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable stopper = new Runnable() {
        @Override public void run() { stopSelf(); }
    };

    /** شغّل الأذان لصلاة معيّنة (يُستدعى من المنبه أو زر التجربة). */
    public static void play(Context ctx, int prayer) {
        Intent i = new Intent(ctx, AdhanService.class);
        i.putExtra(EXTRA_PRAYER, prayer);
        try {
            ctx.startForegroundService(i);
        } catch (RuntimeException e) {
            // أندرويد 12+ يمنع الخدمة من الخلفية إذا صلاحية المنبه الدقيق مسحوبة: الإشعار نفسه يشغّل الأذان
            notifyWithSound(ctx, prayer);
        }
    }

    public static void stop(Context ctx) {
        ctx.stopService(new Intent(ctx, AdhanService.class));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        int prayer = intent == null ? PrayerTimes.DHUHR : intent.getIntExtra(EXTRA_PRAYER, PrayerTimes.DHUHR);

        // الجهاز ممكن يرجع ينام بين المنبه وبداية الصوت، فنخليه صاحي لحد ما يخلص الأذان
        if (wakeLock == null) {
            wakeLock = ((PowerManager) getSystemService(POWER_SERVICE))
                    .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MosulAdhan:play");
            wakeLock.setReferenceCounted(false);
        }
        wakeLock.acquire(MAX_PLAY_MS);

        Notification n = buildNotification(prayer);
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else {
            startForeground(NOTIF_ID, n);
        }

        releasePlayer();
        currentPrayer = prayer;
        source = SOURCE_CUSTOM;
        Uri custom = new Prefs(this).soundFor(prayer);
        if (custom == null) playNextSource(); else startPlayer(custom);

        handler.removeCallbacks(stopper);
        handler.postDelayed(stopper, MAX_PLAY_MS);
        return START_NOT_STICKY;
    }

    private void startPlayer(Uri uri) {
        try {
            player = new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build());
            player.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
            if (source == SOURCE_BUNDLED) {
                AssetFileDescriptor fd = getResources().openRawResourceFd(bundledAdhan(this, currentPrayer));
                player.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
                fd.close();
            } else {
                player.setDataSource(this, uri);
            }
            player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override public void onCompletion(MediaPlayer mp) { stopSelf(); }
            });
            player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer mp, int what, int extra) {
                    playNextSource();
                    return true;
                }
            });
            player.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer mp) {
                    mp.start();
                    new Prefs(AdhanService.this).setLastPlayed(System.currentTimeMillis(), currentPrayer, source);
                }
            });
            player.prepareAsync();
        } catch (Exception e) {
            playNextSource(); // الملف انحذف أو ما نگدر نقراه
        }
    }

    /** ملف المستخدم، وبعده الأذان المدمج، وبعده نغمة المنبه. */
    private void playNextSource() {
        releasePlayer();
        source++;
        Uri ringtone = source == SOURCE_RINGTONE ? defaultSound() : null;
        if (source > SOURCE_RINGTONE || (source == SOURCE_RINGTONE && ringtone == null)) { stopSelf(); return; }
        startPlayer(ringtone);
    }

    /** الأذان المدمج بالتطبيق: res/raw/adhan_fajr للفجر (إذا موجود) و res/raw/adhan لباقي الصلوات. */
    private static int bundledAdhan(Context ctx, int prayer) {
        int id = 0;
        if (prayer == PrayerTimes.FAJR) id = ctx.getResources().getIdentifier("adhan_fajr", "raw", ctx.getPackageName());
        return id == 0 ? R.raw.adhan : id;
    }

    private static void notifyWithSound(Context ctx, int prayer) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(NOTIFICATION_SERVICE);
        // الاسم مو الرقم، لأن أرقام الموارد تتغير بين النسخ والقناة تحفظ الصوت للأبد
        Uri sound = Uri.parse("android.resource://" + ctx.getPackageName() + "/raw/adhan");
        NotificationChannel ch = new NotificationChannel(FALLBACK_CHANNEL_ID, "الأذان (احتياطي)",
                NotificationManager.IMPORTANCE_HIGH);
        ch.setSound(sound, new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
        nm.createNotificationChannel(ch);
        nm.notify(NOTIF_ID, new Notification.Builder(ctx, FALLBACK_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("حان الآن موعد أذان " + PrayerTimes.NAMES[prayer])
                .setContentText("افتح التطبيق وفعّل صلاحية المنبهات الدقيقة")
                .setCategory(Notification.CATEGORY_ALARM)
                .setContentIntent(PendingIntent.getActivity(ctx, 0,
                        new Intent(ctx, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .setAutoCancel(true)
                .build());
    }

    private Uri defaultSound() {
        // نغمة المنبه أعلى وأطول من نغمة الإشعار، فتنسمع أكيد إذا ما مختار صوت أذان
        Uri u = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (u == null) u = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
        if (u == null) u = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        return u;
    }

    private Notification buildNotification(int prayer) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "الأذان", NotificationManager.IMPORTANCE_HIGH);
        ch.setSound(null, null); // الصوت يشتغل من الخدمة نفسها
        ch.enableVibration(true);
        nm.createNotificationChannel(ch);

        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop = PendingIntent.getService(this, 1,
                new Intent(this, AdhanService.class).setAction(ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE);

        return new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("حان الآن موعد أذان " + PrayerTimes.NAMES[prayer])
                .setContentText("حسب توقيت مدينة الموصل")
                .setCategory(Notification.CATEGORY_ALARM)
                .setContentIntent(open)
                .setDeleteIntent(stop)
                .addAction(new Notification.Action.Builder(null, "إيقاف الأذان", stop).build())
                .setOngoing(true)
                .build();
    }

    private void releasePlayer() {
        if (player != null) {
            try { player.stop(); } catch (Exception ignored) { }
            player.release();
            player = null;
        }
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(stopper);
        releasePlayer();
        if (wakeLock != null) wakeLock.release();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
