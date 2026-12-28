package com.kebunrpg.game;

/** Jembatan antara logika game dan LibGDX. Koordinat: (0,0) di kiri atas. */
public interface Gfx {
    void img(String name, int sx, int sy, int sw, int sh, float x, float y, float w, float h);
    int[] size(String name);
    void rect(float x, float y, float w, float h, int rgb, float alpha);
    void text(String s, float x, float y, float scale, int rgb);
    float textWidth(String s, float scale);
    void sound(String name);
    void music(String name);
    String load();
    void save(String data);
    /** Lokasi file cadangan di penyimpanan HP, atau null kalau belum diizinkan. */
    String backupPath();
    void askStorage();
}
