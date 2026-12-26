package com.kebunrpg.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;

/** Semua kemajuan pemain yang disimpan. */
final class Data {
    static final int COLS = 11, ROWS = 7;
    static final int GRASS = 0, TILLED = 1, PLANTED = 2;

    int hp = 100, energy = 100, gold = 20, day = 1;
    float time = 0f;               // detik sejak jam 06.00
    int carrotSeed = 8, turnipSeed = 0, carrot = 0, turnip = 0, egg = 0, milk = 0, potion = 1;
    int sword = 1, quest = 0, harvested = 0, kills = 0;
    boolean bossDead = false, collectedToday = false;
    int map = 0;
    float x = 150, y = 180;
    final int[][] plot = new int[COLS][ROWS];
    final int[][] kind = new int[COLS][ROWS];      // 0 wortel, 1 lobak
    final float[][] grow = new float[COLS][ROWS];
    final boolean[][] wet = new boolean[COLS][ROWS];

    static float growTime(int kind) { return kind == 0 ? 25f : 45f; }

    boolean ripe(int c, int r) {
        return plot[c][r] == PLANTED && grow[c][r] >= growTime(kind[c][r]);
    }

    private static Preferences prefs() { return Gdx.app.getPreferences("kebunrpg-v2"); }

    static boolean exists() { return prefs().getBoolean("ada", false); }

    void save() {
        Preferences p = prefs();
        p.putBoolean("ada", true);
        String[] names = {"hp", "energy", "gold", "day", "carrotSeed", "turnipSeed", "carrot", "turnip", "egg",
                "milk", "potion", "sword", "quest", "harvested", "kills", "map"};
        int[] v = {hp, energy, gold, day, carrotSeed, turnipSeed, carrot, turnip, egg,
                milk, potion, sword, quest, harvested, kills, map};
        for (int i = 0; i < names.length; i++) p.putInteger(names[i], v[i]);
        p.putBoolean("bossDead", bossDead);
        p.putBoolean("collected", collectedToday);
        p.putFloat("time", time);
        p.putFloat("x", x);
        p.putFloat("y", y);
        for (int c = 0; c < COLS; c++) {
            for (int r = 0; r < ROWS; r++) {
                String k = c + "_" + r;
                p.putInteger("p" + k, plot[c][r]);
                p.putInteger("k" + k, kind[c][r]);
                p.putFloat("g" + k, grow[c][r]);
                p.putBoolean("w" + k, wet[c][r]);
            }
        }
        p.flush();
    }

    static Data load() {
        Preferences p = prefs();
        Data d = new Data();
        d.hp = p.getInteger("hp", 100);
        d.energy = p.getInteger("energy", 100);
        d.gold = p.getInteger("gold", 20);
        d.day = p.getInteger("day", 1);
        d.carrotSeed = p.getInteger("carrotSeed", 8);
        d.turnipSeed = p.getInteger("turnipSeed", 0);
        d.carrot = p.getInteger("carrot", 0);
        d.turnip = p.getInteger("turnip", 0);
        d.egg = p.getInteger("egg", 0);
        d.milk = p.getInteger("milk", 0);
        d.potion = p.getInteger("potion", 1);
        d.sword = p.getInteger("sword", 1);
        d.quest = p.getInteger("quest", 0);
        d.harvested = p.getInteger("harvested", 0);
        d.kills = p.getInteger("kills", 0);
        d.map = p.getInteger("map", 0);
        d.bossDead = p.getBoolean("bossDead", false);
        d.collectedToday = p.getBoolean("collected", false);
        d.time = p.getFloat("time", 0f);
        d.x = p.getFloat("x", 150);
        d.y = p.getFloat("y", 180);
        for (int c = 0; c < COLS; c++) {
            for (int r = 0; r < ROWS; r++) {
                String k = c + "_" + r;
                d.plot[c][r] = p.getInteger("p" + k, 0);
                d.kind[c][r] = p.getInteger("k" + k, 0);
                d.grow[c][r] = p.getFloat("g" + k, 0f);
                d.wet[c][r] = p.getBoolean("w" + k, false);
            }
        }
        return d;
    }
}
