package com.kelimekilit.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class WordLockService extends Service {
    public static final String ACTION_START = "com.kelimekilit.app.ACTION_START";
    public static final String ACTION_STOP = "com.kelimekilit.app.ACTION_STOP";
    public static final String ACTION_NEXT_WORD = "com.kelimekilit.app.ACTION_NEXT_WORD";
    public static final String ACTION_APPLY_CURRENT = "com.kelimekilit.app.ACTION_APPLY_CURRENT";
    public static final String ACTION_MARK_LEARNED = "com.kelimekilit.app.ACTION_MARK_LEARNED";
    public static final String ACTION_SPEAK_CURRENT = "com.kelimekilit.app.ACTION_SPEAK_CURRENT";
    public static final String ACTION_WORD_UPDATED = "com.kelimekilit.app.ACTION_WORD_UPDATED";

    private static final String CHANNEL_ID = "kelimekilit_service_channel";
    private static final int NOTIFICATION_ID = 1042;

    private WordRepository repo;
    private SpeechHelper speech;
    private ExecutorService executor;
    private BroadcastReceiver screenReceiver;
    private boolean receiverRegistered = false;

    @Override
    public void onCreate() {
        super.onCreate();
        repo = new WordRepository(this);
        executor = Executors.newSingleThreadExecutor();
        createNotificationChannel();
        registerScreenReceiver();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : ACTION_START;

        if (ACTION_STOP.equals(action)) {
            repo.setServiceEnabled(false);
            stopForegroundCompat();
            stopSelf();
            notifyUiAndWidgets();
            return START_NOT_STICKY;
        }

        WordEntry current = repo.getCurrentWord();
        startForegroundCompat(buildNotification(current));

        if (ACTION_SPEAK_CURRENT.equals(action)) {
            if (speech == null) {
                speech = new SpeechHelper(this);
            }
            speech.speak(current.en);
            repo.recordTtsPlayed();
            notifyUiAndWidgets();
        } else if (ACTION_NEXT_WORD.equals(action)) {
            scheduleUpdate(true, false);
        } else if (ACTION_MARK_LEARNED.equals(action)) {
            scheduleUpdate(true, true);
        } else if (ACTION_APPLY_CURRENT.equals(action)) {
            scheduleUpdate(false, false);
        } else {
            repo.setServiceEnabled(true);
            if (!receiverRegistered) {
                registerScreenReceiver();
            }
            if (intent != null && ACTION_START.equals(action)) {
                scheduleUpdate(false, false);
            }
        }

        return START_STICKY;
    }

    private void registerScreenReceiver() {
        if (receiverRegistered) return;
        screenReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (intent == null) return;
                if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                    if (!repo.shouldChangeOnScreenOff(System.currentTimeMillis())) {
                        return;
                    }
                    scheduleUpdate(true, false);
                }
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(screenReceiver, filter);
        }
        receiverRegistered = true;
    }

    private void scheduleUpdate(final boolean pickNext, final boolean markLearned) {
        executor.execute(new Runnable() {
            @Override
            public void run() {
                WordEntry word;
                if (markLearned) {
                    word = repo.markCurrentWordLearnedAndPickNext();
                } else if (pickNext) {
                    word = repo.pickNextWord();
                } else {
                    word = repo.getCurrentWord();
                }

                WallpaperRenderer.applyWallpaper(WordLockService.this, word, repo);
                updateNotification(word);
                notifyUiAndWidgets();
            }
        });
    }

    private void notifyUiAndWidgets() {
        WordWidgetProvider.updateAllWidgets(this);
        Intent broadcast = new Intent(ACTION_WORD_UPDATED);
        broadcast.setPackage(getPackageName());
        sendBroadcast(broadcast);
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "KelimeKilit Kilit Ekranı Servisi",
                    NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Ekran her kapandığında kilit ekranına yeni İngilizce kelime hazırlar.");
            channel.setShowBadge(false);
            channel.enableLights(false);
            channel.enableVibration(false);
            channel.setSound(null, null);
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.createNotificationChannel(channel);
            }
        }
    }

    private Notification buildNotification(WordEntry word) {
        Intent openIntent = new Intent(this, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPending = PendingIntent.getActivity(
                this, 0, openIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent speakIntent = new Intent(this, WordLockService.class);
        speakIntent.setAction(ACTION_SPEAK_CURRENT);
        PendingIntent speakPending = PendingIntent.getService(
                this, 3, speakIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent nextIntent = new Intent(this, WordLockService.class);
        nextIntent.setAction(ACTION_NEXT_WORD);
        PendingIntent nextPending = PendingIntent.getService(
                this, 1, nextIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent learnedIntent = new Intent(this, WordLockService.class);
        learnedIntent.setAction(ACTION_MARK_LEARNED);
        PendingIntent learnedPending = PendingIntent.getService(
                this, 2, learnedIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);

        boolean showWord = repo.isShowWordInNotification();
        String title = showWord
                ? (word.en + "  —  " + word.tr)
                : "KelimeKilit aktif";
        String body = showWord
                ? ("[" + word.level + "] " + (word.exEn.isEmpty() ? "Her kilit açışta yeni kelime hazır." : word.exEn))
                : "Kilit ekranı kelime servisi arka planda çalışıyor.";

        builder.setSmallIcon(R.drawable.ic_stat_word)
                .setContentTitle(title)
                .setContentText(body)
                .setContentIntent(openPending)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .addAction(new Notification.Action.Builder(null, "🔊 Dinle", speakPending).build())
                .addAction(new Notification.Action.Builder(null, "Sonraki", nextPending).build())
                .addAction(new Notification.Action.Builder(null, "Öğrendim", learnedPending).build());

        if (showWord && !word.exEn.isEmpty()) {
            String bigText = word.tr + "\n“" + word.exEn + "”"
                    + (word.exTr.isEmpty() ? "" : "\n" + word.exTr);
            builder.setStyle(new Notification.BigTextStyle().bigText(bigText));
        }

        return builder.build();
    }

    private void updateNotification(WordEntry word) {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.notify(NOTIFICATION_ID, buildNotification(word));
            }
        } catch (Exception ignored) {
        }
    }

    private void startForegroundCompat(Notification notification) {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private void stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= 24) {
            stopForeground(Service.STOP_FOREGROUND_REMOVE);
        } else {
            stopForeground(true);
        }
    }

    @Override
    public void onDestroy() {
        if (receiverRegistered && screenReceiver != null) {
            try {
                unregisterReceiver(screenReceiver);
            } catch (Exception ignored) {
            }
            receiverRegistered = false;
        }
        if (speech != null) {
            speech.shutdown();
            speech = null;
        }
        if (executor != null) {
            executor.shutdownNow();
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    public static void startWithAction(Context context, String action) {
        Intent intent = new Intent(context, WordLockService.class);
        intent.setAction(action);
        if (ACTION_STOP.equals(action)) {
            context.startService(intent);
        } else if (Build.VERSION.SDK_INT >= 26) {
            context.startForegroundService(intent);
        } else {
            context.startService(intent);
        }
    }
}
