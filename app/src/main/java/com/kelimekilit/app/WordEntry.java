package com.kelimekilit.app;

public class WordEntry {
    public final String key;
    public final String en;
    public final String tr;
    public final String ipa;
    public final String pos;
    public final String level;
    public final String exEn;
    public final String exTr;
    public final boolean isCustom;

    public WordEntry(
            String key,
            String en,
            String tr,
            String ipa,
            String pos,
            String level,
            String exEn,
            String exTr,
            boolean isCustom) {
        this.key = key;
        this.en = en;
        this.tr = tr;
        this.ipa = ipa != null ? ipa : "";
        this.pos = pos != null ? pos : "";
        this.level = level != null ? level : "Özel";
        this.exEn = exEn != null ? exEn : "";
        this.exTr = exTr != null ? exTr : "";
        this.isCustom = isCustom;
    }
}
