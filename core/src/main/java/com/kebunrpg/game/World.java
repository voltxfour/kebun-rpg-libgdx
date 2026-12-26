package com.kebunrpg.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Satu peta: ubin, benda, dan pintu keluar. */
final class World {
    static final int T = 16;
    static final char GRASS = '.', PATH = '=', WATER = '~', FENCE = '#', FIELD = 'f', FLOOR = ',', WALL = 'W';

    static final class Thing {
        final String type, sprite;
        float x, y;            // pojok kiri atas gambar (piksel dunia)
        int w, h;              // ukuran gambar
        float bx, by, bw, bh;  // kotak tabrakan
        int hp = 3;
        boolean solid = true, gone;
        Thing(String type, String sprite, float x, float y, int w, int h) {
            this.type = type; this.sprite = sprite; this.x = x; this.y = y; this.w = w; this.h = h;
            bx = x; by = y + h * 0.55f; bw = w; bh = h * 0.45f;
        }
        Thing box(float ox, float oy, float ww, float hh) { bx = x + ox; by = y + oy; bw = ww; bh = hh; return this; }
    }

    static final class Exit {
        final int x, y, w, h; final String to; final float tx, ty;
        Exit(int x, int y, int w, int h, String to, float tx, float ty) {
            this.x = x; this.y = y; this.w = w; this.h = h; this.to = to; this.tx = tx; this.ty = ty;
        }
    }

    final String name, title;
    final int cols, rows;
    final char[][] tile;
    final List<Thing> things = new ArrayList<>();
    final List<Exit> exits = new ArrayList<>();
    final List<String> spawns = new ArrayList<>(); // "jenis,kolom,baris"
    boolean cave;

    private World(String name, String title, int cols, int rows, char base) {
        this.name = name; this.title = title; this.cols = cols; this.rows = rows;
        tile = new char[cols][rows];
        fill(0, 0, cols, rows, base);
    }

    private void fill(int x, int y, int w, int h, char c) {
        for (int i = x; i < x + w; i++)
            for (int j = y; j < y + h; j++)
                if (i >= 0 && j >= 0 && i < cols && j < rows) tile[i][j] = c;
    }

    char at(int c, int r) { return (c < 0 || r < 0 || c >= cols || r >= rows) ? WALL : tile[c][r]; }

    private Thing add(String type, String sprite, int col, int row, int w, int h) {
        Thing t = new Thing(type, sprite, col * T, row * T, w, h);
        things.add(t);
        return t;
    }

    private void tree(int col, int row) {
        Thing t = new Thing("tree", (col + row) % 3 == 0 ? "tree_oak" : "tree_pine", col * T - 8, row * T - 32, 32, 48);
        t.box(10, 36, 12, 11);
        things.add(t);
    }

    private void border(int gapTopFrom, int gapTopTo, int gapBottomFrom, int gapBottomTo, int gapLeftY, int gapRightY) {
        for (int c = 0; c < cols; c += 2) {
            if (c + 1 < gapTopFrom || c > gapTopTo) tree(c, 1);
            if (c + 1 < gapBottomFrom || c > gapBottomTo) tree(c, rows - 1);
        }
        for (int r = 3; r < rows - 2; r += 2) {
            if (gapLeftY < 0 || r < gapLeftY - 1 || r > gapLeftY + 3) tree(0, r);
            if (gapRightY < 0 || r < gapRightY - 1 || r > gapRightY + 3) tree(cols - 1, r);
        }
    }

    private void decorate(Random rnd, int count) {
        for (int i = 0; i < count; i++) {
            int c = 2 + rnd.nextInt(cols - 4), r = 2 + rnd.nextInt(rows - 4);
            if (at(c, r) != GRASS) continue;
            String s = rnd.nextBoolean() ? "flowers" : "tall_grass";
            add("deco", s, c, r, 16, 16).solid = false;
        }
    }

    private void rocks(Random rnd, int count, String ore) {
        for (int i = 0; i < count * 8 && count > 0; i++) {
            int c = 3 + rnd.nextInt(cols - 6), r = 4 + rnd.nextInt(rows - 8);
            if ((at(c, r) != GRASS && at(c, r) != FLOOR) || occupied(c, r)) continue;
            add(ore == null ? "rock" : ore, ore == null ? "rock_small" : ore, c, r, 16, 16).box(2, 6, 12, 9);
            count--;
        }
    }

    boolean occupied(int c, int r) {
        float x = c * T + 8, y = r * T + 8;
        for (Thing t : things)
            if (!t.gone && x >= t.x - 8 && x <= t.x + t.w + 8 && y >= t.y - 8 && y <= t.y + t.h + 8) return true;
        return false;
    }

    static World create(String name, int day) {
        Random rnd = new Random(name.hashCode() * 31L + day);
        World w;
        switch (name) {
            case "village": {
                w = new World(name, "Desa", 36, 24, GRASS);
                w.fill(0, 12, 30, 3, PATH);
                w.fill(16, 6, 3, 14, PATH);
                w.fill(26, 16, 8, 5, WATER);
                w.border(-9, -9, -9, -9, 12, -1);
                w.add("house", "house", 4, 4, 80, 80).box(4, 40, 72, 36);
                w.add("house2", "barn", 27, 4, 80, 72).box(4, 34, 72, 34);
                w.add("shop", "shop_stall", 19, 7, 64, 56).box(2, 28, 60, 24);
                w.add("merchant", "npc_merchant", 21, 8, 16, 16).solid = false;
                w.add("farmer", "npc_farmer", 13, 10, 16, 16).box(2, 8, 12, 8);
                w.add("girl", "npc_girl", 12, 17, 16, 16).box(2, 8, 12, 8);
                w.add("well", "well", 14, 16, 24, 32).box(2, 16, 20, 15);
                w.add("deco", "signpost", 3, 11, 16, 16).solid = false;
                w.exits.add(new Exit(0, 12, 1, 3, "farm", 38 * T, 13 * T));
                w.decorate(rnd, 60);
                break;
            }
            case "forest": {
                w = new World(name, "Hutan", 40, 30, GRASS);
                w.fill(18, 0, 3, 30, PATH);
                w.fill(4, 6, 7, 5, WATER);
                w.border(18, 20, 18, 20, -1, -1);
                for (int i = 0; i < 70; i++) {
                    int c = 3 + rnd.nextInt(34), r = 5 + rnd.nextInt(22);
                    if (w.at(c, r) == GRASS && Math.abs(c - 19) > 3 && !w.occupied(c, r)) w.tree(c, r);
                }
                w.rocks(rnd, 9, null);
                w.add("cavedoor", "cave_entrance", 18, 0, 64, 48).box(0, 0, 8, 30).solid = false;
                w.exits.add(new Exit(18, 29, 3, 1, "farm", 19 * T, 2 * T));
                w.exits.add(new Exit(18, 0, 3, 2, "cave1", 12 * T, 16 * T));
                w.decorate(rnd, 80);
                for (int i = 0; i < 6; i++) w.spawns.add("slime_green," + (5 + rnd.nextInt(30)) + "," + (5 + rnd.nextInt(18)));
                for (int i = 0; i < 3; i++) w.spawns.add("slime_blue," + (5 + rnd.nextInt(30)) + "," + (5 + rnd.nextInt(10)));
                for (int i = 0; i < 2; i++) w.spawns.add("mushroom," + (23 + rnd.nextInt(12)) + "," + (6 + rnd.nextInt(14)));
                break;
            }
            case "cave1":
            case "cave2": {
                boolean first = name.equals("cave1");
                w = new World(name, first ? "Gua Lantai 1" : "Gua Lantai 2", 26, 20, FLOOR);
                w.cave = true;
                w.fill(0, 0, 26, 2, WALL); w.fill(0, 18, 26, 2, WALL); w.fill(0, 0, 2, 20, WALL); w.fill(24, 0, 2, 20, WALL);
                w.fill(7, 7, 3, 3, WALL); w.fill(16, 7, 3, 3, WALL);
                w.fill(11, 18, 3, 2, FLOOR);
                w.add("torch", "torch", 9, 1, 16, 24).solid = false;
                w.add("torch", "torch", 15, 1, 16, 24).solid = false;
                w.exits.add(new Exit(11, 19, 3, 1, first ? "forest" : "cave1", first ? 19 * T : 12 * T, first ? 3 * T : 3 * T));
                w.add("deco", "stairs", 12, 1, 16, 16).solid = false;
                w.exits.add(new Exit(12, 1, 1, 2, first ? "cave2" : "cave3", 12 * T, 16 * T));
                w.rocks(rnd, 5, null);
                w.rocks(rnd, 5, first ? "ore_copper" : "ore_iron");
                if (!first) w.rocks(rnd, 2, "ore_gold");
                for (int i = 0; i < (first ? 4 : 5); i++) w.spawns.add("bat," + (4 + rnd.nextInt(18)) + "," + (3 + rnd.nextInt(8)));
                for (int i = 0; i < 3; i++) w.spawns.add((first ? "slime_blue," : "slime_red,") + (4 + rnd.nextInt(18)) + "," + (11 + rnd.nextInt(3)));
                break;
            }
            case "cave3": {
                w = new World(name, "Sarang Raja Slime", 26, 20, FLOOR);
                w.cave = true;
                w.fill(0, 0, 26, 2, WALL); w.fill(0, 18, 26, 2, WALL); w.fill(0, 0, 2, 20, WALL); w.fill(24, 0, 2, 20, WALL);
                w.fill(11, 18, 3, 2, FLOOR);
                for (int c = 5; c <= 20; c += 5) w.add("torch", "torch", c, 1, 16, 24).solid = false;
                w.add("chest", "chest", 12, 3, 16, 16).box(1, 6, 14, 9);
                w.exits.add(new Exit(11, 19, 3, 1, "cave2", 12 * T, 4 * T));
                w.spawns.add("boss_slime,12,7");
                break;
            }
            default: {
                w = new World("farm", "Kebunku", 40, 28, GRASS);
                w.fill(14, 12, 26, 3, PATH);
                w.fill(18, 0, 3, 14, PATH);
                w.fill(8, 10, 12, 3, PATH);
                w.fill(4, 16, 16, 7, FIELD);
                w.fill(30, 18, 6, 4, WATER);
                for (int c = 3; c <= 20; c++) { w.tile[c][15] = FENCE; w.tile[c][23] = FENCE; }
                for (int r = 15; r <= 23; r++) { w.tile[3][r] = FENCE; w.tile[20][r] = FENCE; }
                w.fill(11, 15, 2, 1, GRASS);
                w.border(18, 20, -9, -9, -1, 12);
                w.add("home", "house", 7, 5, 80, 80).box(4, 40, 72, 36);
                w.add("shipping", "shipping_box", 14, 10, 24, 20).box(0, 6, 24, 13);
                w.add("well", "well", 24, 7, 24, 32).box(2, 16, 20, 15);
                w.add("deco", "signpost", 22, 11, 16, 16).solid = false;
                w.exits.add(new Exit(39, 12, 1, 3, "village", 2 * T, 13 * T));
                w.exits.add(new Exit(18, 0, 3, 1, "forest", 19 * T, 27 * T));
                w.decorate(rnd, 90);
                break;
            }
        }
        return w;
    }
}
