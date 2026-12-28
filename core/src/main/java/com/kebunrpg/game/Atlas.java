package com.kebunrpg.game;

import java.util.LinkedHashMap;
import java.util.Map;

/** Minimap dan peta dunia, dengan wajah pemain, warga, hewan, dan monster. */
final class Atlas {
    static final int T = World.T;
    private static final String[] NAMES = {"cave3", "cave2", "cave1", "forest", "farm", "village", "home", "barn"};
    /** Letak kotak tiap wilayah di layar peta: x, y, lebar, tinggi. */
    private static final int[][] PLACE = {
            {10, 26, 62, 42}, {82, 26, 62, 42}, {154, 26, 66, 42}, {150, 75, 74, 46},
            {142, 128, 90, 56}, {240, 129, 74, 52}, {66, 116, 60, 34}, {66, 153, 60, 34}};

    private final Ui ui;
    private final Map<String, World> worlds = new LinkedHashMap<>();
    private String selected;

    private Atlas(Ui ui) {
        this.ui = ui;
        Game m = ui.m;
        selected = m.world.name;
        for (String n : NAMES) {
            World w = m.world;
            if (!n.equals(m.world.name)) {
                w = World.create(n, m.day);
                if (n.equals("farm")) {
                    w.addBarn();
                    if (m.coop) w.addCoop(m.chickens);
                }
                if (n.equals("barn")) w.addAnimals(m.cows, m.sheep, m.chickens);
            }
            worlds.put(n, w);
        }
    }

    static void open(Ui ui) {
        ui.menu("Peta Dunia", Menus.list());
        ui.atlas = new Atlas(ui);
        ui.layout();
    }

    void layout() {
        float left = ui.m.vw / 2 - 160;
        Ui.Button x = new Ui.Button("X", ui::close);
        x.x = left + 298; x.y = 8; x.w = 20; x.h = 15;
        ui.buttons.add(x);
        for (int i = 0; i < NAMES.length; i++) {
            final String n = NAMES[i];
            Ui.Button b = new Ui.Button("", () -> selected = n);
            b.hidden = true;
            b.x = left + PLACE[i][0]; b.y = PLACE[i][1]; b.w = PLACE[i][2]; b.h = PLACE[i][3];
            ui.buttons.add(b);
        }
    }

    // ------------------------------------------------------------ gambar
    private static int color(char t) {
        return t == World.PATH ? 0xd0ac6c : t == World.WATER ? 0x4a90d0 : t == World.FIELD ? 0x8a5c34
                : t == World.WALL ? 0x2a2028 : t == World.FENCE ? 0x6e4424 : -1;
    }

    private static boolean villager(String type) {
        return type.equals("farmer") || type.equals("girl") || type.equals("merchant") || type.equals("smith");
    }

    private static boolean animal(String type) { return type.equals("cow") || type.equals("sheep") || type.equals("chicken"); }

    private static void icon(Gfx g, String sprite, int sw, int sh, float cx, float cy, float size) {
        g.img(sprite, 0, 0, sw, sh, cx - size / 2, cy - size / 2, size, size * sh / sw);
    }

    /** Wajah pemain dengan bingkai kuning berkedip. */
    private static void face(Game m, float cx, float cy, float size) {
        int edge = (int) (m.time * 3) % 2 == 0 ? 0xffe040 : 0xffffff;
        m.g.rect(cx - size / 2 - 1.5f, cy - size / 2 - 1.5f, size + 3, size + 3, edge, 1);
        m.g.rect(cx - size / 2 - 0.5f, cy - size / 2 - 0.5f, size + 1, size + 1, 0x2a4a80, 1);
        m.g.img("player", 1, 0, 12, 12, cx - size / 2, cy - size / 2, size, size);
    }

    private static void draw(Game m, World world, float x, float y, float w, float h, float iconSize) {
        Gfx g = m.g;
        boolean here = world == m.world;
        float s = Math.min(w / world.cols, h / world.rows);
        float ox = x + (w - world.cols * s) / 2, oy = y + (h - world.rows * s) / 2;
        g.rect(ox, oy, world.cols * s, world.rows * s, world.cave ? 0x6a5a72 : world.indoor ? 0xb08858 : 0x6a9e44, 1);
        for (int c = 0; c < world.cols; c++)
            for (int r = 0; r < world.rows; r++) {
                int col = color(world.tile[c][r]);
                if (col >= 0) g.rect(ox + c * s, oy + r * s, s, s, col, 1);
            }
        for (World.Thing t : world.things) {
            if (t.gone || t.type.equals("deco") || t.type.equals("torch") || villager(t.type) || animal(t.type)) continue;
            int col = t.type.contains("tree") ? 0x2c5c30 : Game.isRock(t) ? 0xd0d0d8 : 0xc4503a;
            g.rect(ox + t.bx / T * s, oy + t.by / T * s, Math.max(1.2f, t.bw / T * s), Math.max(1.2f, t.bh / T * s), col, 1);
        }
        for (World.Exit e : world.exits) g.rect(ox + e.x * s, oy + e.y * s, Math.max(2, e.w * s), Math.max(2, e.h * s), 0xffe040, 1);
        for (World.Thing t : world.things) {
            if (t.gone || (!villager(t.type) && !animal(t.type))) continue;
            float cx = ox + (t.x + t.w / 2f) / T * s, cy = oy + (t.y + t.h / 2f) / T * s;
            if (villager(t.type)) {
                g.rect(cx - iconSize / 2, cy - iconSize / 2, iconSize, iconSize, 0xfff4d0, 1);
                icon(g, t.sprite, 16, 16, cx, cy, iconSize);
            } else if (t.type.equals("cow")) icon(g, "cow", 32, 24, cx, cy, iconSize * 1.2f);
            else if (t.type.equals("sheep")) icon(g, "sheep", 24, 20, cx, cy, iconSize);
            else icon(g, "chicken", 16, 16, cx, cy, iconSize);
        }
        if (here) {
            for (Game.Mob mob : m.mobs)
                monster(g, mob.type, ox + (mob.x + mob.size / 2f) / T * s, oy + (mob.y + mob.size / 2f) / T * s,
                        mob.size > 16 ? iconSize * 1.6f : iconSize);
            face(m, ox + (m.px + 8) / T * s, oy + (m.py + 8) / T * s, iconSize + 1);
        } else {
            for (String spawn : world.spawns) {
                String[] a = spawn.split(",");
                if (a[0].equals("boss_slime") && m.bossDead) continue;
                monster(g, a[0], ox + Integer.parseInt(a[1]) * s, oy + Integer.parseInt(a[2]) * s,
                        a[0].equals("boss_slime") ? iconSize * 1.6f : iconSize);
            }
        }
    }

    private static void monster(Gfx g, String type, float cx, float cy, float size) {
        g.rect(cx - size / 2, cy - size / 2, size, size, 0xc03028, 0.55f);
        int px = type.equals("boss_slime") ? 32 : 16;
        icon(g, type, px, px, cx, cy, size);
    }

    static void minimap(Ui ui, float x, float y, float w, float h) {
        ui.g.rect(x - 1, y - 1, w + 2, h + 2, 0x4a3828, 1);
        ui.g.rect(x, y, w, h, 0xd8bc90, 1);
        ui.g.rect(x + 2, y + 2, w - 4, h - 4, 0x18140f, 1);
        draw(ui.m, ui.m.world, x + 2, y + 2, w - 4, h - 4, 8);
        ui.g.text("PETA", x + 4, y + h - 9, 0.38f, 0xffffff);
    }

    private static String monsterName(String type) {
        switch (type) {
            case "slime_blue": return "Slime Biru";
            case "slime_red": return "Slime Merah";
            case "bat": return "Kelelawar";
            case "mushroom": return "Jamur";
            case "boss_slime": return "Raja Slime";
            default: return "Slime";
        }
    }

    private void line(float x1, float y1, float x2, float y2) {
        ui.g.rect(Math.min(x1, x2), Math.min(y1, y2), Math.max(3, Math.abs(x2 - x1)), Math.max(3, Math.abs(y2 - y1)), 0xd0ac6c, 1);
    }

    void draw() {
        Game m = ui.m;
        Gfx g = ui.g;
        float left = m.vw / 2 - 160;
        g.rect(left - 8, 4, 336, m.vh - 7, 0x3a2a20, 0.97f);
        g.text("PETA DUNIA", left + 10, 11, 0.7f, 0xffd860);
        line(left + 72, 46, left + 82, 46); line(left + 144, 46, left + 154, 46);
        line(left + 186, 68, left + 186, 75); line(left + 186, 121, left + 186, 128);
        line(left + 232, 154, left + 240, 154);
        line(left + 126, 133, left + 142, 133); line(left + 126, 170, left + 142, 170);

        for (int i = 0; i < NAMES.length; i++) {
            World w = worlds.get(NAMES[i]);
            float x = left + PLACE[i][0], y = PLACE[i][1], bw = PLACE[i][2], bh = PLACE[i][3];
            g.rect(x - 2, y - 2, bw + 4, bh + 4, NAMES[i].equals(selected) ? 0xffe060 : 0x8a6a48, 1);
            g.rect(x, y, bw, bh, 0x18140f, 1);
            draw(m, w, x, y, bw, bh, 6.5f);
            float tw = g.textWidth(w.title, 0.36f);
            g.rect(x, y, tw + 4, 8, 0x18140f, 0.75f);
            g.text(w.title, x + 2, y + 1.5f, 0.36f, 0xffffff);
        }

        String[] legend = {"Kamu", "Warga / hewan", "Monster", "Pintu"};
        face(m, left + 8, 84, 7);
        g.rect(left + 4, 94, 8, 8, 0xfff4d0, 1);
        monster(g, "slime_green", left + 8, 110, 8);
        g.rect(left + 4, 118, 8, 8, 0xffe040, 1);
        for (int i = 0; i < legend.length; i++) g.text(legend[i], left + 16, 81 + i * 12.5f, 0.4f, 0xffffff);

        detail(left);
    }

    /** Daftar penghuni wilayah yang dipilih, lengkap dengan gambarnya. */
    private void detail(float left) {
        Game m = ui.m;
        Gfx g = ui.g;
        World w = worlds.get(selected);
        Map<String, String[]> who = new LinkedHashMap<>(); // nama -> {gambar, lebar, tinggi}
        for (World.Thing t : w.things) {
            if (t.type.equals("farmer")) who.put("Pak Tani", new String[] {t.sprite, "16", "16"});
            if (t.type.equals("girl")) who.put("Sari", new String[] {t.sprite, "16", "16"});
            if (t.type.equals("merchant")) who.put("Pedagang", new String[] {t.sprite, "16", "16"});
            if (t.type.equals("smith")) who.put("Pandai Besi", new String[] {t.sprite, "16", "16"});
            if (t.type.equals("cow")) who.put("Sapi", new String[] {"cow", "32", "24"});
            if (t.type.equals("sheep")) who.put("Domba", new String[] {"sheep", "24", "20"});
            if (t.type.equals("chicken")) who.put("Ayam", new String[] {"chicken", "16", "16"});
        }
        for (String spawn : w.spawns) {
            String type = spawn.split(",")[0];
            if (type.equals("boss_slime") && m.bossDead) continue;
            String size = type.equals("boss_slime") ? "32" : "16";
            who.put(monsterName(type), new String[] {type, size, size});
        }
        g.text(w.title + (w == m.world ? "  (kamu di sini)" : ""), left + 10, 192, 0.55f, 0xffd860);
        if (who.isEmpty()) g.text("Tidak ada warga atau monster. Ketuk wilayah lain.", left + 10, 207, 0.45f, 0xffffff);
        float x = left + 10;
        for (Map.Entry<String, String[]> e : who.entrySet()) {
            String[] a = e.getValue();
            icon(g, a[0], Integer.parseInt(a[1]), Integer.parseInt(a[2]), x + 20, 212, 18);
            float tw = g.textWidth(e.getKey(), 0.38f);
            g.text(e.getKey(), x + 20 - tw / 2, 224, 0.38f, 0xffffff);
            x += 52;
        }
    }
}
