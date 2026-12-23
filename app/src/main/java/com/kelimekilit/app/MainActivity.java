package com.kelimekilit.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final int REQ_NOTIF_PERM = 201;

    private static final int TAB_HOME = 0;
    private static final int TAB_WORDS = 1;
    private static final int TAB_QUIZ = 2;
    private static final int TAB_SETTINGS = 3;

    private static final int QUIZ_MODE_ACTIVE = 0;
    private static final int QUIZ_MODE_RECENT = 1;
    private static final int QUIZ_MODE_FAVORITES = 2;
    private static final int QUIZ_LENGTH = 5;

    private static final int COLOR_BG = 0xFF0B1020;
    private static final int COLOR_NAV_BG = 0xFF0F172A;
    private static final int COLOR_CARD = 0xFF131C31;
    private static final int COLOR_CARD_INNER = 0xFF1A2540;
    private static final int COLOR_CARD_STROKE = 0xFF22304F;
    private static final int COLOR_ACCENT = 0xFF38BDF8;
    private static final int COLOR_SUCCESS = 0xFF34D399;
    private static final int COLOR_WARN = 0xFFFBBF24;
    private static final int COLOR_ERROR = 0xFFF87171;
    private static final int COLOR_TEXT = 0xFFF8FAFC;
    private static final int COLOR_MUTED = 0xFF94A3B8;

    private WordRepository repo;
    private SpeechHelper speech;
    private ExecutorService uiExecutor;
    private final Random random = new Random();

    // Navigation & Tab Containers
    private int currentTab = TAB_HOME;
    private View[] tabViews = new View[4];
    private LinearLayout[] navButtons = new LinearLayout[4];
    private TextView[] navIcons = new TextView[4];
    private TextView[] navLabels = new TextView[4];

    // Home Tab Views
    private TextView statusPill;
    private TextView streakPill;
    private TextView missionHeaderBadge;
    private LinearLayout missionListContainer;
    private ImageView previewImage;
    private Button btnHomeFav;
    private Switch serviceSwitch;
    private boolean updatingControls = false;

    // Words Explorer Tab Views
    private EditText searchInput;
    private LinearLayout filterChipRow;
    private TextView explorerCountText;
    private ListView wordsListView;
    private WordListAdapter wordsAdapter;
    private String selectedExplorerFilter = "ALL";
    private String currentSearchQuery = "";
    private List<WordEntry> filteredWords = new ArrayList<>();

    // Quiz Tab Views
    private int quizMode = QUIZ_MODE_ACTIVE;
    private LinearLayout quizModeRow;
    private LinearLayout quizContentContainer;
    private List<WordEntry> quizQuestions = new ArrayList<>();
    private int quizIndex = 0;
    private int quizScore = 0;
    private boolean quizAnswered = false;
    private List<String> currentOptions = new ArrayList<>();
    private int correctOptionIndex = 0;

    // Settings Tab Views
    private TextView statsSummary;
    private CheckBox cbA1, cbB1, cbC1, cbPhrasal, cbBizTech, cbCustom;
    private LinearLayout categoryProgressContainer;

    private final BroadcastReceiver wordUpdatedReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refreshAllVisibleData();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        repo = new WordRepository(this);
        speech = new SpeechHelper(this);
        uiExecutor = Executors.newSingleThreadExecutor();
        buildRootUi();
        switchTab(TAB_HOME);
        refreshAllVisibleData();
    }

    @Override
    protected void onResume() {
        super.onResume();
        IntentFilter filter = new IntentFilter(WordLockService.ACTION_WORD_UPDATED);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(wordUpdatedReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(wordUpdatedReceiver, filter);
        }
        refreshAllVisibleData();
    }

    @Override
    protected void onPause() {
        try {
            unregisterReceiver(wordUpdatedReceiver);
        } catch (Exception ignored) {
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (speech != null) {
            speech.shutdown();
        }
        if (uiExecutor != null) {
            uiExecutor.shutdownNow();
        }
        super.onDestroy();
    }

    private void buildRootUi() {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(COLOR_BG);

        FrameLayout contentFrame = new FrameLayout(this);
        outer.addView(contentFrame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        tabViews[TAB_HOME] = buildHomeTab();
        tabViews[TAB_WORDS] = buildWordsTab();
        tabViews[TAB_QUIZ] = buildQuizTab();
        tabViews[TAB_SETTINGS] = buildSettingsTab();

        for (View v : tabViews) {
            contentFrame.addView(v, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        // Top hairline divider above bottom navigation
        View navDivider = new View(this);
        navDivider.setBackgroundColor(COLOR_CARD_STROKE);
        outer.addView(navDivider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        // Bottom Navigation Bar (4 tabs)
        LinearLayout bottomNav = new LinearLayout(this);
        bottomNav.setOrientation(LinearLayout.HORIZONTAL);
        bottomNav.setBackgroundColor(COLOR_NAV_BG);
        bottomNav.setPadding(dp(6), dp(6), dp(6), dp(8));

        String[] icons = new String[]{"🏠", "📚", "🎯", "⚙️"};
        String[] labels = new String[]{"Ana Sayfa", "Kelimeler", "Test", "Ayarlar"};

        for (int i = 0; i < 4; i++) {
            final int tabIdx = i;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(4), dp(6), dp(4), dp(6));

            TextView iconTv = new TextView(this);
            iconTv.setText(icons[i]);
            iconTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            iconTv.setGravity(Gravity.CENTER);
            item.addView(iconTv);

            TextView labelTv = new TextView(this);
            labelTv.setText(labels[i]);
            labelTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            labelTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            labelTv.setGravity(Gravity.CENTER);
            item.addView(labelTv);

            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    switchTab(tabIdx);
                }
            });

            navButtons[i] = item;
            navIcons[i] = iconTv;
            navLabels[i] = labelTv;
            bottomNav.addView(item, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }

        outer.addView(bottomNav, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(outer);
    }

    private void switchTab(int index) {
        currentTab = index;
        for (int i = 0; i < 4; i++) {
            tabViews[i].setVisibility(i == index ? View.VISIBLE : View.GONE);
            boolean active = (i == index);
            navLabels[i].setTextColor(active ? COLOR_ACCENT : COLOR_MUTED);
            if (active) {
                GradientDrawable pill = new GradientDrawable();
                pill.setColor(0x2238BDF8);
                pill.setCornerRadius(dp(14));
                navButtons[i].setBackground(pill);
            } else {
                navButtons[i].setBackground(null);
            }
        }
        if (index == TAB_WORDS) {
            refreshExplorerList();
        } else if (index == TAB_QUIZ) {
            if (quizQuestions.isEmpty()) {
                startNewQuiz();
            } else {
                renderQuizState();
            }
        } else if (index == TAB_SETTINGS) {
            refreshSettingsTab();
        } else {
            refreshHomeTab();
        }
    }

    // ==================== TAB 0: HOME ====================

    private View buildHomeTab() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(20), dp(16), dp(24));
        scroll.addView(root);

        // Header Row
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(header, lpMatchWrap(0, 0, 0, dp(14)));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        header.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = new TextView(this);
        title.setText("KelimeKilit");
        title.setTextColor(COLOR_TEXT);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 25);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        titleCol.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Kilit ekranı, sesli telaffuz & mini test • v3.0");
        subtitle.setTextColor(COLOR_MUTED);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        titleCol.addView(subtitle);

        streakPill = new TextView(this);
        streakPill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        streakPill.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        streakPill.setPadding(dp(10), dp(5), dp(10), dp(5));
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        spLp.setMargins(0, 0, dp(6), 0);
        header.addView(streakPill, spLp);

        statusPill = new TextView(this);
        statusPill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        statusPill.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        statusPill.setPadding(dp(10), dp(5), dp(10), dp(5));
        header.addView(statusPill);

        // Daily Missions Card
        LinearLayout missionCard = createCard();
        root.addView(missionCard, lpMatchWrap(0, 0, 0, dp(12)));

        LinearLayout mHead = new LinearLayout(this);
        mHead.setOrientation(LinearLayout.HORIZONTAL);
        mHead.setGravity(Gravity.CENTER_VERTICAL);
        missionCard.addView(mHead, lpMatchWrap(0, 0, 0, dp(8)));

        TextView mTitle = createSectionTitle("Günlük Görevler");
        mHead.addView(mTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        missionHeaderBadge = new TextView(this);
        missionHeaderBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        missionHeaderBadge.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        missionHeaderBadge.setPadding(dp(10), dp(3), dp(10), dp(3));
        mHead.addView(missionHeaderBadge);

        missionListContainer = new LinearLayout(this);
        missionListContainer.setOrientation(LinearLayout.VERTICAL);
        missionCard.addView(missionListContainer);

        // Live Lock Screen Preview Card
        LinearLayout previewCard = createCard();
        previewCard.setGravity(Gravity.CENTER_HORIZONTAL);
        root.addView(previewCard, lpMatchWrap(0, 0, 0, dp(12)));

        TextView previewLabel = createSectionTitle("Canlı Kilit Ekranı Önizlemesi");
        previewCard.addView(previewLabel, lpMatchWrap(0, 0, 0, dp(10)));

        LinearLayout phoneFrame = new LinearLayout(this);
        phoneFrame.setOrientation(LinearLayout.VERTICAL);
        phoneFrame.setPadding(dp(5), dp(5), dp(5), dp(5));
        GradientDrawable frameBg = new GradientDrawable();
        frameBg.setColor(0xFF050811);
        frameBg.setCornerRadius(dp(24));
        frameBg.setStroke(dp(2), 0xFF334155);
        phoneFrame.setBackground(frameBg);

        previewImage = new ImageView(this);
        previewImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        previewImage.setAdjustViewBounds(true);
        phoneFrame.addView(previewImage, new LinearLayout.LayoutParams(dp(196), dp(392)));

        LinearLayout.LayoutParams frameLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        frameLp.gravity = Gravity.CENTER_HORIZONTAL;
        previewCard.addView(phoneFrame, frameLp);

        // Action Row 1: TTS Speak + Favorite
        LinearLayout mediaRow = new LinearLayout(this);
        mediaRow.setOrientation(LinearLayout.HORIZONTAL);
        previewCard.addView(mediaRow, lpMatchWrap(0, dp(12), 0, dp(8)));

        Button btnSpeak = createStyledButton("🔊 Telaffuz Dinle", 0xFF1E293B, COLOR_ACCENT);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, dp(42), 1f);
        sLp.setMargins(0, 0, dp(5), 0);
        btnSpeak.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                speakWord(repo.getCurrentWord());
            }
        });
        mediaRow.addView(btnSpeak, sLp);

        btnHomeFav = createStyledButton("☆ Favorile", 0xFF1E293B, COLOR_WARN);
        LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(0, dp(42), 1f);
        fLp.setMargins(dp(5), 0, 0, 0);
        btnHomeFav.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                WordEntry cur = repo.getCurrentWord();
                boolean added = repo.toggleFavorite(cur.key);
                updateHomeFavButton();
                Toast.makeText(MainActivity.this,
                        added ? "Favorilere eklendi ⭐" : "Favorilerden çıkarıldı",
                        Toast.LENGTH_SHORT).show();
            }
        });
        mediaRow.addView(btnHomeFav, fLp);

        // Action Row 2: Next + Learned
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        previewCard.addView(btnRow, lpMatchWrap(0, 0, 0, 0));

        Button btnNext = createStyledButton("Sonraki Kelime ↻", COLOR_ACCENT, 0xFF061220);
        LinearLayout.LayoutParams b1Lp = new LinearLayout.LayoutParams(0, dp(44), 1f);
        b1Lp.setMargins(0, 0, dp(5), 0);
        btnNext.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                triggerWordChange(true, false);
            }
        });
        btnRow.addView(btnNext, b1Lp);

        Button btnLearned = createStyledButton("Öğrendim ✓", 0xFF1E293B, COLOR_SUCCESS);
        LinearLayout.LayoutParams b2Lp = new LinearLayout.LayoutParams(0, dp(44), 1f);
        b2Lp.setMargins(dp(5), 0, 0, 0);
        btnLearned.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                triggerWordChange(true, true);
                Toast.makeText(MainActivity.this, "Kelime öğrenildi olarak işaretlendi!", Toast.LENGTH_SHORT).show();
            }
        });
        btnRow.addView(btnLearned, b2Lp);

        // Quick Automation Switch Card
        LinearLayout controlCard = createCard();
        root.addView(controlCard, lpMatchWrap(0, 0, 0, dp(4)));

        LinearLayout switchRow = new LinearLayout(this);
        switchRow.setOrientation(LinearLayout.HORIZONTAL);
        switchRow.setGravity(Gravity.CENTER_VERTICAL);
        controlCard.addView(switchRow);

        LinearLayout swTextCol = new LinearLayout(this);
        swTextCol.setOrientation(LinearLayout.VERTICAL);
        switchRow.addView(swTextCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView swTitle = new TextView(this);
        swTitle.setText("Otomatik Kilit Ekranı");
        swTitle.setTextColor(COLOR_TEXT);
        swTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        swTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        swTextCol.addView(swTitle);

        TextView swDesc = new TextView(this);
        swDesc.setText("Ekran kapandığında yeni kelime duvar kağıdı hazırlanır.");
        swDesc.setTextColor(COLOR_MUTED);
        swDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        swTextCol.addView(swDesc);

        serviceSwitch = new Switch(this);
        serviceSwitch.setChecked(repo.isServiceEnabled());
        serviceSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (updatingControls) return;
                if (isChecked) {
                    enableAutomation();
                } else {
                    repo.setServiceEnabled(false);
                    WordLockService.startWithAction(MainActivity.this, WordLockService.ACTION_STOP);
                    updateStatusAndStreakBadges();
                    Toast.makeText(MainActivity.this, "Otomatik güncelleme durduruldu.", Toast.LENGTH_SHORT).show();
                }
            }
        });
        switchRow.addView(serviceSwitch);

        return scroll;
    }

    private void refreshHomeTab() {
        updatingControls = true;
        serviceSwitch.setChecked(repo.isServiceEnabled());
        updatingControls = false;
        updateStatusAndStreakBadges();
        renderDailyMissions();
        updateHomeFavButton();
        refreshPreviewOnly();
    }

    private void updateStatusAndStreakBadges() {
        boolean active = repo.isServiceEnabled();
        statusPill.setText(active ? "● AKTİF" : "○ KAPALI");
        statusPill.setTextColor(active ? COLOR_SUCCESS : COLOR_MUTED);
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(active ? 0x2234D399 : 0x2294A3B8);
        pill.setCornerRadius(dp(18));
        pill.setStroke(dp(1), active ? 0x8834D399 : 0x5594A3B8);
        statusPill.setBackground(pill);

        int streak = repo.getStreakDays();
        streakPill.setText("🔥 " + streak + " gün");
        streakPill.setTextColor(streak > 0 ? COLOR_WARN : COLOR_MUTED);
        GradientDrawable sPill = new GradientDrawable();
        sPill.setColor(streak > 0 ? 0x22FBBF24 : 0x2294A3B8);
        sPill.setCornerRadius(dp(18));
        sPill.setStroke(dp(1), streak > 0 ? 0x77FBBF24 : 0x4494A3B8);
        streakPill.setBackground(sPill);
    }

    private void renderDailyMissions() {
        int seen = repo.getTodaySeenCount();
        int tts = repo.getTodayTtsCount();
        int quiz = repo.getTodayQuizCount();
        int done = repo.getCompletedMissionsCount();

        missionHeaderBadge.setText(done == 3 ? "✓ 3/3 Tamam!" : (done + " / 3 görev"));
        missionHeaderBadge.setTextColor(done == 3 ? COLOR_SUCCESS : COLOR_ACCENT);
        GradientDrawable b = new GradientDrawable();
        b.setColor(done == 3 ? 0x2434D399 : 0x2438BDF8);
        b.setCornerRadius(dp(12));
        missionHeaderBadge.setBackground(b);

        missionListContainer.removeAllViews();
        missionListContainer.addView(createMissionRow(
                "👀 10 yeni kelime gör", seen, WordRepository.MISSION_GOAL_SEEN, COLOR_ACCENT, null));
        missionListContainer.addView(createMissionRow(
                "🔊 3 kelimenin telaffuzunu dinle", tts, WordRepository.MISSION_GOAL_TTS, COLOR_WARN,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        speakWord(repo.getCurrentWord());
                    }
                }));
        missionListContainer.addView(createMissionRow(
                "🎯 1 mini test tamamla", quiz, WordRepository.MISSION_GOAL_QUIZ, COLOR_SUCCESS,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        switchTab(TAB_QUIZ);
                    }
                }));
    }

    private View createMissionRow(String label, int current, int goal, int barColor, View.OnClickListener onTap) {
        boolean completed = current >= goal;
        int clamped = Math.min(current, goal);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, dp(4), 0, dp(6));
        if (onTap != null && !completed) {
            row.setOnClickListener(onTap);
        }

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(top);

        TextView title = new TextView(this);
        title.setText(completed ? ("✓ " + label) : label);
        title.setTextColor(completed ? COLOR_SUCCESS : COLOR_TEXT);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView progressTxt = new TextView(this);
        progressTxt.setText(clamped + " / " + goal);
        progressTxt.setTextColor(completed ? COLOR_SUCCESS : COLOR_MUTED);
        progressTxt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        progressTxt.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        top.addView(progressTxt);

        row.addView(createProgressBar(clamped, goal, completed ? COLOR_SUCCESS : barColor),
                lpMatchWrap(0, dp(5), 0, 0));
        return row;
    }

    private void updateHomeFavButton() {
        WordEntry cur = repo.getCurrentWord();
        boolean fav = repo.isFavorite(cur.key);
        btnHomeFav.setText(fav ? "★ Favoride" : "☆ Favorile");
        btnHomeFav.setTextColor(fav ? 0xFF061220 : COLOR_WARN);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fav ? COLOR_WARN : 0xFF1E293B);
        bg.setCornerRadius(dp(12));
        btnHomeFav.setBackground(bg);
    }

    // ==================== TAB 1: WORDS EXPLORER ====================

    private View buildWordsTab() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(20), dp(16), dp(8));

        // Top bar: Title + Add Word button
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(topBar, lpMatchWrap(0, 0, 0, dp(10)));

        TextView headerTitle = new TextView(this);
        headerTitle.setText("Kelime Tarayıcı");
        headerTitle.setTextColor(COLOR_TEXT);
        headerTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        headerTitle.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        topBar.addView(headerTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button btnAdd = createStyledButton("+ Kelime Ekle", COLOR_ACCENT, 0xFF061220);
        btnAdd.setPadding(dp(14), 0, dp(14), 0);
        btnAdd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAddWordDialog();
            }
        });
        topBar.addView(btnAdd, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)));

        // Search input
        searchInput = new EditText(this);
        searchInput.setHint("🔍 İngilizce veya Türkçe kelime ara...");
        searchInput.setHintTextColor(COLOR_MUTED);
        searchInput.setTextColor(COLOR_TEXT);
        searchInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        searchInput.setSingleLine(true);
        searchInput.setPadding(dp(14), dp(10), dp(14), dp(10));
        GradientDrawable searchBg = new GradientDrawable();
        searchBg.setColor(COLOR_CARD);
        searchBg.setCornerRadius(dp(14));
        searchBg.setStroke(dp(1), COLOR_CARD_STROKE);
        searchInput.setBackground(searchBg);
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                currentSearchQuery = s != null ? s.toString().trim() : "";
                refreshExplorerList();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
        root.addView(searchInput, lpMatchWrap(0, 0, 0, dp(10)));

        // Horizontal category filter chips
        HorizontalScrollView chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        filterChipRow = new LinearLayout(this);
        filterChipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipScroll.addView(filterChipRow);
        root.addView(chipScroll, lpMatchWrap(0, 0, 0, dp(8)));
        rebuildFilterChips();

        // Result count
        explorerCountText = new TextView(this);
        explorerCountText.setTextColor(COLOR_MUTED);
        explorerCountText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        root.addView(explorerCountText, lpMatchWrap(0, 0, 0, dp(6)));

        // ListView
        wordsListView = new ListView(this);
        wordsListView.setDivider(null);
        wordsListView.setDividerHeight(dp(8));
        wordsListView.setSelector(android.R.color.transparent);
        wordsAdapter = new WordListAdapter();
        wordsListView.setAdapter(wordsAdapter);
        root.addView(wordsListView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        return root;
    }

    private void rebuildFilterChips() {
        filterChipRow.removeAllViews();
        String[][] filters = new String[][]{
                {"ALL", "Tümü"},
                {"FAV", "⭐ Favoriler"},
                {"A1-A2", "A1–A2"},
                {"B1-B2", "B1–B2"},
                {"C1-C2", "C1–C2"},
                {"Phrasal", "Phrasal"},
                {"İş & Tek", "İş & Tek"},
                {"Özel", "Özel"}
        };
        for (final String[] f : filters) {
            boolean active = f[0].equals(selectedExplorerFilter);
            TextView chip = new TextView(this);
            chip.setText(f[1]);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            chip.setPadding(dp(12), dp(6), dp(12), dp(6));
            chip.setTextColor(active ? 0xFF061220 : COLOR_TEXT);

            GradientDrawable bg = new GradientDrawable();
            bg.setColor(active ? COLOR_ACCENT : COLOR_CARD);
            bg.setCornerRadius(dp(16));
            bg.setStroke(dp(1), active ? COLOR_ACCENT : COLOR_CARD_STROKE);
            chip.setBackground(bg);

            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectedExplorerFilter = f[0];
                    rebuildFilterChips();
                    refreshExplorerList();
                }
            });

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, dp(6), 0);
            filterChipRow.addView(chip, lp);
        }
    }

    private void refreshExplorerList() {
        List<WordEntry> source;
        if ("FAV".equals(selectedExplorerFilter)) {
            source = repo.getFavoriteWords();
        } else {
            source = repo.getAllWords();
        }

        String qEn = currentSearchQuery.toLowerCase(Locale.ROOT);
        String qTr = currentSearchQuery.toLowerCase(new Locale("tr", "TR"));

        filteredWords.clear();
        for (WordEntry w : source) {
            if (!"ALL".equals(selectedExplorerFilter) && !"FAV".equals(selectedExplorerFilter)) {
                if (!selectedExplorerFilter.equals(w.level)) continue;
            }
            if (!currentSearchQuery.isEmpty()) {
                boolean matchEn = w.en.toLowerCase(Locale.ROOT).contains(qEn);
                boolean matchTr = w.tr.toLowerCase(new Locale("tr", "TR")).contains(qTr);
                if (!matchEn && !matchTr) continue;
            }
            filteredWords.add(w);
        }

        explorerCountText.setText(filteredWords.size() + " kelime listeleniyor • Detay için kelimeye dokunun");
        wordsAdapter.notifyDataSetChanged();
    }

    private class WordListAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return filteredWords.size();
        }

        @Override
        public Object getItem(int position) {
            return filteredWords.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            final WordEntry w = filteredWords.get(position);

            LinearLayout card = new LinearLayout(MainActivity.this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(12), dp(10), dp(10), dp(10));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(COLOR_CARD);
            bg.setCornerRadius(dp(14));
            bg.setStroke(dp(1), COLOR_CARD_STROKE);
            card.setBackground(bg);

            LinearLayout textCol = new LinearLayout(MainActivity.this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            card.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            LinearLayout topLine = new LinearLayout(MainActivity.this);
            topLine.setOrientation(LinearLayout.HORIZONTAL);
            topLine.setGravity(Gravity.CENTER_VERTICAL);
            textCol.addView(topLine);

            TextView enTv = new TextView(MainActivity.this);
            enTv.setText(w.en);
            enTv.setTextColor(COLOR_TEXT);
            enTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
            enTv.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            topLine.addView(enTv);

            TextView badgeTv = new TextView(MainActivity.this);
            badgeTv.setText(w.level);
            badgeTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            badgeTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            int accent = WallpaperRenderer.getLevelAccent(w.level, COLOR_ACCENT);
            badgeTv.setTextColor(accent);
            badgeTv.setPadding(dp(6), dp(2), dp(6), dp(2));
            GradientDrawable bBg = new GradientDrawable();
            bBg.setColor((accent & 0x00FFFFFF) | 0x24000000);
            bBg.setCornerRadius(dp(8));
            badgeTv.setBackground(bBg);
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bLp.setMargins(dp(8), 0, 0, 0);
            topLine.addView(badgeTv, bLp);

            TextView trTv = new TextView(MainActivity.this);
            trTv.setText(w.tr);
            trTv.setTextColor(0xFF7DD3FC);
            trTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            textCol.addView(trTv, lpMatchWrap(0, dp(2), 0, 0));

            if (!w.ipa.isEmpty()) {
                TextView ipaTv = new TextView(MainActivity.this);
                ipaTv.setText(w.ipa);
                ipaTv.setTextColor(COLOR_MUTED);
                ipaTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                textCol.addView(ipaTv);
            }

            // Action icons: TTS, Favorite, Learned
            TextView btnSpeak = createIconPill("🔊", COLOR_ACCENT, 0x2238BDF8);
            btnSpeak.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    speakWord(w);
                }
            });
            card.addView(btnSpeak, iconPillLp());

            boolean isFav = repo.isFavorite(w.key);
            TextView btnFav = createIconPill(isFav ? "★" : "☆",
                    isFav ? COLOR_WARN : COLOR_MUTED,
                    isFav ? 0x28FBBF24 : 0x1A94A3B8);
            btnFav.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    repo.toggleFavorite(w.key);
                    refreshExplorerList();
                    updateHomeFavButton();
                }
            });
            card.addView(btnFav, iconPillLp());

            boolean isLearned = repo.isLearned(w.key);
            TextView btnCheck = createIconPill("✓",
                    isLearned ? COLOR_SUCCESS : COLOR_MUTED,
                    isLearned ? 0x2834D399 : 0x1A94A3B8);
            btnCheck.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    repo.toggleLearned(w.key);
                    refreshExplorerList();
                    refreshSettingsTab();
                }
            });
            card.addView(btnCheck, iconPillLp());

            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showWordDetailDialog(w);
                }
            });

            return card;
        }
    }

    private void showWordDetailDialog(final WordEntry w) {
        StringBuilder msg = new StringBuilder();
        if (!w.ipa.isEmpty()) msg.append(w.ipa).append("  •  ");
        msg.append(w.level);
        if (!w.pos.isEmpty()) msg.append(" (").append(w.pos).append(")");
        msg.append("\n\nTürkçe: ").append(w.tr);
        if (!w.exEn.isEmpty()) {
            msg.append("\n\nÖrnek:\n“").append(w.exEn).append("”");
            if (!w.exTr.isEmpty()) msg.append("\n").append(w.exTr);
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(w.en)
                .setMessage(msg.toString())
                .setPositiveButton("Kilit Ekranına Uygula", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        repo.setCurrentWord(w);
                        triggerWordChange(false, false);
                        Toast.makeText(MainActivity.this, "“" + w.en + "” kilit ekranına uygulandı!", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNeutralButton("🔊 Dinle", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        speakWord(w);
                    }
                });

        if (w.isCustom) {
            builder.setNegativeButton("Sil", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    repo.deleteCustomWord(w.key);
                    refreshExplorerList();
                    refreshSettingsTab();
                    Toast.makeText(MainActivity.this, "Özel kelime silindi.", Toast.LENGTH_SHORT).show();
                }
            });
        } else {
            builder.setNegativeButton("Kapat", null);
        }
        builder.show();
    }

    // ==================== TAB 2: MINI QUIZ ====================

    private View buildQuizTab() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(20), dp(16), dp(24));
        scroll.addView(root);

        TextView header = new TextView(this);
        header.setText("Mini Kelime Testi");
        header.setTextColor(COLOR_TEXT);
        header.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        header.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        root.addView(header);

        TextView sub = new TextView(this);
        sub.setText("5 soruluk hızlı tekrar • Günlük görevi tamamla");
        sub.setTextColor(COLOR_MUTED);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        root.addView(sub, lpMatchWrap(0, dp(2), 0, dp(12)));

        quizModeRow = new LinearLayout(this);
        quizModeRow.setOrientation(LinearLayout.HORIZONTAL);
        root.addView(quizModeRow, lpMatchWrap(0, 0, 0, dp(14)));
        rebuildQuizModePills();

        quizContentContainer = new LinearLayout(this);
        quizContentContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(quizContentContainer);

        return scroll;
    }

    private void rebuildQuizModePills() {
        quizModeRow.removeAllViews();
        String[] labels = new String[]{"Karma Havuz", "Son Görülenler", "⭐ Favoriler"};
        for (int i = 0; i < labels.length; i++) {
            final int mode = i;
            boolean active = (quizMode == mode);
            TextView pill = new TextView(this);
            pill.setText(labels[i]);
            pill.setGravity(Gravity.CENTER);
            pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            pill.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            pill.setPadding(dp(8), dp(8), dp(8), dp(8));
            pill.setTextColor(active ? 0xFF061220 : COLOR_TEXT);

            GradientDrawable bg = new GradientDrawable();
            bg.setColor(active ? COLOR_ACCENT : COLOR_CARD);
            bg.setCornerRadius(dp(12));
            bg.setStroke(dp(1), active ? COLOR_ACCENT : COLOR_CARD_STROKE);
            pill.setBackground(bg);

            pill.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    quizMode = mode;
                    rebuildQuizModePills();
                    startNewQuiz();
                }
            });

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(i == 0 ? 0 : dp(4), 0, i == 2 ? 0 : dp(4), 0);
            quizModeRow.addView(pill, lp);
        }
    }

    private void startNewQuiz() {
        List<WordEntry> source;
        if (quizMode == QUIZ_MODE_RECENT) {
            source = repo.getRecentWords();
            if (source.size() < 4) {
                Toast.makeText(this, "Son görülenler az olduğu için aktif havuzla tamamlandı.", Toast.LENGTH_SHORT).show();
                List<WordEntry> merged = new ArrayList<>(source);
                for (WordEntry w : repo.getActivePool(false)) {
                    if (merged.size() >= 15) break;
                    boolean exists = false;
                    for (WordEntry m : merged) {
                        if (m.key.equals(w.key)) { exists = true; break; }
                    }
                    if (!exists) merged.add(w);
                }
                source = merged;
            }
        } else if (quizMode == QUIZ_MODE_FAVORITES) {
            source = repo.getFavoriteWords();
            if (source.isEmpty()) {
                quizQuestions.clear();
                renderEmptyFavoritesQuiz();
                return;
            }
        } else {
            source = repo.getActivePool(false);
        }

        List<WordEntry> shuffled = new ArrayList<>(source);
        Collections.shuffle(shuffled, random);
        int count = Math.min(QUIZ_LENGTH, shuffled.size());
        quizQuestions = new ArrayList<>(shuffled.subList(0, count));
        quizIndex = 0;
        quizScore = 0;
        prepareQuizQuestion();
        renderQuizState();
    }

    private void renderEmptyFavoritesQuiz() {
        quizContentContainer.removeAllViews();
        LinearLayout card = createCard();
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView tv = new TextView(this);
        tv.setText("Henüz favori kelimeniz yok ⭐\n\nAna sayfadan veya Kelimeler sekmesinden zorlandığınız kelimeleri favorileyip burada özel test yapabilirsiniz.");
        tv.setTextColor(COLOR_MUTED);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tv.setGravity(Gravity.CENTER);
        card.addView(tv, lpMatchWrap(0, dp(10), 0, dp(14)));

        Button btn = createStyledButton("Karma Havuzla Başla", COLOR_ACCENT, 0xFF061220);
        btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                quizMode = QUIZ_MODE_ACTIVE;
                rebuildQuizModePills();
                startNewQuiz();
            }
        });
        card.addView(btn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
        quizContentContainer.addView(card);
    }

    private void prepareQuizQuestion() {
        quizAnswered = false;
        currentOptions.clear();
        if (quizIndex >= quizQuestions.size()) return;

        WordEntry target = quizQuestions.get(quizIndex);
        List<WordEntry> all = repo.getAllWords();
        List<String> distractors = new ArrayList<>();
        int guard = 0;
        while (distractors.size() < 3 && guard < 200) {
            guard++;
            WordEntry cand = all.get(random.nextInt(all.size()));
            if (!cand.key.equals(target.key)
                    && !cand.tr.equalsIgnoreCase(target.tr)
                    && !distractors.contains(cand.tr)) {
                distractors.add(cand.tr);
            }
        }
        currentOptions.add(target.tr);
        currentOptions.addAll(distractors);
        Collections.shuffle(currentOptions, random);
        correctOptionIndex = currentOptions.indexOf(target.tr);
    }

    private void renderQuizState() {
        quizContentContainer.removeAllViews();
        if (quizQuestions.isEmpty()) {
            startNewQuiz();
            return;
        }

        if (quizIndex >= quizQuestions.size()) {
            renderQuizSummary();
            return;
        }

        final WordEntry q = quizQuestions.get(quizIndex);
        LinearLayout card = createCard();
        quizContentContainer.addView(card);

        // Progress top row
        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(topRow, lpMatchWrap(0, 0, 0, dp(10)));

        TextView qNum = new TextView(this);
        qNum.setText("Soru " + (quizIndex + 1) + " / " + quizQuestions.size());
        qNum.setTextColor(COLOR_ACCENT);
        qNum.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        qNum.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        topRow.addView(qNum, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView scoreTv = new TextView(this);
        scoreTv.setText("Doğru: " + quizScore);
        scoreTv.setTextColor(COLOR_SUCCESS);
        scoreTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        scoreTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        topRow.addView(scoreTv);

        card.addView(createProgressBar(quizIndex + 1, quizQuestions.size(), COLOR_ACCENT),
                lpMatchWrap(0, 0, 0, dp(16)));

        // Category badge + Word + IPA + Speak button
        TextView badge = new TextView(this);
        badge.setText(q.level + (q.pos.isEmpty() ? "" : (" • " + q.pos.toUpperCase(new Locale("tr", "TR")))));
        int accent = WallpaperRenderer.getLevelAccent(q.level, COLOR_ACCENT);
        badge.setTextColor(accent);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        badge.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        badge.setGravity(Gravity.CENTER);
        card.addView(badge);

        TextView wordTv = new TextView(this);
        wordTv.setText(q.en);
        wordTv.setTextColor(COLOR_TEXT);
        wordTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        wordTv.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        wordTv.setGravity(Gravity.CENTER);
        card.addView(wordTv, lpMatchWrap(0, dp(4), 0, dp(2)));

        if (!q.ipa.isEmpty()) {
            TextView ipaTv = new TextView(this);
            ipaTv.setText(q.ipa);
            ipaTv.setTextColor(COLOR_MUTED);
            ipaTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            ipaTv.setGravity(Gravity.CENTER);
            card.addView(ipaTv, lpMatchWrap(0, 0, 0, dp(8)));
        }

        Button speakBtn = createStyledButton("🔊 Telaffuzu Dinle", 0xFF1E293B, COLOR_ACCENT);
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
        spLp.gravity = Gravity.CENTER_HORIZONTAL;
        spLp.setMargins(0, 0, 0, dp(16));
        speakBtn.setPadding(dp(16), 0, dp(16), 0);
        speakBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                speakWord(q);
            }
        });
        card.addView(speakBtn, spLp);

        // 4 Choice Buttons
        final Button[] choiceBtns = new Button[currentOptions.size()];
        final LinearLayout feedbackBox = new LinearLayout(this);
        feedbackBox.setOrientation(LinearLayout.VERTICAL);
        feedbackBox.setVisibility(View.GONE);

        for (int i = 0; i < currentOptions.size(); i++) {
            final int optIdx = i;
            final Button optBtn = createStyledButton(currentOptions.get(i), COLOR_CARD_INNER, COLOR_TEXT);
            optBtn.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            optBtn.setPadding(dp(16), dp(12), dp(16), dp(12));
            optBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            optBtn.setSingleLine(false);
            optBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (quizAnswered) return;
                    quizAnswered = true;
                    boolean isCorrect = (optIdx == correctOptionIndex);
                    if (isCorrect) {
                        quizScore++;
                    }
                    // Highlight correct & chosen
                    for (int j = 0; j < choiceBtns.length; j++) {
                        GradientDrawable d = new GradientDrawable();
                        d.setCornerRadius(dp(12));
                        if (j == correctOptionIndex) {
                            d.setColor(0x3334D399);
                            d.setStroke(dp(2), COLOR_SUCCESS);
                            choiceBtns[j].setTextColor(COLOR_SUCCESS);
                        } else if (j == optIdx && !isCorrect) {
                            d.setColor(0x33F87171);
                            d.setStroke(dp(2), COLOR_ERROR);
                            choiceBtns[j].setTextColor(COLOR_ERROR);
                        } else {
                            d.setColor(0x181A2540);
                            choiceBtns[j].setTextColor(COLOR_MUTED);
                        }
                        choiceBtns[j].setBackground(d);
                    }
                    showQuizFeedback(feedbackBox, q, isCorrect);
                }
            });
            choiceBtns[i] = optBtn;
            card.addView(optBtn, lpMatchWrap(0, 0, 0, dp(8)));
        }

        card.addView(feedbackBox, lpMatchWrap(0, dp(8), 0, 0));
    }

    private void showQuizFeedback(LinearLayout box, final WordEntry q, boolean isCorrect) {
        box.removeAllViews();
        box.setVisibility(View.VISIBLE);

        TextView verdict = new TextView(this);
        verdict.setText(isCorrect ? "✓ Harika! Doğru cevap." : ("✕ Doğru cevap: " + q.tr));
        verdict.setTextColor(isCorrect ? COLOR_SUCCESS : COLOR_ERROR);
        verdict.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        verdict.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        box.addView(verdict, lpMatchWrap(0, 0, 0, dp(6)));

        if (!q.exEn.isEmpty()) {
            TextView ex = new TextView(this);
            ex.setText("“" + q.exEn + "”\n" + q.exTr);
            ex.setTextColor(COLOR_MUTED);
            ex.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            box.addView(ex, lpMatchWrap(0, 0, 0, dp(10)));
        }

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        box.addView(actions);

        if (!isCorrect && !repo.isFavorite(q.key)) {
            Button favBtn = createStyledButton("⭐ Favoriye Ekle", 0xFF1E293B, COLOR_WARN);
            LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(0, dp(42), 1f);
            fLp.setMargins(0, 0, dp(6), 0);
            favBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    repo.toggleFavorite(q.key);
                    Toast.makeText(MainActivity.this, "Tekrar için favorilere eklendi ⭐", Toast.LENGTH_SHORT).show();
                    v.setEnabled(false);
                }
            });
            actions.addView(favBtn, fLp);
        }

        boolean isLast = (quizIndex + 1 >= quizQuestions.size());
        Button nextBtn = createStyledButton(isLast ? "Sonucu Gör →" : "Sonraki Soru →", COLOR_ACCENT, 0xFF061220);
        LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(0, dp(42), 1f);
        nextBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                quizIndex++;
                if (quizIndex >= quizQuestions.size()) {
                    repo.recordQuizCompleted();
                    renderDailyMissions();
                    updateStatusAndStreakBadges();
                    renderQuizSummary();
                } else {
                    prepareQuizQuestion();
                    renderQuizState();
                }
            }
        });
        actions.addView(nextBtn, nLp);
    }

    private void renderQuizSummary() {
        quizContentContainer.removeAllViews();
        LinearLayout card = createCard();
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        quizContentContainer.addView(card);

        int total = Math.max(1, quizQuestions.size());
        int pct = Math.round((quizScore * 100f) / total);

        TextView emoji = new TextView(this);
        emoji.setText(pct >= 80 ? "🏆" : (pct >= 60 ? "👏" : "💪"));
        emoji.setTextSize(TypedValue.COMPLEX_UNIT_SP, 44);
        emoji.setGravity(Gravity.CENTER);
        card.addView(emoji, lpMatchWrap(0, dp(6), 0, dp(6)));

        TextView scoreTitle = new TextView(this);
        scoreTitle.setText(quizScore + " / " + total + " Doğru  (%" + pct + ")");
        scoreTitle.setTextColor(COLOR_TEXT);
        scoreTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        scoreTitle.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        scoreTitle.setGravity(Gravity.CENTER);
        card.addView(scoreTitle);

        TextView msg = new TextView(this);
        msg.setText(pct >= 80
                ? "Muhteşem! Günlük mini test görevin tamamlandı."
                : "Harika pratik! Günlük mini test görevin kaydedildi.");
        msg.setTextColor(COLOR_SUCCESS);
        msg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        msg.setGravity(Gravity.CENTER);
        card.addView(msg, lpMatchWrap(0, dp(6), 0, dp(16)));

        Button retryBtn = createStyledButton("Yeni 5 Soruluk Test Başlat ↻", COLOR_ACCENT, 0xFF061220);
        retryBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startNewQuiz();
            }
        });
        card.addView(retryBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)));
    }

    // ==================== TAB 3: SETTINGS ====================

    private View buildSettingsTab() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(20), dp(16), dp(28));
        scroll.addView(root);

        TextView header = new TextView(this);
        header.setText("Ayarlar ve İlerleme");
        header.setTextColor(COLOR_TEXT);
        header.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        header.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        root.addView(header, lpMatchWrap(0, 0, 0, dp(12)));

        // Category Progress & Pool Selection Card
        LinearLayout levelCard = createCard();
        root.addView(levelCard, lpMatchWrap(0, 0, 0, dp(12)));

        levelCard.addView(createSectionTitle("Kategori İlerlemesi & Kelime Havuzu"), lpMatchWrap(0, 0, 0, dp(6)));

        statsSummary = new TextView(this);
        statsSummary.setTextColor(COLOR_ACCENT);
        statsSummary.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        levelCard.addView(statsSummary, lpMatchWrap(0, 0, 0, dp(10)));

        categoryProgressContainer = new LinearLayout(this);
        categoryProgressContainer.setOrientation(LinearLayout.VERTICAL);
        levelCard.addView(categoryProgressContainer, lpMatchWrap(0, 0, 0, dp(10)));

        cbA1 = createLevelCheckbox("A1–A2  Temel & Günlük (250)", repo.isLevelA1A2Enabled(), new Runnable() {
            @Override
            public void run() {
                repo.setLevelA1A2Enabled(cbA1.isChecked());
                ensureAtLeastOneLevel(cbA1);
                refreshSettingsTab();
            }
        });
        cbB1 = createLevelCheckbox("B1–B2  Orta Seviye (250)", repo.isLevelB1B2Enabled(), new Runnable() {
            @Override
            public void run() {
                repo.setLevelB1B2Enabled(cbB1.isChecked());
                ensureAtLeastOneLevel(cbB1);
                refreshSettingsTab();
            }
        });
        cbC1 = createLevelCheckbox("C1–C2  İleri / YDS-YÖKDİL (250)", repo.isLevelC1C2Enabled(), new Runnable() {
            @Override
            public void run() {
                repo.setLevelC1C2Enabled(cbC1.isChecked());
                ensureAtLeastOneLevel(cbC1);
                refreshSettingsTab();
            }
        });
        cbPhrasal = createLevelCheckbox("Phrasal Verbs  Deyimsel Fiiller (150)", repo.isLevelPhrasalEnabled(), new Runnable() {
            @Override
            public void run() {
                repo.setLevelPhrasalEnabled(cbPhrasal.isChecked());
                ensureAtLeastOneLevel(cbPhrasal);
                refreshSettingsTab();
            }
        });
        cbBizTech = createLevelCheckbox("İş & Teknoloji  Kariyer / Yazılım (150)", repo.isLevelBizTechEnabled(), new Runnable() {
            @Override
            public void run() {
                repo.setLevelBizTechEnabled(cbBizTech.isChecked());
                ensureAtLeastOneLevel(cbBizTech);
                refreshSettingsTab();
            }
        });
        cbCustom = createLevelCheckbox("Kendi Eklediğim Kelimeler", repo.isLevelCustomEnabled(), new Runnable() {
            @Override
            public void run() {
                repo.setLevelCustomEnabled(cbCustom.isChecked());
                ensureAtLeastOneLevel(cbCustom);
                refreshSettingsTab();
            }
        });

        levelCard.addView(cbA1);
        levelCard.addView(cbB1);
        levelCard.addView(cbC1);
        levelCard.addView(cbPhrasal);
        levelCard.addView(cbBizTech);
        levelCard.addView(cbCustom);

        // Cooldown & Design Card
        LinearLayout styleCard = createCard();
        root.addView(styleCard, lpMatchWrap(0, 0, 0, dp(12)));

        styleCard.addView(createSectionTitle("Sıklık, Tema ve Davranış"), lpMatchWrap(0, 0, 0, dp(10)));

        styleCard.addView(createFieldLabel("Kelime Değişim Sıklığı"));
        Spinner freqSpinner = createSpinner(new String[]{
                "Her açıp kapamada (Anında)",
                "En az 1 dakikada bir",
                "En az 3 dakikada bir (Önerilen)",
                "En az 5 dakikada bir",
                "En az 15 dakikada bir",
                "Her 2. kilit açışta bir",
                "Her 3. kilit açışta bir"
        }, repo.getFrequencyMode(), new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (repo.getFrequencyMode() != position) {
                    repo.setFrequencyMode(position);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        styleCard.addView(freqSpinner, lpMatchWrap(0, dp(4), 0, dp(12)));

        styleCard.addView(createFieldLabel("Duvar Kağıdı Teması"));
        Spinner themeSpinner = createSpinner(new String[]{
                "Gece Yarısı (Lacivert)",
                "Zümrüt Karanlık (AMOLED)",
                "Gün Batımı (Mürdüm & Turuncu)",
                "Saf Siyah (AMOLED Minimal)",
                "Okyanus Derinliği (Turkuaz)",
                "Her Kelimede Rastgele Tema"
        }, repo.getThemeIndex(), new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (repo.getThemeIndex() != position) {
                    repo.setThemeIndex(position);
                    reapplyCurrentAppearance();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        styleCard.addView(themeSpinner, lpMatchWrap(0, dp(4), 0, dp(12)));

        styleCard.addView(createFieldLabel("Kartın Kilit Ekranındaki Konumu"));
        Spinner posSpinner = createSpinner(new String[]{
                "Üst-Orta (Saat küçükse)",
                "Orta (Önerilen)",
                "Alt-Orta (Saat büyükse)"
        }, repo.getVerticalPosition(), new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (repo.getVerticalPosition() != position) {
                    repo.setVerticalPosition(position);
                    reapplyCurrentAppearance();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        styleCard.addView(posSpinner, lpMatchWrap(0, dp(4), 0, dp(12)));

        styleCard.addView(createFieldLabel("Duvar Kağıdı Hedefi"));
        Spinner targetSpinner = createSpinner(new String[]{
                "Sadece Kilit Ekranı (Önerilen)",
                "Kilit Ekranı + Ana Ekran"
        }, repo.getTargetMode(), new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (repo.getTargetMode() != position) {
                    repo.setTargetMode(position);
                    reapplyCurrentAppearance();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        styleCard.addView(targetSpinner, lpMatchWrap(0, dp(4), 0, dp(12)));

        styleCard.addView(createToggleRow("Örnek cümleyi göster", repo.isShowExample(),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        repo.setShowExample(isChecked);
                        reapplyCurrentAppearance();
                    }
                }));

        styleCard.addView(createToggleRow("Telaffuzu (IPA) göster", repo.isShowIpa(),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        repo.setShowIpa(isChecked);
                        reapplyCurrentAppearance();
                    }
                }));

        styleCard.addView(createToggleRow("Sessiz bildirimde de kelimeyi göster", repo.isShowWordInNotification(),
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                        repo.setShowWordInNotification(isChecked);
                        if (repo.isServiceEnabled()) {
                            WordLockService.startWithAction(MainActivity.this, WordLockService.ACTION_APPLY_CURRENT);
                        }
                    }
                }));

        // Widget & Battery & Reset Card
        LinearLayout toolsCard = createCard();
        root.addView(toolsCard, lpMatchWrap(0, 0, 0, dp(8)));

        toolsCard.addView(createSectionTitle("Widget ve Sistem Araçları"), lpMatchWrap(0, 0, 0, dp(10)));

        Button btnPinWidget = createStyledButton("＋ Ana Ekrana Widget Ekle", COLOR_ACCENT, 0xFF061220);
        btnPinWidget.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pinHomeScreenWidget();
            }
        });
        toolsCard.addView(btnPinWidget, lpMatchWrap(0, 0, 0, dp(8)));

        Button btnBattery = createStyledButton("Pil Kısıtlamasını Kaldır", 0xFF1E293B, COLOR_TEXT);
        btnBattery.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                requestIgnoreBatteryOptimizations();
            }
        });
        toolsCard.addView(btnBattery, lpMatchWrap(0, 0, 0, dp(8)));

        Button btnReset = createStyledButton("İlerlemeyi Sıfırla", 0xFF1E293B, 0xFFFCA5A5);
        btnReset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmResetProgress();
            }
        });
        toolsCard.addView(btnReset, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));

        return scroll;
    }

    private void refreshSettingsTab() {
        int customCount = repo.getCustomWords().size();
        cbCustom.setText("Kendi Eklediğim Kelimeler (" + customCount + ")");
        String text = "Aktif: " + repo.getActivePoolSize()
                + "  •  Öğrenilen: " + repo.getLearnedCount()
                + "  •  Favori: " + repo.getFavoriteCount()
                + "  •  Gösterim: " + repo.getTotalShownCount();
        statsSummary.setText(text);

        categoryProgressContainer.removeAllViews();
        String[] cats = new String[]{"A1-A2", "B1-B2", "C1-C2", "Phrasal", "İş & Tek"};
        for (String cat : cats) {
            int[] prog = repo.getCategoryProgress(cat);
            int color = WallpaperRenderer.getLevelAccent(cat, COLOR_ACCENT);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, dp(3), 0, dp(5));

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            row.addView(top);

            TextView nameTv = new TextView(this);
            nameTv.setText(cat);
            nameTv.setTextColor(color);
            nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            nameTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            top.addView(nameTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView countTv = new TextView(this);
            countTv.setText(prog[0] + " / " + prog[1] + " öğrenildi");
            countTv.setTextColor(COLOR_MUTED);
            countTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            top.addView(countTv);

            row.addView(createProgressBar(prog[0], Math.max(1, prog[1]), color),
                    lpMatchWrap(0, dp(3), 0, 0));
            categoryProgressContainer.addView(row);
        }
    }

    // ==================== CORE ACTIONS & HELPERS ====================

    private void speakWord(WordEntry word) {
        if (word == null) return;
        speech.speak(word.en);
        repo.recordTtsPlayed();
        renderDailyMissions();
        updateStatusAndStreakBadges();
    }

    private void refreshAllVisibleData() {
        refreshHomeTab();
        refreshSettingsTab();
        if (currentTab == TAB_WORDS) {
            refreshExplorerList();
        }
    }

    private void pinHomeScreenWidget() {
        if (Build.VERSION.SDK_INT >= 26) {
            AppWidgetManager mgr = getSystemService(AppWidgetManager.class);
            ComponentName provider = new ComponentName(this, WordWidgetProvider.class);
            if (mgr != null && mgr.isRequestPinAppWidgetSupported()) {
                if (mgr.requestPinAppWidget(provider, null, null)) {
                    Toast.makeText(this, "Ana ekranınıza eklemek için onaylayın.", Toast.LENGTH_SHORT).show();
                    return;
                }
            }
        }
        Toast.makeText(
                this,
                "Ana ekranda boş alana uzun basıp Widget'lar → KelimeKilit bölümünden ekleyebilirsiniz.",
                Toast.LENGTH_LONG).show();
    }

    private void enableAutomation() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF_PERM);
        }
        repo.setServiceEnabled(true);
        WordLockService.startWithAction(this, WordLockService.ACTION_START);
        updateStatusAndStreakBadges();
        Toast.makeText(this, "KelimeKilit aktif! Ekranı kapatıp açarak test edebilirsiniz.", Toast.LENGTH_LONG).show();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_NOTIF_PERM && repo.isServiceEnabled()) {
            WordLockService.startWithAction(this, WordLockService.ACTION_APPLY_CURRENT);
        }
    }

    private void triggerWordChange(final boolean next, final boolean markLearned) {
        if (repo.isServiceEnabled()) {
            String action = markLearned
                    ? WordLockService.ACTION_MARK_LEARNED
                    : (next ? WordLockService.ACTION_NEXT_WORD : WordLockService.ACTION_APPLY_CURRENT);
            WordLockService.startWithAction(this, action);
        } else {
            uiExecutor.execute(new Runnable() {
                @Override
                public void run() {
                    WordEntry w = markLearned
                            ? repo.markCurrentWordLearnedAndPickNext()
                            : (next ? repo.pickNextWord() : repo.getCurrentWord());
                    final boolean ok = WallpaperRenderer.applyWallpaper(MainActivity.this, w, repo);
                    WordWidgetProvider.updateAllWidgets(MainActivity.this);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            refreshAllVisibleData();
                            if (ok) {
                                Toast.makeText(MainActivity.this, "Kilit ekranı güncellendi!", Toast.LENGTH_SHORT).show();
                            }
                        }
                    });
                }
            });
        }
    }

    private void reapplyCurrentAppearance() {
        refreshPreviewOnly();
        WordWidgetProvider.updateAllWidgets(this);
        if (repo.isServiceEnabled()) {
            WordLockService.startWithAction(this, WordLockService.ACTION_APPLY_CURRENT);
        } else {
            uiExecutor.execute(new Runnable() {
                @Override
                public void run() {
                    WallpaperRenderer.applyWallpaper(MainActivity.this, repo.getCurrentWord(), repo);
                }
            });
        }
    }

    private void refreshPreviewOnly() {
        uiExecutor.execute(new Runnable() {
            @Override
            public void run() {
                WordEntry current = repo.getCurrentWord();
                final Bitmap previewBmp = WallpaperRenderer.renderBitmap(current, repo, 540, 1080, true);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        previewImage.setImageBitmap(previewBmp);
                    }
                });
            }
        });
    }

    private void ensureAtLeastOneLevel(CheckBox changed) {
        boolean anySelected = cbA1.isChecked()
                || cbB1.isChecked()
                || cbC1.isChecked()
                || cbPhrasal.isChecked()
                || cbBizTech.isChecked()
                || (cbCustom.isChecked() && !repo.getCustomWords().isEmpty());
        if (!anySelected) {
            changed.setChecked(true);
            if (changed == cbA1) repo.setLevelA1A2Enabled(true);
            if (changed == cbB1) repo.setLevelB1B2Enabled(true);
            if (changed == cbC1) repo.setLevelC1C2Enabled(true);
            if (changed == cbPhrasal) repo.setLevelPhrasalEnabled(true);
            if (changed == cbBizTech) repo.setLevelBizTechEnabled(true);
            Toast.makeText(this, "En az bir kategori seçili kalmalıdır.", Toast.LENGTH_SHORT).show();
        }
    }

    private void showAddWordDialog() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(14), dp(20), dp(6));

        final EditText inputEn = new EditText(this);
        inputEn.setHint("İngilizce kelime (örn. breakthrough)");
        inputEn.setInputType(InputType.TYPE_CLASS_TEXT);
        form.addView(inputEn);

        final EditText inputTr = new EditText(this);
        inputTr.setHint("Türkçe karşılığı (örn. çığır açan gelişme)");
        inputTr.setInputType(InputType.TYPE_CLASS_TEXT);
        form.addView(inputTr);

        final EditText inputExEn = new EditText(this);
        inputExEn.setHint("Örnek cümle — isteğe bağlı");
        inputExEn.setInputType(InputType.TYPE_CLASS_TEXT);
        form.addView(inputExEn);

        final EditText inputExTr = new EditText(this);
        inputExTr.setHint("Örnek cümle çevirisi — isteğe bağlı");
        inputExTr.setInputType(InputType.TYPE_CLASS_TEXT);
        form.addView(inputExTr);

        new AlertDialog.Builder(this)
                .setTitle("Yeni Kelime Ekle")
                .setView(form)
                .setPositiveButton("Ekle", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String en = inputEn.getText().toString().trim();
                        String tr = inputTr.getText().toString().trim();
                        if (en.isEmpty() || tr.isEmpty()) {
                            Toast.makeText(MainActivity.this, "İngilizce ve Türkçe alanları zorunludur.", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        repo.addCustomWord(en, tr, inputExEn.getText().toString(), inputExTr.getText().toString());
                        cbCustom.setChecked(true);
                        refreshAllVisibleData();
                        Toast.makeText(MainActivity.this, "“" + en + "” havuza eklendi!", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Vazgeç", null)
                .show();
    }

    private void confirmResetProgress() {
        new AlertDialog.Builder(this)
                .setTitle("İlerlemeyi Sıfırla")
                .setMessage("Öğrenilen kelimeler, günlük görevler ve gösterim sayacı sıfırlanacak (favorileriniz ve özel kelimeleriniz korunur). Devam edilsin mi?")
                .setPositiveButton("Sıfırla", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        repo.resetProgress();
                        WordWidgetProvider.updateAllWidgets(MainActivity.this);
                        refreshAllVisibleData();
                        Toast.makeText(MainActivity.this, "İlerleme sıfırlandı.", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("İptal", null)
                .show();
    }

    private void requestIgnoreBatteryOptimizations() {
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm != null && pm.isIgnoringBatteryOptimizations(getPackageName())) {
                Toast.makeText(this, "Pil kısıtlaması zaten kapalı!", Toast.LENGTH_SHORT).show();
                return;
            }
            Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception ignored) {
                Toast.makeText(this, "Ayarlar → Pil bölümünden KelimeKilit'i kısıtlamasız yapın.", Toast.LENGTH_LONG).show();
            }
        }
    }

    // ==================== UI BUILDERS ====================

    private View createProgressBar(int value, int max, int fillColor) {
        LinearLayout track = new LinearLayout(this);
        track.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable trackBg = new GradientDrawable();
        trackBg.setColor(0xFF1E293B);
        trackBg.setCornerRadius(dp(4));
        track.setBackground(trackBg);
        track.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(6)));

        float ratio = max > 0 ? Math.min(1f, Math.max(0f, (float) value / max)) : 0f;
        if (ratio > 0f) {
            View fill = new View(this);
            GradientDrawable fillBg = new GradientDrawable();
            fillBg.setColor(fillColor);
            fillBg.setCornerRadius(dp(4));
            fill.setBackground(fillBg);
            track.addView(fill, new LinearLayout.LayoutParams(0, dp(6), ratio));
        }
        if (ratio < 1f) {
            View rest = new View(this);
            track.addView(rest, new LinearLayout.LayoutParams(0, dp(6), 1f - ratio));
        }
        return track;
    }

    private TextView createIconPill(String icon, int textColor, int bgColor) {
        TextView tv = new TextView(this);
        tv.setText(icon);
        tv.setTextColor(textColor);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tv.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(dp(10));
        tv.setBackground(bg);
        return tv;
    }

    private LinearLayout.LayoutParams iconPillLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(34), dp(34));
        lp.setMargins(dp(5), 0, 0, 0);
        return lp;
    }

    private LinearLayout createCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(COLOR_CARD);
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), COLOR_CARD_STROKE);
        card.setBackground(bg);
        return card;
    }

    private TextView createSectionTitle(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(COLOR_TEXT);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        return tv;
    }

    private TextView createFieldLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(COLOR_MUTED);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        return tv;
    }

    private Button createStyledButton(String text, int bgColor, int textColor) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setTextColor(textColor);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        btn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(dp(12));
        btn.setBackground(bg);
        return btn;
    }

    private CheckBox createLevelCheckbox(String label, boolean checked, final Runnable onChange) {
        CheckBox cb = new CheckBox(this);
        cb.setText(label);
        cb.setChecked(checked);
        cb.setTextColor(COLOR_TEXT);
        cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        cb.setPadding(dp(6), dp(5), dp(6), dp(5));
        cb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (!updatingControls) {
                    onChange.run();
                }
            }
        });
        return cb;
    }

    private Spinner createSpinner(String[] items, int selectedIndex, AdapterView.OnItemSelectedListener listener) {
        Spinner spinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                this, android.R.layout.simple_spinner_item, items) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView v = (TextView) super.getView(position, convertView, parent);
                v.setTextColor(COLOR_TEXT);
                v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                v.setPadding(dp(12), dp(10), dp(12), dp(10));
                return v;
            }

            @Override
            public View getDropDownView(int position, View convertView, ViewGroup parent) {
                TextView v = (TextView) super.getDropDownView(position, convertView, parent);
                v.setBackgroundColor(0xFF17223B);
                v.setTextColor(COLOR_TEXT);
                v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                v.setPadding(dp(14), dp(12), dp(14), dp(12));
                return v;
            }
        };
        spinner.setAdapter(adapter);
        if (selectedIndex >= 0 && selectedIndex < items.length) {
            spinner.setSelection(selectedIndex, false);
        }
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1B2742);
        bg.setCornerRadius(dp(10));
        bg.setStroke(dp(1), COLOR_CARD_STROKE);
        spinner.setBackground(bg);
        spinner.setOnItemSelectedListener(listener);
        return spinner;
    }

    private LinearLayout createToggleRow(String label, boolean checked, CompoundButton.OnCheckedChangeListener listener) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, dp(6));

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(COLOR_TEXT);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Switch sw = new Switch(this);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener(listener);
        row.addView(sw);
        return row;
    }

    private LinearLayout.LayoutParams lpMatchWrap(int left, int top, int right, int bottom) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(left, top, right, bottom);
        return lp;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
