package com.kelimekilit.app;

import android.content.Context;
import android.speech.tts.TextToSpeech;

import java.util.Locale;

public class SpeechHelper implements TextToSpeech.OnInitListener {

    private TextToSpeech tts;
    private volatile boolean ready = false;
    private volatile String pendingText = null;

    public SpeechHelper(Context context) {
        try {
            tts = new TextToSpeech(context.getApplicationContext(), this);
        } catch (Exception ignored) {
            tts = null;
        }
    }

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS && tts != null) {
            int res = tts.setLanguage(Locale.US);
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(Locale.ENGLISH);
            }
            tts.setSpeechRate(0.92f);
            ready = true;
            String toSpeak = pendingText;
            pendingText = null;
            if (toSpeak != null && !toSpeak.isEmpty()) {
                speakInternal(toSpeak);
            }
        }
    }

    public void speak(String text) {
        if (text == null || text.trim().isEmpty() || tts == null) return;
        if (!ready) {
            pendingText = text.trim();
            return;
        }
        speakInternal(text.trim());
    }

    private void speakInternal(String text) {
        try {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "kelimekilit_" + System.currentTimeMillis());
        } catch (Exception ignored) {
        }
    }

    public void shutdown() {
        ready = false;
        pendingText = null;
        if (tts != null) {
            try {
                tts.stop();
                tts.shutdown();
            } catch (Exception ignored) {
            }
            tts = null;
        }
    }
}
