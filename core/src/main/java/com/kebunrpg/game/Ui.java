package com.kebunrpg.game;

import java.util.ArrayList;
import java.util.List;

/** HUD, minimap, gambar dunia, serta kerangka menu dan kisi barang. */
final class Ui {
    static final int T = World.T;

    static final class Button {
        final String label; final Runnable act; float x, y, w, h; String icon, count; boolean on;
        Button(String label, Runnable act) { this.label = label; this.act = act; }
    }

    /** Satu kotak di layar kisi (tas, peti, toko, ...). */
    static final class Cell {
        final String key, icon, count, name, desc;
        final List<Button> actions = new ArrayList<>();
        Cell(String key, String icon, String count, String name, String desc) {
            this.key = key; this.icon = icon; this.count = count; this.name = name; this.desc = desc;
        }
        Cell act(String label, Runnable r) { actions.add(new Button(label, r)); return this; }
    }

    interface Cells { List<Cell> get(int tab); }

    private static final class Grid {
        String title; String[] tabs; Cells cells; int tab, page; String selected, note;
    }

    final Game m;
    final Gfx g;
    String screen = "title"; // title, play, menu
    private String title = "";
    private List<String> text = new ArrayList<>();
    private final List<Button> fixed = new ArrayList<>();
    final List<Button> buttons = new ArrayList<>();
    private Grid grid;
    private Cell chosen;
    private int pages = 1;
    private float camX, camY;

    Ui(Game m) { this.m = m; this.g = m.g; }

    // ------------------------------------------------------------ menu
    void menu(String t, List<String> lines, Button... b) {
        screen = "menu";
        grid = null;
        title = t; text = lines;
        fixed.clear();
        for (Button x : b) fixed.add(x);
        layout();
    }

    void talk(String t, String... lines) {
        List<String> l = new ArrayList<>();
        for (String s : lines) l.add(s);
        menu(t, l, new Button("OK", this::close));
    }

    void grid(String t, String[] tabs, int tab, String note, Cells cells) {
        screen = "menu";
        m.toastTime = 0;
        grid = new Grid();
        grid.title = t; grid.tabs = tabs; grid.tab = tab; grid.note = note; grid.cells = cells;
        layout();
    }

    void note(String s) { if (grid != null) grid.note = s; }

    void close() { screen = "play"; grid = null; fixed.clear(); buttons.clear(); m.actionCooldown = 0.3f; }

    void openTitle() {
        screen = "title";
        grid = null;
        m.started = false;
        fixed.clear();
        layout();
    }

    void back() {
        if (screen.equals("play")) Menus.pause(m);
        else if (screen.equals("menu")) { if (m.started) close(); else openTitle(); }
    }

    /** Susun ulang posisi tombol; dipanggil tiap frame selama menu terbuka. */
    void layout() {
        if (screen.equals("play")) return;
        buttons.clear();
        if (screen.equals("title")) {
            if (g.load() != null) buttons.add(new Button("Lanjutkan", () -> { if (!m.loadGame()) m.newGame(); }));
            buttons.add(new Button("Main Baru", () -> {
                if (g.load() == null) m.newGame();
                else menu("Hapus simpanan?", Menus.list("Progres lama akan hilang."),
                        new Button("Ya, mulai baru", m::newGame), new Button("Batal", this::openTitle));
            }));
            if (g.backupPath() == null) buttons.add(new Button("Izinkan penyimpanan (/kebun)", g::askStorage));
            stack(m.vh * 0.52f);
        } else if (grid != null) {
            layoutGrid();
        } else {
            buttons.addAll(fixed);
            stack(44 + text.size() * 12);
        }
    }

    private void stack(float y) {
        float w = 210, h = 22;
        float gap = buttons.size() > 5 ? 2 : 4;
        if (y + buttons.size() * (h + gap) > m.vh - 4) h = (m.vh - 4 - y) / buttons.size() - gap;
        for (Button b : buttons) {
            b.x = m.vw / 2 - w / 2; b.y = y; b.w = w; b.h = h;
            y += h + gap;
        }
    }

    private void put(Button b, float x, float y, float w, float h) {
        b.x = x; b.y = y; b.w = w; b.h = h;
        buttons.add(b);
    }

    private void layoutGrid() {
        final Grid gr = grid;
        float left = m.vw / 2 - 160;
        put(new Button("X", this::close), left + 300, 9, 20, 15);
        if (gr.tabs.length > 1) {
            float w = 320f / gr.tabs.length;
            for (int i = 0; i < gr.tabs.length; i++) {
                final int tab = i;
                Button b = new Button(gr.tabs[i], () -> { gr.tab = tab; gr.page = 0; gr.selected = null; layout(); });
                b.on = i == gr.tab;
                put(b, left + i * w, 28, w - 2, 15);
            }
        }
        List<Cell> cells = gr.cells.get(gr.tab);
        int per = 30;
        pages = Math.max(1, (cells.size() + per - 1) / per);
        gr.page %= pages;
        chosen = null;
        for (Cell c : cells) if (c.key.equals(gr.selected)) chosen = c;
        for (int i = 0; i < per && gr.page * per + i < cells.size(); i++) {
            final Cell c = cells.get(gr.page * per + i);
            Button b = new Button("", () -> { gr.selected = c.key; gr.note = null; layout(); });
            b.icon = c.icon; b.count = c.count; b.on = c == chosen;
            put(b, left + i % 10 * 32, 47 + i / 10 * 30, 30, 28);
        }
        if (chosen != null) {
            int n = chosen.actions.size();
            float w = 320f / Math.max(1, n);
            for (int i = 0; i < n; i++) {
                final Button a = chosen.actions.get(i);
                put(new Button(a.label, () -> { a.act.run(); if (screen.equals("menu") && grid == gr) layout(); }),
                        left + i * w, 182, w - 3, 22);
            }
        }
        if (pages > 1) put(new Button("Halaman " + (gr.page + 1) + "/" + pages + " >", () -> { gr.page = (gr.page + 1) % pages; layout(); }),
                left + 100, 208, 120, 18);
    }

    boolean tapMenu(float x, float y) {
        layout();
        for (Button b : buttons)
            if (x >= b.x && x <= b.x + b.w && y >= b.y && y <= b.y + b.h) {
                m.sound("ui_click");
                b.act.run();
                layout();
                return true;
            }
        return false;
    }

    // ------------------------------------------------------------ sentuhan HUD
    private float hotbarX() { return m.vw / 2 - 100; }

    private static boolean in(float px, float py, float x, float y, float w, float h) {
        return px >= x && px <= x + w && py >= y && py <= y + h;
    }

    boolean tapHud(float x, float y) {
        if (in(x, y, m.vw / 2 - 18, 15, 36, 22)) { Menus.pause(m); return true; }
        if (in(x, y, m.vw - 30, 56, 28, 27)) { Menus.bag(m); return true; }
        if (in(x, y, m.vw - 30, m.vh - 153, 28, 25)) { Menus.quick(m, Data.FOOD); return true; }
        if (in(x, y, m.vw - 30, m.vh - 127, 28, 25)) { Menus.quick(m, Data.DRINK); return true; }
        if (in(x, y, m.vw - 30, m.vh - 101, 28, 25)) { Menus.quick(m, Data.POTION); return true; }
        if (y > m.vh - 32 && x >= hotbarX() && x < hotbarX() + 200) {
            int i = Math.min(7, (int) ((x - hotbarX()) / 25));
            boolean again = m.tool == i;
            m.tool = i;
            m.fishState = 0;
            m.sound("ui_select");
            if (i == Game.SEED && (again || m.count("seed_" + Data.CROPS[m.seedSel]) == 0)) Menus.seeds(m);
            else m.say(i == Game.SEED ? "Benih " + Data.CROP_NAMES[m.seedSel] + " (ketuk lagi untuk ganti)" : Game.TOOL_NAMES[i]);
        }
        return false;
    }

    // ------------------------------------------------------------ gambar dunia
    private void sprite(String name, float x, float y, float w, float h) {
        int[] s = g.size(name);
        g.img(name, 0, 0, s[0], s[1], x, y, w, h);
    }

    /** Ambil satu frame dari spritesheet berukuran tetap. */
    private void frame(String name, int fw, int fh, int col, int row, float x, float y) {
        int[] s = g.size(name);
        int cols = Math.max(1, s[0] / fw), rows = Math.max(1, s[1] / fh);
        g.img(name, (col % cols) * fw, (row % rows) * fh, Math.min(fw, s[0]), Math.min(fh, s[1]), x, y, fw, fh);
    }

    private boolean same(int c, int r, char t) {
        World w = m.world;
        if (c < 0 || r < 0 || c >= w.cols || r >= w.rows) return true;
        return w.tile[c][r] == t;
    }

    private void auto(String name, int c, int r, char t, float x, float y) {
        int i = (same(c, r - 1, t) ? 1 : 0) + (same(c + 1, r, t) ? 2 : 0) + (same(c, r + 1, t) ? 4 : 0) + (same(c - 1, r, t) ? 8 : 0);
        frame(name, T, T, i % 4, i / 4, x, y);
    }

    private void tile(World w, int c, int r, float x, float y) {
        char t = w.tile[c][r];
        int v = (c * 7 + r * 13 + c * r) % 11;
        if (w.cave) {
            frame("cave_floor", T, T, v < 8 ? 0 : v - 7, 0, x, y);
            if (t == World.WALL) sprite("cave_wall", x, y, T, T);
        } else if (w.indoor) {
            if (t == World.WALL) sprite("wall_wood", x, y, T, T);
            else {
                sprite(t == World.HAY ? "floor_hay" : "floor_wood", x, y, T, T);
                if (t == World.FENCE) auto("fence_auto", c, r, t, x, y);
            }
        } else {
            frame("grass", T, T, v < 8 ? 0 : v - 7, 0, x, y);
            if (t == World.PATH) auto("path_auto", c, r, t, x, y);
            else if (t == World.WATER) auto("water_auto", c, r, t, x, y);
            else if (t == World.FENCE) auto("fence_auto", c, r, t, x, y);
            else if (t == World.FIELD) {
                Game.Plot p = m.plots.get(r * w.cols + c);
                if (p == null) g.rect(x + 1, y + 1, T - 2, T - 2, 0x6a4a28, 0.22f);
                else {
                    sprite(p.watered ? "soil_wet" : "soil_dry", x, y, T, T);
                    if (p.crop >= 0) {
                        int stage = p.growth >= p.need ? 3 : p.growth == 0 ? 0 : 1 + (p.growth * 2 - 1) / Math.max(1, p.need);
                        frame("grow_" + Data.CROPS[p.crop], T, T, stage == 3 ? 3 : Math.min(2, stage), 0, x, y - 1);
                    }
                }
            }
        }
    }

    private void drawWorld() {
        final World w = m.world;
        float vw = m.vw, vh = m.vh, time = m.time;
        float mw = w.cols * T, mh = w.rows * T;
        camX = mw <= vw ? (mw - vw) / 2 : Math.max(0, Math.min(mw - vw, m.px + 8 - vw / 2));
        camY = mh <= vh ? (mh - vh) / 2 : Math.max(0, Math.min(mh - vh, m.py + 8 - vh / 2));
        final float ox = -Math.round(camX), oy = -Math.round(camY);

        int c0 = Math.max(0, (int) (camX / T)), r0 = Math.max(0, (int) (camY / T));
        for (int c = c0; c < w.cols && c * T + ox < vw; c++)
            for (int r = r0; r < w.rows && r * T + oy < vh; r++) tile(w, c, r, c * T + ox, r * T + oy);

        // benda, monster, dan pemain diurutkan dari atas ke bawah
        List<float[]> order = new ArrayList<>();
        List<Runnable> draw = new ArrayList<>();
        for (World.Thing t : w.things) {
            if (t.gone) continue;
            float x = t.x + ox, y = t.y + oy;
            if (x > vw || y > vh || x + t.w < 0 || y + t.h < 0) continue;
            float depth = t.sprite.equals("rug") || t.sprite.equals("window") || t.sprite.equals("calendar") ? -1000
                    : t.solid ? t.by + t.bh : t.type.equals("merchant") ? 999 : t.y + 4;
            order.add(new float[] {depth, draw.size()});
            draw.add(() -> {
                if (t.type.equals("torch")) frame(t.sprite, 16, 24, (int) (time * 8), 0, x, y);
                else if (t.type.equals("chest")) frame(t.sprite, 16, 16, t.hp == 0 ? 2 : 0, 0, x, y);
                else if (t.type.equals("storage")) frame(t.sprite, 16, 16, 0, 0, x, y);
                else if (t.type.equals("chicken")) frame(t.sprite, 16, 16, (int) (time * 3 + t.x) % 4, 0, x + (float) Math.sin(time * 0.6f + t.y) * 6, y);
                else if (t.type.equals("cow")) frame(t.sprite, 32, 24, (int) (time * 1.5f + t.x) % 4, 0, x, y);
                else if (t.type.equals("sheep")) frame(t.sprite, 24, 20, (int) (time * 1.3f + t.y) % 2, 0, x, y);
                else if (t.sprite.startsWith("npc_")) frame(t.sprite, 16, 16, (int) (time * 1.5f) % 2, 0, x, y);
                else if (t.sprite.equals("flowers")) frame(t.sprite, 16, 16, (int) (t.x + t.y) / 16, 0, x, y);
                else sprite(t.sprite, x, y, t.w, t.h);
            });
        }
        for (Game.Mob mob : m.mobs) {
            order.add(new float[] {mob.y + mob.size, draw.size()});
            draw.add(() -> {
                float x = mob.x + ox, y = mob.y + oy;
                sprite("shadow_small", x + 1, y + mob.size - 5, mob.size - 2, mob.size / 3f);
                if (mob.hurt <= 0 || (int) (mob.hurt * 30) % 2 == 0) frame(mob.type, mob.size, mob.size, (int) mob.anim % 4, 0, x, y);
                if (mob.hp < mob.maxHp) {
                    g.rect(x, y - 3, mob.size, 2, 0x201818, 1);
                    g.rect(x, y - 3, mob.size * Math.max(0, mob.hp / mob.maxHp), 2, 0xe04040, 1);
                }
            });
        }
        order.add(new float[] {m.py + 15, draw.size()});
        draw.add(() -> drawPlayer(ox, oy));
        if (m.fishState > 0) {
            order.add(new float[] {m.py + 40, draw.size()});
            draw.add(() -> {
                float fx = m.frontX() + ox, fy = m.frontY() + oy;
                g.rect(fx - 1, fy - 2 + (m.fishState == 2 ? 2 : (float) Math.sin(time * 4)), 3, 3, 0xff4040, 1);
                if (m.fishState == 2) g.text("!", m.px + ox + 6, m.py + oy - 14, 1.1f, 0xffe040);
            });
        }
        order.sort((a, b) -> Float.compare(a[0], b[0]));
        for (float[] o : order) draw.get((int) o[1]).run();

        for (Game.Bolt b : m.bolts) sprite("fireball", b.x + ox - 6, b.y + oy - 6, 12, 12);
        for (Game.Pop p : m.pops) g.text(p.s, p.x + ox, p.y + oy - 8, 0.55f, p.color);

        if (!w.indoor && !w.cave) {
            int season = Data.season(m.day);
            if (season == 1) g.rect(0, 0, vw, vh, 0xffc040, 0.07f);
            if (season == 2) g.rect(0, 0, vw, vh, 0xd06010, 0.16f);
            if (season == 3) g.rect(0, 0, vw, vh, 0xe0f0ff, 0.28f);
            if (Data.rainy(m.day))
                for (int i = 0; i < 50; i++) g.rect((i * 97 + time * 40) % vw, (i * 53 + time * 260) % vh, 1, 6, 0xa0c0ff, 0.6f);
        }
        float hour = 6 + m.clock / Game.DAY_SECONDS * 18;
        float dark = w.cave ? 0.22f : hour < 17 ? 0 : Math.min(w.indoor ? 0.2f : 0.5f, (hour - 17) / 6f);
        if (dark > 0) g.rect(0, 0, vw, vh, w.cave ? 0x100818 : 0x101850, dark);
    }

    private void drawPlayer(float ox, float oy) {
        float x = m.px + ox, y = m.py + oy;
        if (m.hurtCooldown > 0.6f && (int) (m.time * 20) % 2 == 0) return;
        sprite("shadow_small", x + 1, y + 12, 14, 5);
        String sheet = m.actionTime > 0 && m.actionKind >= 0 ? Game.ACTION_SHEETS[m.actionKind] : null;
        if (sheet != null) {
            int f = Math.max(0, Math.min(2, (int) ((1 - m.actionTime / m.actionTotal) * 3)));
            frame(sheet, 32, 32, f, m.dir, x - 8, y - 12);
        } else {
            frame("player_walk", 16, 16, m.moving ? (int) m.walkAnim % 4 : 0, m.dir, x, y);
        }
    }

    // ------------------------------------------------------------ HUD
    void render() {
        drawWorld();
        if (screen.equals("play")) drawHud();
        else drawMenu();
    }

    private void bar(float y, String label, float value, float max, int color) {
        g.rect(3, y, 90, 9, 0x201818, 0.85f);
        g.text(label, 5, y + 1, 0.45f, 0xffffff);
        g.rect(22, y + 1, 70, 7, 0x000000, 0.6f);
        g.rect(22, y + 1, 70 * Math.max(0, Math.min(1, value / max)), 7, color, 1);
        g.text((int) value + "/" + (int) max, 42, y + 1, 0.42f, 0xffffff);
    }

    private void centered(String s, float cx, float y, float scale, int color) {
        g.text(s, cx - g.textWidth(s, scale) / 2, y, scale, color);
    }

    String toolIcon(int i) {
        switch (i) {
            case Game.SWORD: return Game.SWORDS[m.sword];
            case Game.STAFF: return "tool_staff";
            case Game.HOE: return "tool_hoe";
            case Game.CAN: return "tool_watering_can";
            case Game.SEED: return "seed_" + Data.CROPS[m.seedSel];
            case Game.PICK: return "tool_pickaxe";
            case Game.AXE: return "tool_axe";
            default: return "tool_rod";
        }
    }

    private void drawHud() {
        float vw = m.vw, vh = m.vh;
        bar(3, "HP", m.hp, m.maxHp, 0xe03a36);
        bar(13, "MP", m.mp, Game.MAX_MP, 0x5060e8);
        bar(23, "EN", m.energy, 100, 0xe0a020);
        sprite("coin", 4, 34, 10, 10); g.text("" + m.gold, 17, 35, 0.55f, 0xffe070);
        String h = m.hint();
        g.rect(3, 47, g.textWidth(h, 0.48f) + 6, 11, 0x201818, 0.6f);
        g.text(h, 6, 49, 0.48f, 0xffd860);
        float by = 60;
        for (int i = 0; i < m.buffs.length; i++) {
            if (m.buffs[i] <= 0) continue;
            String s = Data.BUFF_NAMES[i] + " " + (int) m.buffs[i] + "d";
            g.rect(3, by, g.textWidth(s, 0.45f) + 6, 10, 0x205030, 0.8f);
            g.text(s, 6, by + 2, 0.45f, 0xffffff);
            by += 11;
        }

        int minutes = (int) (6 * 60 + m.clock / Game.DAY_SECONDS * 18 * 60) / 10 * 10;
        String when = Data.SEASON_NAMES[Data.season(m.day)] + " " + Data.dayOfSeason(m.day) + "  " + pad(minutes / 60) + ":" + pad(minutes % 60);
        g.rect(vw / 2 - g.textWidth(when, 0.5f) / 2 - 4, 2, g.textWidth(when, 0.5f) + 8, 11, 0x201818, 0.6f);
        centered(when, vw / 2, 4, 0.5f, 0xffffff);
        sprite("btn_pause", vw / 2 - 10, 16, 20, 20);

        drawMinimap(vw - 76, 3, 73, 51);
        sprite("btn_bag", vw - 27, 57, 24, 24);

        String[] quick = {"bread", "water", "potion_hp"};
        for (int i = 0; i < 3; i++) {
            sprite("slot", vw - 28, vh - 152 + i * 26, 24, 24);
            sprite(quick[i], vw - 24, vh - 148 + i * 26, 16, 16);
        }

        sprite("btn_up", 40, vh - 100, 24, 24);
        sprite("btn_down", 40, vh - 28, 24, 24);
        sprite("btn_left", 4, vh - 64, 24, 24);
        sprite("btn_right", 76, vh - 64, 24, 24);
        // tombol aksi menampilkan alat yang sedang dipegang
        sprite("btn_round", vw - 62, vh - 62, 52, 52);
        sprite(toolIcon(m.tool), vw - 52, vh - 52, 32, 32);

        for (int i = 0; i < 8; i++) {
            float x = hotbarX() + i * 25;
            sprite(i == m.tool ? "slot_selected" : "slot", x, vh - 28, 24, 24);
            sprite(toolIcon(i), x + 4, vh - 24, 16, 16);
            if (i == Game.SEED) g.text("" + m.count("seed_" + Data.CROPS[m.seedSel]), x + 14, vh - 13, 0.45f, 0xffffff);
        }
        if (m.toastTime > 0) {
            float w = g.textWidth(m.toast, 0.52f);
            g.rect(vw / 2 - w / 2 - 5, vh - 45, w + 10, 13, 0x201818, 0.75f);
            g.text(m.toast, vw / 2 - w / 2, vh - 43, 0.52f, 0xffffff);
        }
    }

    private void drawMinimap(float x, float y, float w, float h) {
        World world = m.world;
        g.rect(x - 1, y - 1, w + 2, h + 2, 0xe8d0a0, 1);
        g.rect(x, y, w, h, 0x101010, 1);
        float s = Math.min(w / world.cols, h / world.rows);
        float ox = x + (w - world.cols * s) / 2, oy = y + (h - world.rows * s) / 2;
        int base = world.cave ? 0x5a4a60 : world.indoor ? 0x9a7048 : 0x4e8a40;
        g.rect(ox, oy, world.cols * s, world.rows * s, base, 1);
        for (int c = 0; c < world.cols; c++)
            for (int r = 0; r < world.rows; r++) {
                char t = world.tile[c][r];
                int color = t == World.PATH ? 0xc8a868 : t == World.WATER ? 0x3870d0 : t == World.FIELD ? 0x7a5028
                        : t == World.WALL ? 0x201820 : t == World.FENCE ? 0x604020 : -1;
                if (color >= 0) g.rect(ox + c * s, oy + r * s, s, s, color, 1);
            }
        for (World.Thing t : world.things) {
            if (t.gone || t.type.equals("deco") || t.type.equals("torch")) continue;
            int color = t.type.contains("tree") ? 0x204820 : Game.isRock(t) ? 0xc0c0c0
                    : t.type.equals("farmer") || t.type.equals("girl") || t.type.equals("merchant") || t.type.equals("smith") ? 0xffffff : 0xd07030;
            g.rect(ox + t.bx / T * s, oy + t.by / T * s, Math.max(1.5f, t.bw / T * s), Math.max(1.5f, t.bh / T * s), color, 1);
        }
        for (World.Exit e : world.exits) g.rect(ox + e.x * s, oy + e.y * s, Math.max(2, e.w * s), Math.max(2, e.h * s), 0xffe040, 1);
        for (Game.Mob mob : m.mobs) g.rect(ox + mob.x / T * s, oy + mob.y / T * s, 2, 2, 0xff3030, 1);
        if ((int) (m.time * 3) % 3 != 0) g.rect(ox + (m.px + 8) / T * s - 1.5f, oy + (m.py + 12) / T * s - 1.5f, 3, 3, 0xffffff, 1);
    }

    private static String pad(int n) { return (n < 10 ? "0" : "") + n; }

    private void fitted(String s, float cx, float y, float scale, float max, int color) {
        float sc = Math.min(scale, scale * max / Math.max(1, g.textWidth(s, scale)));
        centered(s, cx, y, sc, color);
    }

    private void drawMenu() {
        float vw = m.vw, vh = m.vh;
        g.rect(0, 0, vw, vh, 0x000000, 0.55f);
        if (screen.equals("title")) {
            sprite("title_logo", vw / 2 - 96, vh * 0.12f, 192, 64);
        } else if (grid != null) {
            g.rect(vw / 2 - 168, 5, 336, vh - 9, 0x3a2a20, 0.97f);
            centered(grid.title, vw / 2, 11, 0.72f, 0xffd860);
            if (chosen != null) {
                fitted(chosen.name, vw / 2, 140, 0.62f, 320, 0xffd860);
                fitted(chosen.desc, vw / 2, 153, 0.5f, 320, 0xffffff);
            }
            String info = m.toastTime > 0 ? m.toast : grid.note;
            if (info != null) fitted(info, vw / 2, 167, 0.5f, 320, 0x90e0ff);
        } else {
            g.rect(vw / 2 - 160, 14, 320, vh - 18, 0x3a2a20, 0.95f);
            centered(title, vw / 2, 20, 0.8f, 0xffd860);
            float y = 38;
            for (String s : text) {
                fitted(s, vw / 2, y, 0.55f, 310, 0xffffff);
                y += 12;
            }
        }
        for (Button b : buttons) {
            g.rect(b.x, b.y, b.w, b.h, b.on ? 0xffe060 : 0xe8d0a0, 1);
            g.rect(b.x + 1, b.y + 1, b.w - 2, b.h - 2, b.on ? 0xb07840 : 0x8a5a34, 1);
            if (b.icon != null) sprite(b.icon, b.x + (b.w - 16) / 2, b.y + (b.h - 16) / 2 - 1, 16, 16);
            if (b.count != null) g.text(b.count, b.x + b.w - g.textWidth(b.count, 0.45f) - 2, b.y + b.h - 9, 0.45f, 0xffffff);
            if (!b.label.isEmpty()) fitted(b.label, b.x + b.w / 2, b.y + b.h / 2 - 4, 0.55f, b.w - 6, 0xffffff);
        }
    }
}
