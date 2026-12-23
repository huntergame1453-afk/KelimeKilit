package com.kelimekilit.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public class WordRepository {
    private static final String PREFS_NAME = "kelimekilit_prefs";
    private static final String KEY_SERVICE_ENABLED = "service_enabled";
    private static final String KEY_LEVEL_A1A2 = "level_a1a2";
    private static final String KEY_LEVEL_B1B2 = "level_b1b2";
    private static final String KEY_LEVEL_C1C2 = "level_c1c2";
    private static final String KEY_LEVEL_PHRASAL = "level_phrasal";
    private static final String KEY_LEVEL_BIZTECH = "level_biztech";
    private static final String KEY_LEVEL_CUSTOM = "level_custom";
    private static final String KEY_THEME_INDEX = "theme_index";
    private static final String KEY_SHOW_EXAMPLE = "show_example";
    private static final String KEY_SHOW_IPA = "show_ipa";
    private static final String KEY_VERTICAL_POS = "vertical_pos";
    private static final String KEY_TARGET_MODE = "target_mode";
    private static final String KEY_SHOW_WORD_NOTIF = "show_word_notif";
    private static final String KEY_FREQ_MODE = "frequency_mode";
    private static final String KEY_LAST_CHANGE_MS = "last_word_change_ms";
    private static final String KEY_SCREEN_OFF_COUNT = "screen_off_counter";
    private static final String KEY_CURRENT_WORD = "current_word_key";
    private static final String KEY_LEARNED_SET = "learned_keys";
    private static final String KEY_SEEN_SET = "seen_keys";
    private static final String KEY_FAVORITE_SET = "favorite_keys";
    private static final String KEY_RECENT_LIST = "recent_word_keys_json";
    private static final String KEY_CUSTOM_WORDS = "custom_words_json";
    private static final String KEY_TOTAL_SHOWN = "total_shown_count";

    // Daily streak & missions keys
    private static final String KEY_TODAY_DATE = "daily_date_str";
    private static final String KEY_TODAY_SEEN = "daily_seen_count";
    private static final String KEY_TODAY_TTS = "daily_tts_count";
    private static final String KEY_TODAY_QUIZ = "daily_quiz_count";
    private static final String KEY_STREAK_DAYS = "streak_days_count";
    private static final String KEY_LAST_ACTIVE_DATE = "last_active_date_str";
    private static final String KEY_TOTAL_QUIZZES = "total_quizzes_done";

    public static final int MISSION_GOAL_SEEN = 10;
    public static final int MISSION_GOAL_TTS = 3;
    public static final int MISSION_GOAL_QUIZ = 1;

    public static final int THEME_MIDNIGHT = 0;
    public static final int THEME_EMERALD = 1;
    public static final int THEME_DUSK = 2;
    public static final int THEME_PURE_BLACK = 3;
    public static final int THEME_OCEAN = 4;
    public static final int THEME_RANDOM = 5;

    public static final int POS_UPPER_MID = 0;
    public static final int POS_CENTER = 1;
    public static final int POS_LOWER_MID = 2;

    public static final int TARGET_LOCK_ONLY = 0;
    public static final int TARGET_LOCK_AND_HOME = 1;

    public static final int FREQ_EVERY_UNLOCK = 0;
    public static final int FREQ_MIN_1 = 1;
    public static final int FREQ_MIN_3 = 2;
    public static final int FREQ_MIN_5 = 3;
    public static final int FREQ_MIN_15 = 4;
    public static final int FREQ_EVERY_2ND = 5;
    public static final int FREQ_EVERY_3RD = 6;

    private static final long MIN_HARDWARE_DEBOUNCE_MS = 1200L;

    private static volatile List<WordEntry> cachedBuiltInWords;

    private final Context appContext;
    private final SharedPreferences prefs;
    private final Random random = new Random();

    public WordRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public List<WordEntry> getBuiltInWords() {
        if (cachedBuiltInWords != null) {
            return cachedBuiltInWords;
        }
        synchronized (WordRepository.class) {
            if (cachedBuiltInWords != null) {
                return cachedBuiltInWords;
            }
            List<WordEntry> list = new ArrayList<>();
            try (InputStream is = appContext.getAssets().open("words.json");
                 BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
                JSONArray arr = new JSONArray(sb.toString());
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject obj = arr.getJSONObject(i);
                    String en = obj.optString("en", "");
                    String tr = obj.optString("tr", "");
                    String ipa = obj.optString("ipa", "");
                    String pos = obj.optString("pos", "");
                    String level = obj.optString("level", "A1-A2");
                    String exEn = obj.optString("ex_en", "");
                    String exTr = obj.optString("ex_tr", "");
                    String key = "builtin_" + en.toLowerCase(Locale.ROOT);
                    list.add(new WordEntry(key, en, tr, ipa, pos, level, exEn, exTr, false));
                }
            } catch (Exception e) {
                list.add(new WordEntry(
                        "builtin_resilient",
                        "resilient",
                        "dayanıklı, dirençli",
                        "/rɪˈzɪl.jənt/",
                        "sıfat",
                        "C1-C2",
                        "Resilient learners keep improving every day.",
                        "Dirençli öğrenciler her gün gelişmeye devam eder.",
                        false));
            }
            cachedBuiltInWords = list;
            return cachedBuiltInWords;
        }
    }

    public synchronized List<WordEntry> getCustomWords() {
        List<WordEntry> list = new ArrayList<>();
        String raw = prefs.getString(KEY_CUSTOM_WORDS, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                String key = obj.optString("key", "custom_" + i);
                list.add(new WordEntry(
                        key,
                        obj.optString("en", ""),
                        obj.optString("tr", ""),
                        obj.optString("ipa", ""),
                        obj.optString("pos", "özel"),
                        "Özel",
                        obj.optString("ex_en", ""),
                        obj.optString("ex_tr", ""),
                        true));
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    public synchronized List<WordEntry> getAllWords() {
        List<WordEntry> all = new ArrayList<>(getBuiltInWords());
        all.addAll(getCustomWords());
        return all;
    }

    public synchronized void addCustomWord(String en, String tr, String exEn, String exTr) {
        String cleanEn = en.trim();
        String cleanTr = tr.trim();
        if (cleanEn.isEmpty() || cleanTr.isEmpty()) return;

        String raw = prefs.getString(KEY_CUSTOM_WORDS, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            JSONObject obj = new JSONObject();
            String key = "custom_" + System.currentTimeMillis() + "_" + cleanEn.toLowerCase(Locale.ROOT);
            obj.put("key", key);
            obj.put("en", cleanEn);
            obj.put("tr", cleanTr);
            obj.put("ipa", "");
            obj.put("pos", "özel");
            obj.put("ex_en", exEn != null ? exEn.trim() : "");
            obj.put("ex_tr", exTr != null ? exTr.trim() : "");
            arr.put(obj);
            prefs.edit()
                    .putString(KEY_CUSTOM_WORDS, arr.toString())
                    .putBoolean(KEY_LEVEL_CUSTOM, true)
                    .apply();
        } catch (Exception ignored) {
        }
    }

    public synchronized void deleteCustomWord(String targetKey) {
        String raw = prefs.getString(KEY_CUSTOM_WORDS, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            JSONArray updated = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                if (!targetKey.equals(obj.optString("key", ""))) {
                    updated.put(obj);
                }
            }
            Set<String> favs = getFavoriteKeys();
            favs.remove(targetKey);
            Set<String> learned = getLearnedKeys();
            learned.remove(targetKey);
            prefs.edit()
                    .putString(KEY_CUSTOM_WORDS, updated.toString())
                    .putStringSet(KEY_FAVORITE_SET, favs)
                    .putStringSet(KEY_LEARNED_SET, learned)
                    .apply();
        } catch (Exception ignored) {
        }
    }

    public synchronized List<WordEntry> getActivePool(boolean excludeLearned) {
        boolean a1 = isLevelA1A2Enabled();
        boolean b1 = isLevelB1B2Enabled();
        boolean c1 = isLevelC1C2Enabled();
        boolean phrasal = isLevelPhrasalEnabled();
        boolean biztech = isLevelBizTechEnabled();
        boolean custom = isLevelCustomEnabled();

        Set<String> learned = getLearnedKeys();
        List<WordEntry> result = new ArrayList<>();

        for (WordEntry w : getBuiltInWords()) {
            boolean match = ("A1-A2".equals(w.level) && a1)
                    || ("B1-B2".equals(w.level) && b1)
                    || ("C1-C2".equals(w.level) && c1)
                    || ("Phrasal".equals(w.level) && phrasal)
                    || ("İş & Tek".equals(w.level) && biztech);
            if (match && (!excludeLearned || !learned.contains(w.key))) {
                result.add(w);
            }
        }
        if (custom) {
            for (WordEntry w : getCustomWords()) {
                if (!excludeLearned || !learned.contains(w.key)) {
                    result.add(w);
                }
            }
        }

        if (result.isEmpty() && excludeLearned) {
            return getActivePool(false);
        }
        if (result.isEmpty()) {
            result.addAll(getBuiltInWords());
        }
        return result;
    }

    public synchronized WordEntry getCurrentWord() {
        String currentKey = prefs.getString(KEY_CURRENT_WORD, null);
        if (currentKey != null) {
            for (WordEntry w : getBuiltInWords()) {
                if (w.key.equals(currentKey)) return w;
            }
            for (WordEntry w : getCustomWords()) {
                if (w.key.equals(currentKey)) return w;
            }
        }
        return pickNextWord();
    }

    public synchronized void setCurrentWord(WordEntry word) {
        if (word == null) return;
        addRecentKey(word.key);
        prefs.edit()
                .putString(KEY_CURRENT_WORD, word.key)
                .putLong(KEY_LAST_CHANGE_MS, System.currentTimeMillis())
                .apply();
    }

    public synchronized WordEntry pickNextWord() {
        List<WordEntry> pool = getActivePool(true);
        Set<String> seen = new HashSet<>(getSeenKeys());
        String currentKey = prefs.getString(KEY_CURRENT_WORD, "");

        List<WordEntry> unseen = new ArrayList<>();
        for (WordEntry w : pool) {
            if (!seen.contains(w.key)) {
                unseen.add(w);
            }
        }

        if (unseen.isEmpty()) {
            seen.clear();
            for (WordEntry w : pool) {
                if (!w.key.equals(currentKey) || pool.size() == 1) {
                    unseen.add(w);
                }
            }
        }

        WordEntry chosen = unseen.get(random.nextInt(unseen.size()));
        seen.add(chosen.key);

        int totalShown = prefs.getInt(KEY_TOTAL_SHOWN, 0) + 1;
        prefs.edit()
                .putString(KEY_CURRENT_WORD, chosen.key)
                .putStringSet(KEY_SEEN_SET, seen)
                .putInt(KEY_TOTAL_SHOWN, totalShown)
                .putLong(KEY_LAST_CHANGE_MS, System.currentTimeMillis())
                .putInt(KEY_SCREEN_OFF_COUNT, 0)
                .apply();

        addRecentKey(chosen.key);
        recordDailySeen();
        return chosen;
    }

    public synchronized WordEntry markCurrentWordLearnedAndPickNext() {
        WordEntry cur = getCurrentWord();
        setLearned(cur.key, true);
        return pickNextWord();
    }

    public synchronized boolean isLearned(String key) {
        return getLearnedKeys().contains(key);
    }

    public synchronized void setLearned(String key, boolean learnedState) {
        Set<String> learned = getLearnedKeys();
        if (learnedState) {
            learned.add(key);
        } else {
            learned.remove(key);
        }
        prefs.edit().putStringSet(KEY_LEARNED_SET, learned).apply();
        if (learnedState) {
            touchDailyStreak();
        }
    }

    public synchronized boolean toggleLearned(String key) {
        boolean next = !isLearned(key);
        setLearned(key, next);
        return next;
    }

    public synchronized Set<String> getFavoriteKeys() {
        return new HashSet<>(prefs.getStringSet(KEY_FAVORITE_SET, new HashSet<String>()));
    }

    public synchronized boolean isFavorite(String key) {
        return getFavoriteKeys().contains(key);
    }

    public synchronized boolean toggleFavorite(String key) {
        Set<String> favs = getFavoriteKeys();
        boolean added;
        if (favs.contains(key)) {
            favs.remove(key);
            added = false;
        } else {
            favs.add(key);
            added = true;
        }
        prefs.edit().putStringSet(KEY_FAVORITE_SET, favs).apply();
        return added;
    }

    public synchronized int getFavoriteCount() {
        return getFavoriteKeys().size();
    }

    public synchronized List<WordEntry> getFavoriteWords() {
        Set<String> favs = getFavoriteKeys();
        List<WordEntry> out = new ArrayList<>();
        for (WordEntry w : getAllWords()) {
            if (favs.contains(w.key)) {
                out.add(w);
            }
        }
        return out;
    }

    private synchronized void addRecentKey(String key) {
        try {
            JSONArray oldArr = new JSONArray(prefs.getString(KEY_RECENT_LIST, "[]"));
            JSONArray newArr = new JSONArray();
            newArr.put(key);
            for (int i = 0; i < oldArr.length() && newArr.length() < 30; i++) {
                String k = oldArr.optString(i, "");
                if (!k.isEmpty() && !k.equals(key)) {
                    newArr.put(k);
                }
            }
            prefs.edit().putString(KEY_RECENT_LIST, newArr.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    public synchronized List<WordEntry> getRecentWords() {
        List<WordEntry> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_RECENT_LIST, "[]"));
            if (arr.length() == 0) return out;
            Map<String, WordEntry> byKey = new HashMap<>();
            for (WordEntry w : getAllWords()) {
                byKey.put(w.key, w);
            }
            for (int i = 0; i < arr.length(); i++) {
                WordEntry w = byKey.get(arr.optString(i, ""));
                if (w != null) out.add(w);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    // --- Daily Streak & Missions ---

    private String formatDate(Date date) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(date);
    }

    private String getTodayStr() {
        return formatDate(new Date());
    }

    private String getYesterdayStr() {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, -1);
        return formatDate(cal.getTime());
    }

    private synchronized void ensureTodayInitialized() {
        String today = getTodayStr();
        String saved = prefs.getString(KEY_TODAY_DATE, "");
        if (!today.equals(saved)) {
            prefs.edit()
                    .putString(KEY_TODAY_DATE, today)
                    .putInt(KEY_TODAY_SEEN, 0)
                    .putInt(KEY_TODAY_TTS, 0)
                    .putInt(KEY_TODAY_QUIZ, 0)
                    .apply();
        }
    }

    private synchronized void touchDailyStreak() {
        String today = getTodayStr();
        String lastActive = prefs.getString(KEY_LAST_ACTIVE_DATE, "");
        if (today.equals(lastActive)) {
            return;
        }
        int currentStreak = prefs.getInt(KEY_STREAK_DAYS, 0);
        int nextStreak = getYesterdayStr().equals(lastActive) ? (currentStreak + 1) : 1;
        prefs.edit()
                .putString(KEY_LAST_ACTIVE_DATE, today)
                .putInt(KEY_STREAK_DAYS, nextStreak)
                .apply();
    }

    public synchronized void recordDailySeen() {
        ensureTodayInitialized();
        int next = prefs.getInt(KEY_TODAY_SEEN, 0) + 1;
        prefs.edit().putInt(KEY_TODAY_SEEN, next).apply();
        touchDailyStreak();
    }

    public synchronized void recordTtsPlayed() {
        ensureTodayInitialized();
        int next = prefs.getInt(KEY_TODAY_TTS, 0) + 1;
        prefs.edit().putInt(KEY_TODAY_TTS, next).apply();
        touchDailyStreak();
    }

    public synchronized void recordQuizCompleted() {
        ensureTodayInitialized();
        int nextToday = prefs.getInt(KEY_TODAY_QUIZ, 0) + 1;
        int nextTotal = prefs.getInt(KEY_TOTAL_QUIZZES, 0) + 1;
        prefs.edit()
                .putInt(KEY_TODAY_QUIZ, nextToday)
                .putInt(KEY_TOTAL_QUIZZES, nextTotal)
                .apply();
        touchDailyStreak();
    }

    public synchronized int getTodaySeenCount() {
        ensureTodayInitialized();
        return prefs.getInt(KEY_TODAY_SEEN, 0);
    }

    public synchronized int getTodayTtsCount() {
        ensureTodayInitialized();
        return prefs.getInt(KEY_TODAY_TTS, 0);
    }

    public synchronized int getTodayQuizCount() {
        ensureTodayInitialized();
        return prefs.getInt(KEY_TODAY_QUIZ, 0);
    }

    public synchronized int getStreakDays() {
        String lastActive = prefs.getString(KEY_LAST_ACTIVE_DATE, "");
        if (lastActive.isEmpty()) return 0;
        if (getTodayStr().equals(lastActive) || getYesterdayStr().equals(lastActive)) {
            return prefs.getInt(KEY_STREAK_DAYS, 0);
        }
        return 0;
    }

    public synchronized int getCompletedMissionsCount() {
        int done = 0;
        if (getTodaySeenCount() >= MISSION_GOAL_SEEN) done++;
        if (getTodayTtsCount() >= MISSION_GOAL_TTS) done++;
        if (getTodayQuizCount() >= MISSION_GOAL_QUIZ) done++;
        return done;
    }

    public synchronized int[] getCategoryProgress(String level) {
        Set<String> learned = getLearnedKeys();
        int total = 0;
        int mastered = 0;
        List<WordEntry> source = "Özel".equals(level) ? getCustomWords() : getBuiltInWords();
        for (WordEntry w : source) {
            if (level.equals(w.level)) {
                total++;
                if (learned.contains(w.key)) mastered++;
            }
        }
        return new int[]{mastered, total};
    }

    /**
     * Evaluates whether an ACTION_SCREEN_OFF event should rotate the word,
     * honoring the user's configured cooldown duration or unlock-count interval.
     */
    public synchronized boolean shouldChangeOnScreenOff(long nowMs) {
        long lastChange = prefs.getLong(KEY_LAST_CHANGE_MS, 0L);
        long elapsed = nowMs - lastChange;
        if (elapsed >= 0 && elapsed < MIN_HARDWARE_DEBOUNCE_MS) {
            return false;
        }

        int mode = getFrequencyMode();
        switch (mode) {
            case FREQ_MIN_1:
                return elapsed < 0 || elapsed >= 60_000L;
            case FREQ_MIN_3:
                return elapsed < 0 || elapsed >= 180_000L;
            case FREQ_MIN_5:
                return elapsed < 0 || elapsed >= 300_000L;
            case FREQ_MIN_15:
                return elapsed < 0 || elapsed >= 900_000L;
            case FREQ_EVERY_2ND: {
                int count = prefs.getInt(KEY_SCREEN_OFF_COUNT, 0) + 1;
                if (count >= 2) {
                    prefs.edit().putInt(KEY_SCREEN_OFF_COUNT, 0).apply();
                    return true;
                }
                prefs.edit().putInt(KEY_SCREEN_OFF_COUNT, count).apply();
                return false;
            }
            case FREQ_EVERY_3RD: {
                int count = prefs.getInt(KEY_SCREEN_OFF_COUNT, 0) + 1;
                if (count >= 3) {
                    prefs.edit().putInt(KEY_SCREEN_OFF_COUNT, 0).apply();
                    return true;
                }
                prefs.edit().putInt(KEY_SCREEN_OFF_COUNT, count).apply();
                return false;
            }
            case FREQ_EVERY_UNLOCK:
            default:
                return true;
        }
    }

    public synchronized void resetProgress() {
        prefs.edit()
                .remove(KEY_LEARNED_SET)
                .remove(KEY_SEEN_SET)
                .remove(KEY_RECENT_LIST)
                .putInt(KEY_TOTAL_SHOWN, 0)
                .putInt(KEY_SCREEN_OFF_COUNT, 0)
                .putInt(KEY_TODAY_SEEN, 0)
                .putInt(KEY_TODAY_TTS, 0)
                .putInt(KEY_TODAY_QUIZ, 0)
                .apply();
    }

    public Set<String> getLearnedKeys() {
        return new HashSet<>(prefs.getStringSet(KEY_LEARNED_SET, new HashSet<String>()));
    }

    public Set<String> getSeenKeys() {
        return new HashSet<>(prefs.getStringSet(KEY_SEEN_SET, new HashSet<String>()));
    }

    public int getTotalShownCount() {
        return prefs.getInt(KEY_TOTAL_SHOWN, 0);
    }

    public int getLearnedCount() {
        return getLearnedKeys().size();
    }

    public int getActivePoolSize() {
        return getActivePool(true).size();
    }

    public int getTotalPoolSize() {
        return getActivePool(false).size();
    }

    public int getSeenInActivePoolCount() {
        Set<String> seen = getSeenKeys();
        int count = 0;
        for (WordEntry w : getActivePool(false)) {
            if (seen.contains(w.key)) count++;
        }
        return Math.max(1, count);
    }

    public boolean isServiceEnabled() {
        return prefs.getBoolean(KEY_SERVICE_ENABLED, false);
    }

    public void setServiceEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_SERVICE_ENABLED, enabled).apply();
    }

    public boolean isLevelA1A2Enabled() {
        return prefs.getBoolean(KEY_LEVEL_A1A2, true);
    }

    public void setLevelA1A2Enabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_LEVEL_A1A2, enabled).apply();
    }

    public boolean isLevelB1B2Enabled() {
        return prefs.getBoolean(KEY_LEVEL_B1B2, true);
    }

    public void setLevelB1B2Enabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_LEVEL_B1B2, enabled).apply();
    }

    public boolean isLevelC1C2Enabled() {
        return prefs.getBoolean(KEY_LEVEL_C1C2, true);
    }

    public void setLevelC1C2Enabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_LEVEL_C1C2, enabled).apply();
    }

    public boolean isLevelPhrasalEnabled() {
        return prefs.getBoolean(KEY_LEVEL_PHRASAL, true);
    }

    public void setLevelPhrasalEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_LEVEL_PHRASAL, enabled).apply();
    }

    public boolean isLevelBizTechEnabled() {
        return prefs.getBoolean(KEY_LEVEL_BIZTECH, true);
    }

    public void setLevelBizTechEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_LEVEL_BIZTECH, enabled).apply();
    }

    public boolean isLevelCustomEnabled() {
        return prefs.getBoolean(KEY_LEVEL_CUSTOM, true);
    }

    public void setLevelCustomEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_LEVEL_CUSTOM, enabled).apply();
    }

    public int getThemeIndex() {
        return prefs.getInt(KEY_THEME_INDEX, THEME_MIDNIGHT);
    }

    public void setThemeIndex(int index) {
        prefs.edit().putInt(KEY_THEME_INDEX, index).apply();
    }

    public boolean isShowExample() {
        return prefs.getBoolean(KEY_SHOW_EXAMPLE, true);
    }

    public void setShowExample(boolean show) {
        prefs.edit().putBoolean(KEY_SHOW_EXAMPLE, show).apply();
    }

    public boolean isShowIpa() {
        return prefs.getBoolean(KEY_SHOW_IPA, true);
    }

    public void setShowIpa(boolean show) {
        prefs.edit().putBoolean(KEY_SHOW_IPA, show).apply();
    }

    public int getVerticalPosition() {
        return prefs.getInt(KEY_VERTICAL_POS, POS_CENTER);
    }

    public void setVerticalPosition(int pos) {
        prefs.edit().putInt(KEY_VERTICAL_POS, pos).apply();
    }

    public int getTargetMode() {
        return prefs.getInt(KEY_TARGET_MODE, TARGET_LOCK_ONLY);
    }

    public void setTargetMode(int mode) {
        prefs.edit().putInt(KEY_TARGET_MODE, mode).apply();
    }

    public boolean isShowWordInNotification() {
        return prefs.getBoolean(KEY_SHOW_WORD_NOTIF, true);
    }

    public void setShowWordInNotification(boolean show) {
        prefs.edit().putBoolean(KEY_SHOW_WORD_NOTIF, show).apply();
    }

    public int getFrequencyMode() {
        return prefs.getInt(KEY_FREQ_MODE, FREQ_EVERY_UNLOCK);
    }

    public void setFrequencyMode(int mode) {
        prefs.edit()
                .putInt(KEY_FREQ_MODE, mode)
                .putInt(KEY_SCREEN_OFF_COUNT, 0)
                .apply();
    }
}
