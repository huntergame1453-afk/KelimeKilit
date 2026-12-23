package com.kelimekilit.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;

import java.util.Locale;

public class WordWidgetProvider extends AppWidgetProvider {

    public static final String ACTION_WIDGET_NEXT = "com.kelimekilit.app.WIDGET_NEXT";
    public static final String ACTION_WIDGET_LEARNED = "com.kelimekilit.app.WIDGET_LEARNED";

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        WordRepository repo = new WordRepository(context);
        WordEntry word = repo.getCurrentWord();
        for (int appWidgetId : appWidgetIds) {
            appWidgetManager.updateAppWidget(appWidgetId, buildRemoteViews(context, word, repo));
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (intent == null || intent.getAction() == null) return;
        String action = intent.getAction();
        if (ACTION_WIDGET_NEXT.equals(action) || ACTION_WIDGET_LEARNED.equals(action)) {
            WordRepository repo = new WordRepository(context);
            if (ACTION_WIDGET_LEARNED.equals(action)) {
                repo.markCurrentWordLearnedAndPickNext();
            } else {
                repo.pickNextWord();
            }
            updateAllWidgets(context);

            // Sync lock-screen wallpaper & foreground notification if service is active
            if (repo.isServiceEnabled()) {
                WordLockService.startWithAction(context, WordLockService.ACTION_APPLY_CURRENT);
            } else {
                Intent uiBroadcast = new Intent(WordLockService.ACTION_WORD_UPDATED);
                uiBroadcast.setPackage(context.getPackageName());
                context.sendBroadcast(uiBroadcast);
            }
        }
    }

    public static void updateAllWidgets(Context context) {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            ComponentName cn = new ComponentName(context, WordWidgetProvider.class);
            int[] ids = mgr.getAppWidgetIds(cn);
            if (ids == null || ids.length == 0) return;

            WordRepository repo = new WordRepository(context);
            WordEntry word = repo.getCurrentWord();
            RemoteViews views = buildRemoteViews(context, word, repo);
            for (int id : ids) {
                mgr.updateAppWidget(id, views);
            }
        } catch (Exception ignored) {
        }
    }

    private static RemoteViews buildRemoteViews(Context context, WordEntry word, WordRepository repo) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_word);

        String posUpper = word.pos.isEmpty() ? "" : word.pos.toUpperCase(new Locale("tr", "TR"));
        String badgeText = posUpper.isEmpty() ? word.level : (word.level + " • " + posUpper);
        views.setTextViewText(R.id.widget_badge, badgeText);
        views.setTextColor(R.id.widget_badge, WallpaperRenderer.getLevelAccent(word.level, 0xFF38BDF8));

        String counterText = repo.getSeenInActivePoolCount() + " / " + repo.getTotalPoolSize();
        views.setTextViewText(R.id.widget_counter, counterText);

        views.setTextViewText(R.id.widget_en, word.en);

        if (repo.isShowIpa() && !word.ipa.isEmpty()) {
            views.setViewVisibility(R.id.widget_ipa, View.VISIBLE);
            views.setTextViewText(R.id.widget_ipa, word.ipa);
        } else {
            views.setViewVisibility(R.id.widget_ipa, View.GONE);
        }

        views.setTextViewText(R.id.widget_tr, word.tr);

        if (repo.isShowExample() && !word.exEn.isEmpty()) {
            views.setViewVisibility(R.id.widget_ex, View.VISIBLE);
            String exLine = "“" + word.exEn + "”"
                    + (word.exTr.isEmpty() ? "" : " — " + word.exTr);
            views.setTextViewText(R.id.widget_ex, exLine);
        } else {
            views.setViewVisibility(R.id.widget_ex, View.GONE);
        }

        // Tap content area to open MainActivity
        Intent openIntent = new Intent(context, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPi = PendingIntent.getActivity(
                context, 30, openIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_content_area, openPi);

        // Next button
        Intent nextIntent = new Intent(context, WordWidgetProvider.class);
        nextIntent.setAction(ACTION_WIDGET_NEXT);
        PendingIntent nextPi = PendingIntent.getBroadcast(
                context, 31, nextIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_btn_next, nextPi);

        // Learned button
        Intent learnedIntent = new Intent(context, WordWidgetProvider.class);
        learnedIntent.setAction(ACTION_WIDGET_LEARNED);
        PendingIntent learnedPi = PendingIntent.getBroadcast(
                context, 32, learnedIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_btn_learned, learnedPi);

        return views;
    }
}
