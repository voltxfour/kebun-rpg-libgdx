package com.kebunrpg.game;

/** Akses folder "kebun" di penyimpanan internal HP, diisi oleh sisi Android. */
public interface Storage {
    java.io.File folder();
    boolean allowed();
    void ask();
}
