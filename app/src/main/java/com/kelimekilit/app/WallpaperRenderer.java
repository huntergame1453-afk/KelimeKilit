package com.kelimekilit.app;

import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import android.view.WindowMetrics;

import java.util.Locale;

public class WallpaperRenderer {

    private static class ThemePalette {
        final int bgTop;
        final int bgMid;
        final int bgBottom;
        final int glowColor;
        final int cardFill;
        final int cardBorder;
        final int accent;
        final int enText;
        final int trText;
        final int mutedText;
        final int exampleBoxFill;

        ThemePalette(
                int bgTop, int bgMid, int bgBottom, int glowColor,
                int cardFill, int cardBorder, int accent,
                int enText, int trText, int mutedText, int exampleBoxFill) {
            this.bgTop = bgTop;
            this.bgMid = bgMid;
            this.bgBottom = bgBottom;
            this.glowColor = glowColor;
            this.cardFill = cardFill;
            this.cardBorder = cardBorder;
            this.accent = accent;
            this.enText = enText;
            this.trText = trText;
            this.mutedText = mutedText;
            this.exampleBoxFill = exampleBoxFill;
        }
    }

    private static final ThemePalette[] PALETTES = new ThemePalette[]{
            // 0: Gece Yarısı (Midnight Slate)
            new ThemePalette(
                    0xFF070B16, 0xFF101B33, 0xFF080E1E, 0x4438BDF8,
                    0xCC131E36, 0x5538BDF8, 0xFF38BDF8,
                    0xFFF8FAFC, 0xFF7DD3FC, 0xFF94A3B8, 0x330B1220),
            // 1: Zümrüt Karanlık (AMOLED Emerald)
            new ThemePalette(
                    0xFF040A08, 0xFF0A1F18, 0xFF040A08, 0x4410B981,
                    0xCC0D201A, 0x5534D399, 0xFF34D399,
                    0xFFF0FDF4, 0xFF6EE7B7, 0xFF9CA3AF, 0x3305100C),
            // 2: Gün Batımı (Warm Dusk)
            new ThemePalette(
                    0xFF140B18, 0xFF28132A, 0xFF120A16, 0x44FB923C,
                    0xCC221329, 0x55FDBA74, 0xFFFB923C,
                    0xFFFFF7ED, 0xFFFDBA74, 0xFFC4B5FD, 0x33120816),
            // 3: Saf Siyah (AMOLED Pure Black)
            new ThemePalette(
                    0xFF000000, 0xFF05070B, 0xFF000000, 0x26A78BFA,
                    0xDD0D1117, 0x4494A3B8, 0xFFA78BFA,
                    0xFFFFFFFF, 0xFFC4B5FD, 0xFF94A3B8, 0x44161B22),
            // 4: Okyanus Derinliği (Deep Teal)
            new ThemePalette(
                    0xFF04101A, 0xFF0B2538, 0xFF05131E, 0x442DD4BF,
                    0xCC0B2030, 0x552DD4BF, 0xFF2DD4BF,
                    0xFFF0FDFA, 0xFF5EEAD4, 0xFF94A3B8, 0x33041018)
    };

    public static int[] getScreenSize(Context context) {
        int width = 1080;
        int height = 2400;
        try {
            WindowManager wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
            if (wm != null) {
                if (Build.VERSION.SDK_INT >= 30) {
                    WindowMetrics metrics = wm.getMaximumWindowMetrics();
                    Rect bounds = metrics.getBounds();
                    if (bounds.width() > 0 && bounds.height() > 0) {
                        width = bounds.width();
                        height = bounds.height();
                    }
                } else {
                    DisplayMetrics dm = new DisplayMetrics();
                    wm.getDefaultDisplay().getRealMetrics(dm);
                    if (dm.widthPixels > 0 && dm.heightPixels > 0) {
                        width = dm.widthPixels;
                        height = dm.heightPixels;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        // Ensure portrait orientation for lock screen wallpaper
        if (width > height) {
            int tmp = width;
            width = height;
            height = tmp;
        }
        return new int[]{width, height};
    }

    public static Bitmap renderBitmap(
            WordEntry word,
            WordRepository repo,
            int width,
            int height,
            boolean drawMockClock) {

        int themeIdx = repo.getThemeIndex();
        if (themeIdx == WordRepository.THEME_RANDOM) {
            int hash = Math.abs((word.key + repo.getTotalShownCount()).hashCode());
            themeIdx = hash % PALETTES.length;
        }
        if (themeIdx < 0 || themeIdx >= PALETTES.length) {
            themeIdx = 0;
        }
        ThemePalette p = PALETTES[themeIdx];

        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);

        float scale = width / 1080f;

        // 1. Background multi-stop vertical gradient
        Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bgPaint.setShader(new LinearGradient(
                0f, 0f, width * 0.2f, height,
                new int[]{p.bgTop, p.bgMid, p.bgBottom},
                new float[]{0f, 0.52f, 1f},
                Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, width, height, bgPaint);

        // 2. Ambient radial glows for depth
        Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        float glowX1 = width * 0.82f;
        float glowY1 = height * 0.36f;
        glowPaint.setShader(new RadialGradient(
                glowX1, glowY1, width * 0.72f,
                p.glowColor, Color.TRANSPARENT, Shader.TileMode.CLAMP));
        canvas.drawCircle(glowX1, glowY1, width * 0.72f, glowPaint);

        Paint glowPaint2 = new Paint(Paint.ANTI_ALIAS_FLAG);
        float glowX2 = width * 0.16f;
        float glowY2 = height * 0.72f;
        glowPaint2.setShader(new RadialGradient(
                glowX2, glowY2, width * 0.62f,
                (p.glowColor & 0x00FFFFFF) | 0x26000000, Color.TRANSPARENT, Shader.TileMode.CLAMP));
        canvas.drawCircle(glowX2, glowY2, width * 0.62f, glowPaint2);

        // Subtle decorative dots / grid accents in background
        Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        dotPaint.setColor((p.accent & 0x00FFFFFF) | 0x16000000);
        float step = 76f * scale;
        for (float y = height * 0.34f; y < height * 0.84f; y += step) {
            for (float x = 54f * scale; x < width - 40f * scale; x += step) {
                canvas.drawCircle(x, y, 2.2f * scale, dotPaint);
            }
        }

        // Optional mock lock-screen clock ONLY for in-app preview
        if (drawMockClock) {
            Paint clockPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            clockPaint.setColor(0xDDF8FAFC);
            clockPaint.setTextAlign(Paint.Align.CENTER);
            clockPaint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
            clockPaint.setTextSize(156f * scale);
            canvas.drawText("09:41", width / 2f, height * 0.205f, clockPaint);

            Paint datePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            datePaint.setColor(0x99E2E8F0);
            datePaint.setTextAlign(Paint.Align.CENTER);
            datePaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            datePaint.setTextSize(38f * scale);
            canvas.drawText("Çarşamba, 23 Aralık", width / 2f, height * 0.245f, datePaint);
        }

        // 3. Measure all dynamic card content so the glass card wraps snugly and cleanly
        float cardMarginX = 76f * scale;
        float cardWidth = width - (2f * cardMarginX);
        float innerPadX = 64f * scale;
        float innerPadTop = 58f * scale;
        float innerPadBottom = 50f * scale;
        float contentWidth = cardWidth - (2f * innerPadX);

        boolean showIpa = repo.isShowIpa() && !word.ipa.isEmpty();
        boolean showEx = repo.isShowExample() && !word.exEn.isEmpty();

        // Badge paint
        Paint badgeTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        badgeTextPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        badgeTextPaint.setTextSize(30f * scale);
        badgeTextPaint.setLetterSpacing(0.06f);
        String badgeLabel = word.pos.isEmpty()
                ? word.level
                : word.level + "  •  " + word.pos.toUpperCase(new Locale("tr", "TR"));
        float badgeTextW = badgeTextPaint.measureText(badgeLabel);
        float badgePadX = 30f * scale;
        float badgeHeight = 56f * scale;
        float badgeWidth = Math.min(contentWidth, badgeTextW + 2f * badgePadX);

        // English word paint (auto-scaled so long words never clip)
        Paint enPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        enPaint.setColor(p.enText);
        enPaint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        enPaint.setTextAlign(Paint.Align.CENTER);
        float enSize = 96f * scale;
        enPaint.setTextSize(enSize);
        while (enPaint.measureText(word.en) > contentWidth && enSize > 48f * scale) {
            enSize -= 4f * scale;
            enPaint.setTextSize(enSize);
        }
        Paint.FontMetrics enFm = enPaint.getFontMetrics();
        float enHeight = enFm.descent - enFm.ascent;

        // IPA paint
        Paint ipaPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        ipaPaint.setColor(p.mutedText);
        ipaPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        ipaPaint.setTextAlign(Paint.Align.CENTER);
        ipaPaint.setTextSize(36f * scale);
        float ipaHeight = showIpa ? (48f * scale) : 0f;

        // Turkish translation (StaticLayout for graceful multi-line wrapping)
        TextPaint trPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        trPaint.setColor(p.trText);
        trPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        trPaint.setTextSize(54f * scale);
        StaticLayout trLayout = StaticLayout.Builder
                .obtain(word.tr, 0, word.tr.length(), trPaint, (int) contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(10f * scale, 1.0f)
                .setIncludePad(false)
                .build();

        // Optional example box layouts
        StaticLayout exEnLayout = null;
        StaticLayout exTrLayout = null;
        float exBoxPadX = 36f * scale;
        float exBoxPadY = 28f * scale;
        float exBoxHeight = 0f;
        if (showEx) {
            int exWidth = Math.max(100, (int) (contentWidth - 2f * exBoxPadX));

            TextPaint exEnPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            exEnPaint.setColor(0xEEF1F5F9);
            exEnPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            exEnPaint.setTextSize(34f * scale);
            String quotedEn = "“" + word.exEn + "”";
            exEnLayout = StaticLayout.Builder
                    .obtain(quotedEn, 0, quotedEn.length(), exEnPaint, exWidth)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setLineSpacing(8f * scale, 1.0f)
                    .setIncludePad(false)
                    .build();

            float exTrH = 0f;
            if (!word.exTr.isEmpty()) {
                TextPaint exTrPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
                exTrPaint.setColor(p.mutedText);
                exTrPaint.setTypeface(Typeface.create("sans-serif", Typeface.ITALIC));
                exTrPaint.setTextSize(30f * scale);
                exTrLayout = StaticLayout.Builder
                        .obtain(word.exTr, 0, word.exTr.length(), exTrPaint, exWidth)
                        .setAlignment(Layout.Alignment.ALIGN_CENTER)
                        .setLineSpacing(6f * scale, 1.0f)
                        .setIncludePad(false)
                        .build();
                exTrH = 16f * scale + exTrLayout.getHeight();
            }
            exBoxHeight = exBoxPadY + exEnLayout.getHeight() + exTrH + exBoxPadY;
        }

        // Spacing between elements inside card
        float gapAfterBadge = 42f * scale;
        float gapAfterEn = showIpa ? (14f * scale) : (32f * scale);
        float gapAfterIpa = showIpa ? (34f * scale) : 0f;
        float dividerHeight = 6f * scale;
        float gapAfterDivider = 36f * scale;
        float gapAfterTr = showEx ? (44f * scale) : (38f * scale);
        float gapAfterEx = showEx ? (34f * scale) : 0f;
        float footerHeight = 32f * scale;

        float totalCardHeight = innerPadTop
                + badgeHeight
                + gapAfterBadge
                + enHeight
                + gapAfterEn
                + ipaHeight
                + gapAfterIpa
                + dividerHeight
                + gapAfterDivider
                + trLayout.getHeight()
                + gapAfterTr
                + exBoxHeight
                + gapAfterEx
                + footerHeight
                + innerPadBottom;

        // 4. Vertical positioning respecting top lock screen clock and bottom fingerprint icon
        float centerRatio;
        int posSetting = repo.getVerticalPosition();
        if (posSetting == WordRepository.POS_UPPER_MID) {
            centerRatio = 0.48f;
        } else if (posSetting == WordRepository.POS_LOWER_MID) {
            centerRatio = 0.65f;
        } else {
            centerRatio = 0.565f;
        }

        float cardTop = (height * centerRatio) - (totalCardHeight / 2f);
        float minTop = height * 0.285f;
        float maxBottom = height * 0.875f;
        if (cardTop < minTop) cardTop = minTop;
        if (cardTop + totalCardHeight > maxBottom) {
            cardTop = Math.max(minTop, maxBottom - totalCardHeight);
        }

        RectF cardRect = new RectF(cardMarginX, cardTop, width - cardMarginX, cardTop + totalCardHeight);
        float cardRadius = 48f * scale;

        // Soft drop shadow behind card
        Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        shadowPaint.setColor(0x55000000);
        shadowPaint.setShadowLayer(42f * scale, 0f, 18f * scale, 0x88000000);
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, shadowPaint);

        // Card fill
        Paint cardFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        cardFillPaint.setColor(p.cardFill);
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardFillPaint);

        // Top subtle highlight bar inside card
        Paint cardBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        cardBorderPaint.setStyle(Paint.Style.STROKE);
        cardBorderPaint.setStrokeWidth(2.6f * scale);
        cardBorderPaint.setColor(p.cardBorder);
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardBorderPaint);

        // 5. Draw content top-to-bottom inside card
        float centerX = width / 2f;
        float cursorY = cardTop + innerPadTop;

        // Level + POS Pill Badge
        int badgeColor = getLevelAccent(word.level, p.accent);
        RectF badgeRect = new RectF(
                centerX - badgeWidth / 2f,
                cursorY,
                centerX + badgeWidth / 2f,
                cursorY + badgeHeight);
        Paint badgeBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        badgeBgPaint.setColor((badgeColor & 0x00FFFFFF) | 0x29000000);
        canvas.drawRoundRect(badgeRect, badgeHeight / 2f, badgeHeight / 2f, badgeBgPaint);

        Paint badgeStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        badgeStrokePaint.setStyle(Paint.Style.STROKE);
        badgeStrokePaint.setStrokeWidth(1.8f * scale);
        badgeStrokePaint.setColor((badgeColor & 0x00FFFFFF) | 0x88000000);
        canvas.drawRoundRect(badgeRect, badgeHeight / 2f, badgeHeight / 2f, badgeStrokePaint);

        badgeTextPaint.setColor(badgeColor);
        badgeTextPaint.setTextAlign(Paint.Align.CENTER);
        Paint.FontMetrics bFm = badgeTextPaint.getFontMetrics();
        float badgeTextY = badgeRect.centerY() - (bFm.ascent + bFm.descent) / 2f;
        canvas.drawText(badgeLabel, centerX, badgeTextY, badgeTextPaint);

        cursorY += badgeHeight + gapAfterBadge;

        // English Word
        float enBaseline = cursorY - enFm.ascent;
        canvas.drawText(word.en, centerX, enBaseline, enPaint);
        cursorY += enHeight + gapAfterEn;

        // IPA Pronunciation
        if (showIpa) {
            Paint.FontMetrics iFm = ipaPaint.getFontMetrics();
            float ipaBaseline = cursorY - iFm.ascent;
            canvas.drawText(word.ipa, centerX, ipaBaseline, ipaPaint);
            cursorY += ipaHeight + gapAfterIpa;
        }

        // Accent Divider Pill
        float divWidth = 148f * scale;
        RectF divRect = new RectF(
                centerX - divWidth / 2f,
                cursorY,
                centerX + divWidth / 2f,
                cursorY + dividerHeight);
        Paint divPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        divPaint.setColor(p.accent);
        canvas.drawRoundRect(divRect, dividerHeight / 2f, dividerHeight / 2f, divPaint);
        cursorY += dividerHeight + gapAfterDivider;

        // Turkish Translation
        canvas.save();
        canvas.translate(cardMarginX + innerPadX, cursorY);
        trLayout.draw(canvas);
        canvas.restore();
        cursorY += trLayout.getHeight() + gapAfterTr;

        // Example Sentence Box
        if (showEx && exEnLayout != null) {
            RectF exRect = new RectF(
                    cardMarginX + innerPadX,
                    cursorY,
                    width - cardMarginX - innerPadX,
                    cursorY + exBoxHeight);
            Paint exBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            exBgPaint.setColor(p.exampleBoxFill);
            canvas.drawRoundRect(exRect, 28f * scale, 28f * scale, exBgPaint);

            Paint exBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            exBorderPaint.setStyle(Paint.Style.STROKE);
            exBorderPaint.setStrokeWidth(1.5f * scale);
            exBorderPaint.setColor(0x22FFFFFF);
            canvas.drawRoundRect(exRect, 28f * scale, 28f * scale, exBorderPaint);

            float exY = cursorY + exBoxPadY;
            canvas.save();
            canvas.translate(exRect.left + exBoxPadX, exY);
            exEnLayout.draw(canvas);
            canvas.restore();

            if (exTrLayout != null) {
                float exTrY = exY + exEnLayout.getHeight() + 16f * scale;
                canvas.save();
                canvas.translate(exRect.left + exBoxPadX, exTrY);
                exTrLayout.draw(canvas);
                canvas.restore();
            }

            cursorY += exBoxHeight + gapAfterEx;
        }

        // Subtle Footer
        Paint footerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        footerPaint.setColor((p.mutedText & 0x00FFFFFF) | 0xAA000000);
        footerPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        footerPaint.setTextSize(26f * scale);
        footerPaint.setTextAlign(Paint.Align.CENTER);
        String footerText = "KelimeKilit  •  " + repo.getSeenInActivePoolCount() + " / " + repo.getTotalPoolSize();
        canvas.drawText(footerText, centerX, cursorY + 24f * scale, footerPaint);

        return bitmap;
    }

    public static int getLevelAccent(String level, int fallbackAccent) {
        if ("A1-A2".equals(level)) return 0xFF34D399;    // Emerald
        if ("B1-B2".equals(level)) return 0xFF38BDF8;    // Sky Blue
        if ("C1-C2".equals(level)) return 0xFFC084FC;    // Purple
        if ("Phrasal".equals(level)) return 0xFFFBBF24;  // Amber Gold
        if ("İş & Tek".equals(level)) return 0xFF2DD4BF; // Bright Teal
        if ("Özel".equals(level)) return 0xFFFB7185;     // Rose
        return fallbackAccent;
    }

    public static boolean applyWallpaper(Context context, WordEntry word, WordRepository repo) {
        int[] size = getScreenSize(context);
        Bitmap bmp = null;
        try {
            bmp = renderBitmap(word, repo, size[0], size[1], false);
            WallpaperManager wm = WallpaperManager.getInstance(context);
            int flags = WallpaperManager.FLAG_LOCK;
            if (repo.getTargetMode() == WordRepository.TARGET_LOCK_AND_HOME) {
                flags = WallpaperManager.FLAG_LOCK | WallpaperManager.FLAG_SYSTEM;
            }
            wm.setBitmap(bmp, null, true, flags);
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            if (bmp != null && !bmp.isRecycled()) {
                bmp.recycle();
            }
        }
    }
}
