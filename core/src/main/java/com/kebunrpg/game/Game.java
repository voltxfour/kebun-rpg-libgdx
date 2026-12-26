package com.kebunrpg.game;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Logika dan tampilan game. Tidak bergantung pada LibGDX (lihat Gfx). */
public class Game {
    private static final int T = World.T;
    private static final float DAY_SECONDS = 420f; // 06:00 sampai 24:00

    private static final class Mob {
        String type; float x, y, hp, maxHp, speed, dmg, hurt, anim, kx, ky, wanderX, wanderY, think, summon;
        int size = 16;
    }
    private static final class Pop { String s; float x, y, life = 0.9f; int color; }
    private static final class Plot { int crop = -1, growth; boolean watered; }
    private static final class Button {
        final String label; final Runnable act; float x, y, w, h; String icon;
        Button(String label, Runnable act) { this.label = label; this.act = act; }
    }

    private final Gfx g;
    private final Random rnd = new Random();
    private float vw = 400, vh = 240, time;

    // pemain
    float px, py, hp = 100, maxHp = 100, energy = 100;
    int gold = 100, sword = 0, dir = 0, tool = 0, seedSel = 0, day = 1, quest = 0, slimeKills = 0;
    boolean bossDead, chestOpened;
    float clock = 0;
    private float walkAnim, actionTime, actionCooldown, hurtCooldown, camX, camY;
    private boolean moving;
    private int actionKind = -1;

    final Map<String, Integer> bag = new LinkedHashMap<>();
    private final Map<Integer, Plot> plots = new LinkedHashMap<>(); // hanya di kebun
    World world;
    private final List<Mob> mobs = new ArrayList<>();
    private final List<Pop> pops = new ArrayList<>();

    // UI
    String screen = "title"; // title, play, menu
    private String menuTitle = "";
    private List<String> menuText = new ArrayList<>();
    private final List<Button> buttons = new ArrayList<>();
    private int page;
    private String toast = "";
    private float toastTime;
    private final boolean[] wasDown = new boolean[5];

    private static final String[] TOOL_ICONS = {"tool_sword_wood", "tool_hoe", "tool_watering_can", "seed_carrot", "potion_hp"};
    private static final String[] SWORDS = {"tool_sword_wood", "tool_sword_iron", "tool_sword_gold"};

    public Game(Gfx g) {
        this.g = g;
        world = World.create("farm", 1);
        px = 12 * T; py = 11 * T;
        openTitle();
    }

    // ------------------------------------------------------------ simpan & muat
    private void newGame() {
        bag.clear(); plots.clear();
        hp = maxHp = 100; energy = 100; gold = 100; sword = 0; day = 1; clock = 0;
        quest = 0; slimeKills = 0; bossDead = chestOpened = false; tool = 0; seedSel = 0; dir = 0;
        bag.put("seed_carrot", 6); bag.put("potion_hp", 1);
        enter("farm", 12 * T, 11 * T);
        screen = "play";
        talk("Selamat datang!", "Ini kebunmu. Pakai CANGKUL di dalam pagar, tanam BENIH, lalu SIRAM.",
                "Tidur di rumah agar tanaman tumbuh. Temui Pak Tani di Desa (jalan ke timur).");
    }

    public void save() {
        if (screen.equals("title")) return;
        StringBuilder s = new StringBuilder();
        s.append("v=1\nhp=").append((int) hp).append("\nenergy=").append((int) energy)
         .append("\ngold=").append(gold).append("\nsword=").append(sword).append("\nday=").append(day)
         .append("\nclock=").append((int) clock).append("\nquest=").append(quest).append("\nkills=").append(slimeKills)
         .append("\nboss=").append(bossDead ? 1 : 0).append("\nchest=").append(chestOpened ? 1 : 0)
         .append("\nmap=").append(world.name).append("\nx=").append((int) px).append("\ny=").append((int) py).append('\n');
        for (Map.Entry<String, Integer> e : bag.entrySet()) s.append("item.").append(e.getKey()).append('=').append(e.getValue()).append('\n');
        for (Map.Entry<Integer, Plot> e : plots.entrySet()) {
            Plot p = e.getValue();
            s.append("plot.").append(e.getKey()).append('=').append(p.crop).append(',').append(p.growth).append(',').append(p.watered ? 1 : 0).append('\n');
        }
        g.save(s.toString());
    }

    private boolean loadGame() {
        String data = g.load();
        if (data == null || !data.startsWith("v=1")) return false;
        try {
            bag.clear(); plots.clear();
            Map<String, String> kv = new LinkedHashMap<>();
            for (String line : data.split("\n")) {
                int i = line.indexOf('=');
                if (i > 0) kv.put(line.substring(0, i), line.substring(i + 1));
            }
            hp = num(kv, "hp"); energy = num(kv, "energy"); gold = num(kv, "gold"); sword = num(kv, "sword");
            day = num(kv, "day"); clock = num(kv, "clock"); quest = num(kv, "quest"); slimeKills = num(kv, "kills");
            bossDead = num(kv, "boss") == 1; chestOpened = num(kv, "chest") == 1;
            for (Map.Entry<String, String> e : kv.entrySet()) {
                if (e.getKey().startsWith("item.")) bag.put(e.getKey().substring(5), Integer.parseInt(e.getValue()));
                if (e.getKey().startsWith("plot.")) {
                    String[] a = e.getValue().split(",");
                    Plot p = new Plot();
                    p.crop = Integer.parseInt(a[0]); p.growth = Integer.parseInt(a[1]); p.watered = a[2].equals("1");
                    plots.put(Integer.parseInt(e.getKey().substring(5)), p);
                }
            }
            enter(kv.get("map"), num(kv, "x"), num(kv, "y"));
            screen = "play";
            return true;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private static int num(Map<String, String> m, String k) { return Integer.parseInt(m.get(k)); }

    // ------------------------------------------------------------ peta
    void enter(String map, float x, float y) {
        world = World.create(map, day);
        px = x; py = y;
        mobs.clear(); pops.clear();
        for (String s : world.spawns) {
            String[] a = s.split(",");
            if (a[0].equals("boss_slime") && bossDead) continue;
            spawn(a[0], Integer.parseInt(a[1]) * T, Integer.parseInt(a[2]) * T);
        }
        if (chestOpened) for (World.Thing t : world.things) if (t.type.equals("chest")) t.hp = 0;
        g.music(world.cave ? (map.equals("cave3") ? "music_boss" : "music_cave") : map.equals("forest") ? "music_forest" : "music_farm");
        say(world.title);
    }

    private void spawn(String type, float x, float y) {
        Mob m = new Mob();
        m.type = type; m.x = x; m.y = y;
        switch (type) {
            case "slime_blue": m.hp = 50; m.speed = 30; m.dmg = 10; break;
            case "slime_red": m.hp = 75; m.speed = 36; m.dmg = 14; break;
            case "bat": m.hp = 30; m.speed = 52; m.dmg = 8; break;
            case "mushroom": m.hp = 70; m.speed = 22; m.dmg = 13; break;
            case "boss_slime": m.hp = 600; m.speed = 26; m.dmg = 22; m.size = 32; break;
            default: m.hp = 30; m.speed = 26; m.dmg = 7;
        }
        m.maxHp = m.hp;
        // kalau titik muncul tertutup benda, cari tempat terdekat yang kosong
        for (int i = 0; i < 200 && blocked(m.x + 3, m.y + m.size / 2f, m.size - 6, m.size / 2f - 1); i++) {
            m.x = x + (rnd.nextInt(9) - 4) * T; m.y = y + (rnd.nextInt(9) - 4) * T;
        }
        mobs.add(m);
    }

    boolean blocked(float x, float y, float w, float h) {
        for (int c = (int) Math.floor(x / T); c <= (int) Math.floor((x + w) / T); c++)
            for (int r = (int) Math.floor(y / T); r <= (int) Math.floor((y + h) / T); r++) {
                char t = world.at(c, r);
                if (t == World.WALL || t == World.WATER || t == World.FENCE) return true;
            }
        for (World.Thing t : world.things)
            if (t.solid && !t.gone && x < t.bx + t.bw && x + w > t.bx && y < t.by + t.bh && y + h > t.by) return true;
        return false;
    }

    // ------------------------------------------------------------ update
    /** tx/ty dalam koordinat layar (0,0 kiri atas). */
    public void update(float dt, boolean[] down, float[] tx, float[] ty, float viewW, float viewH) {
        vw = viewW; vh = viewH;
        dt = Math.min(dt, 0.05f);
        time += dt;
        if (toastTime > 0) toastTime -= dt;
        layoutMenu();

        boolean[] tap = new boolean[5];
        for (int i = 0; i < 5; i++) { tap[i] = down[i] && !wasDown[i]; wasDown[i] = down[i]; }

        if (!screen.equals("play")) {
            for (int i = 0; i < 5; i++) {
                if (!tap[i]) continue;
                for (Button b : buttons)
                    if (tx[i] >= b.x && tx[i] <= b.x + b.w && ty[i] >= b.y && ty[i] <= b.y + b.h) {
                        g.sound("ui_click");
                        b.act.run();
                        return;
                    }
            }
            return;
        }

        float mx = 0, my = 0;
        boolean action = false;
        float padX = 52, padY = vh - 52;
        for (int i = 0; i < 5; i++) {
            if (!down[i]) continue;
            float x = tx[i], y = ty[i];
            float dx = x - padX, dy = y - padY;
            if (Math.abs(dx) < 56 && Math.abs(dy) < 56) {
                if (dx > 9) mx = 1; else if (dx < -9) mx = -1;
                if (dy > 9) my = 1; else if (dy < -9) my = -1;
            } else if (x > vw - 70 && y > vh - 70) {
                action = true;
            } else if (tap[i]) {
                float hx = vw / 2 - 66;
                if (y > vh - 30 && x >= hx && x < hx + 132) selectTool((int) ((x - hx) / 26.4f));
                else if (y < 28 && x > vw - 28) { openPause(); return; }
                else if (y < 28 && x > vw - 58) { page = 0; openBag(); return; }
            }
        }
        step(dt, mx, my, action);
    }

    void step(float dt, float mx, float my, boolean action) {
        clock += dt;
        if (clock >= DAY_SECONDS) { sleep("Sudah tengah malam, kamu ketiduran..."); return; }
        if (actionCooldown > 0) actionCooldown -= dt;
        if (hurtCooldown > 0) hurtCooldown -= dt;
        if (actionTime > 0) actionTime -= dt;

        moving = false;
        if ((mx != 0 || my != 0) && actionTime <= 0) {
            if (mx != 0) dir = mx < 0 ? 1 : 2;
            if (my != 0 && mx == 0) dir = my < 0 ? 3 : 0;
            float len = (float) Math.sqrt(mx * mx + my * my);
            float nx = px + mx / len * 78 * dt, ny = py + my / len * 78 * dt;
            if (!blocked(nx + 3, py + 9, 10, 6)) { moving |= nx != px; px = nx; }
            if (!blocked(px + 3, ny + 9, 10, 6)) { moving |= ny != py; py = ny; }
        }
        walkAnim = moving ? walkAnim + dt * 8 : 0;
        px = Math.max(0, Math.min(world.cols * T - T, px));
        py = Math.max(0, Math.min(world.rows * T - T, py));

        if (action && actionCooldown <= 0) doAction();

        for (World.Exit e : world.exits) {
            float cx = px + 8, cy = py + 12;
            if (cx >= e.x * T && cx < (e.x + e.w) * T && cy >= e.y * T && cy < (e.y + e.h) * T) {
                enter(e.to, e.tx, e.ty);
                save();
                return;
            }
        }
        updateMobs(dt);
        for (int i = pops.size() - 1; i >= 0; i--) {
            Pop p = pops.get(i);
            p.life -= dt; p.y -= 18 * dt;
            if (p.life <= 0) pops.remove(i);
        }
    }

    private void updateMobs(float dt) {
        List<String> summons = new ArrayList<>();
        float sx = 0, sy = 0;
        for (Mob m : mobs) {
            m.anim += dt * 6;
            if (m.hurt > 0) m.hurt -= dt;
            float dx = px + 8 - (m.x + m.size / 2f), dy = py + 8 - (m.y + m.size / 2f);
            float dist = (float) Math.sqrt(dx * dx + dy * dy);
            float vx = 0, vy = 0;
            if (dist < (world.cave ? 120 : 90) && dist > 1) {
                vx = dx / dist * m.speed; vy = dy / dist * m.speed;
            } else {
                m.think -= dt;
                if (m.think <= 0) {
                    m.think = 1 + rnd.nextFloat() * 2;
                    m.wanderX = (rnd.nextInt(3) - 1) * m.speed * 0.4f;
                    m.wanderY = (rnd.nextInt(3) - 1) * m.speed * 0.4f;
                }
                vx = m.wanderX; vy = m.wanderY;
            }
            vx += m.kx; vy += m.ky;
            m.kx *= Math.max(0, 1 - 8 * dt); m.ky *= Math.max(0, 1 - 8 * dt);
            boolean fly = m.type.equals("bat");
            float nx = m.x + vx * dt, ny = m.y + vy * dt;
            if (fly || !blocked(nx + 3, m.y + m.size / 2f, m.size - 6, m.size / 2f - 1)) m.x = nx;
            if (fly || !blocked(m.x + 3, ny + m.size / 2f, m.size - 6, m.size / 2f - 1)) m.y = ny;
            m.x = Math.max(T, Math.min(world.cols * T - T - m.size, m.x));
            m.y = Math.max(T, Math.min(world.rows * T - T - m.size, m.y));

            if (m.type.equals("boss_slime") && dist < 150) {
                m.summon += dt;
                if (m.summon > 7 && mobs.size() < 6) { m.summon = 0; summons.add("slime_green"); sx = m.x; sy = m.y + 24; }
            }
            if (dist < m.size / 2f + 6 && hurtCooldown <= 0) {
                hp -= m.dmg;
                hurtCooldown = 1f;
                pop("-" + (int) m.dmg, px, py, 0xff5050);
                g.sound("player_hurt");
            }
        }
        for (String s : summons) spawn(s, sx, sy);
        if (hp <= 0) die();
    }

    private void die() {
        int lost = gold / 10;
        gold -= lost;
        hp = maxHp; energy = 60;
        enter("farm", 12 * T, 11 * T);
        g.sound("player_die");
        talk("Kamu pingsan!", "Seseorang membawamu pulang.", "Koin hilang: " + lost);
        save();
    }

    // ------------------------------------------------------------ aksi
    private float frontX() { return px + 8 + (dir == 1 ? -14 : dir == 2 ? 14 : 0); }
    private float frontY() { return py + 11 + (dir == 3 ? -14 : dir == 0 ? 13 : 0); }

    private World.Thing thingInFront() {
        float fx = frontX(), fy = frontY();
        for (World.Thing t : world.things) {
            if (t.gone || t.type.equals("deco") || t.type.equals("torch") || t.type.equals("tree") || t.type.equals("merchant")) continue;
            if (fx >= t.bx - 4 && fx <= t.bx + t.bw + 4 && fy >= t.by - 6 && fy <= t.by + t.bh + 8) return t;
        }
        return null;
    }

    void doAction() {
        actionCooldown = 0.38f;
        World.Thing t = thingInFront();
        if (t != null && interact(t)) return;

        int c = (int) Math.floor(frontX() / T), r = (int) Math.floor(frontY() / T);
        boolean field = world.name.equals("farm") && world.at(c, r) == World.FIELD;
        Plot p = field ? plots.get(r * world.cols + c) : null;
        if (p != null && p.crop >= 0 && p.growth >= Data.GROW_DAYS[p.crop]) {
            add(Data.CROPS[p.crop], 1);
            pop("+1 " + Data.CROP_NAMES[p.crop], c * T, r * T, 0xffd060);
            p.crop = -1; p.growth = 0;
            g.sound("farm_harvest");
            return;
        }
        if (tool == 4) { drink(); return; }
        if (tool == 0) { attack(); return; }
        if (!field) { say("Alat ini hanya untuk petak di dalam pagar kebun"); return; }
        if (energy < 2) { say("Energi habis. Makan roti atau tidur."); return; }

        if (tool == 1) {
            if (p != null) return;
            plots.put(r * world.cols + c, new Plot());
            use(1, "farm_hoe");
        } else if (tool == 2) {
            if (p == null) { say("Cangkul dulu tanahnya"); return; }
            p.watered = true;
            use(2, "farm_water");
        } else {
            if (p == null) { say("Cangkul dulu tanahnya"); return; }
            if (p.crop >= 0) return;
            String seed = "seed_" + Data.CROPS[seedSel];
            if (count(seed) <= 0) { say("Benih habis. Beli di Desa, atau tap slot benih untuk ganti."); return; }
            add(seed, -1);
            p.crop = seedSel; p.growth = 0;
            use(3, "farm_plant");
        }
    }

    private void use(int kind, String sound) {
        energy = Math.max(0, energy - (kind == 3 ? 1 : 2));
        actionKind = kind; actionTime = 0.28f;
        g.sound(sound);
    }

    private void attack() {
        actionKind = 0; actionTime = 0.25f;
        g.sound("sword_swing");
        float fx = frontX() + (dir == 1 ? -4 : dir == 2 ? 4 : 0), fy = frontY() + (dir == 3 ? -4 : 0);
        int power = 10 + sword * 12;
        for (int i = mobs.size() - 1; i >= 0; i--) {
            Mob m = mobs.get(i);
            float dx = m.x + m.size / 2f - fx, dy = m.y + m.size / 2f - fy;
            float reach = 13 + m.size / 2f;
            if (dx * dx + dy * dy > reach * reach) continue;
            m.hp -= power; m.hurt = 0.2f;
            float kb = m.size > 16 ? 40 : 160;
            m.kx = (dir == 1 ? -kb : dir == 2 ? kb : 0); m.ky = (dir == 3 ? -kb : dir == 0 ? kb : 0);
            pop("" + power, m.x, m.y, 0xffffff);
            g.sound("enemy_hit");
            if (m.hp <= 0) kill(i, m);
        }
    }

    private void kill(int i, Mob m) {
        mobs.remove(i);
        g.sound("enemy_die");
        if (m.type.startsWith("slime")) slimeKills++;
        String drop = m.type.equals("bat") ? "bat_wing" : m.type.equals("mushroom") ? "bread" : "slime_gel";
        int coins = m.type.equals("boss_slime") ? 500 : 4 + rnd.nextInt(8);
        gold += coins;
        add(drop, 1);
        pop("+" + coins + " koin", m.x, m.y - 8, 0xffd060);
        if (m.type.equals("boss_slime")) {
            bossDead = true;
            g.sound("jingle_victory");
            talk("Raja Slime kalah!", "Desa aman kembali. Buka peti di ujung gua,", "lalu lapor ke Pak Tani.");
        }
    }

    private void drink() {
        if (count("potion_hp") > 0 && hp < maxHp) { add("potion_hp", -1); hp = Math.min(maxHp, hp + 50); g.sound("item_drink"); }
        else if (count("bread") > 0 && energy < 100) { add("bread", -1); energy = Math.min(100, energy + 40); g.sound("item_eat"); }
        else say("Tidak ada ramuan/roti yang perlu dipakai");
    }

    private boolean interact(World.Thing t) {
        switch (t.type) {
            case "home":
                menu("Rumah", list("Tidur sampai pagi? Progres disimpan."),
                        new Button("Tidur", () -> sleep("Selamat pagi!")), new Button("Nanti", this::close));
                return true;
            case "shipping": sellMenu(); return true;
            case "shop": page = 0; shopMenu(); return true;
            case "farmer": questTalk(); return true;
            case "girl":
                talk("Sari", day % 2 == 0 ? "Slime merah di gua lantai 2 kuat. Beli pedang besi dulu!"
                        : "Tanaman hanya tumbuh kalau disiram sebelum kamu tidur.");
                return true;
            case "well":
                hp = Math.min(maxHp, hp + 5);
                say("Air sumur yang segar (+5 HP)");
                actionCooldown = 2f;
                return true;
            case "house": case "house2": say("Pintunya terkunci"); return true;
            case "chest":
                if (chestOpened) say("Peti sudah kosong");
                else if (!bossDead) say("Kalahkan Raja Slime dulu!");
                else {
                    chestOpened = true; t.hp = 0;
                    gold += 800; add("ore_gold", 5); add("potion_hp", 3);
                    g.sound("chest_open");
                    talk("Harta karun!", "800 koin, 5 Emas, 3 Ramuan HP.");
                    save();
                }
                return true;
            case "rock": case "ore_copper": case "ore_iron": case "ore_gold":
                if (energy < 2) { say("Energi habis"); return true; }
                energy -= 2;
                actionKind = 1; actionTime = 0.25f;
                t.hp--;
                g.sound("rock_hit");
                if (t.hp <= 0) {
                    t.gone = true;
                    String item = t.type.equals("rock") ? "stone" : t.type;
                    add(item, 1);
                    pop("+1 " + Data.name(item), t.x, t.y, 0xd0d0ff);
                }
                return true;
            default: return false;
        }
    }

    void sleep(String message) {
        day++; clock = 0; hp = maxHp; energy = 100;
        for (Plot p : plots.values()) {
            if (p.watered && p.crop >= 0) p.growth = Math.min(Data.GROW_DAYS[p.crop], p.growth + 1);
            p.watered = false;
        }
        enter("farm", 12 * T, 11 * T);
        screen = "play";
        g.sound("jingle_morning");
        say("Hari " + day + ". " + message);
        save();
    }

    // ------------------------------------------------------------ misi
    void questTalk() {
        switch (quest) {
            case 0:
                if (take("carrot", 3)) reward(60, "seed_turnip", 5, "Mantap! Ini 60 koin dan benih lobak.");
                else talk("Pak Tani (Misi 1/5)", "Bawakan aku 3 Wortel.", "Punyamu: " + count("carrot"));
                break;
            case 1:
                if (slimeKills >= 5) reward(80, "potion_hp", 3, "Hutan lebih aman. Ini 80 koin dan 3 ramuan.");
                else talk("Pak Tani (Misi 2/5)", "Kalahkan 5 Slime di Hutan (utara kebun).", "Sudah: " + slimeKills + "/5");
                break;
            case 2:
                if (take("stone", 3)) reward(120, "seed_strawberry", 5, "Sumur bisa diperbaiki! 120 koin untukmu.");
                else talk("Pak Tani (Misi 3/5)", "Bawakan 3 Batu. Pukul batu dengan tombol aksi.", "Punyamu: " + count("stone"));
                break;
            case 3:
                if (take("ore_copper", 2)) reward(200, "seed_pumpkin", 3, "Tembaga bagus! 200 koin dan benih labu.");
                else talk("Pak Tani (Misi 4/5)", "Ambil 2 Tembaga di Gua (ujung utara Hutan).", "Punyamu: " + count("ore_copper"));
                break;
            case 4:
                if (bossDead) {
                    quest = 5; gold += 1000;
                    g.sound("jingle_victory");
                    talk("TAMAT", "Kamu pahlawan desa! +1000 koin.", "Kebunmu tetap bisa dimainkan.");
                    save();
                } else talk("Pak Tani (Misi 5/5)", "Raja Slime bersarang di dasar gua (lantai 3).", "Kalahkan dia!");
                break;
            default: talk("Pak Tani", "Terima kasih, pahlawan kebun!");
        }
    }

    private void reward(int coins, String item, int n, String msg) {
        quest++; gold += coins; add(item, n);
        g.sound("jingle_quest");
        talk("Misi selesai!", msg);
        save();
    }

    // ------------------------------------------------------------ inventaris
    int count(String id) { Integer n = bag.get(id); return n == null ? 0 : n; }
    void add(String id, int n) {
        int v = count(id) + n;
        if (v <= 0) bag.remove(id); else bag.put(id, v);
    }
    private boolean take(String id, int n) { if (count(id) < n) return false; add(id, -n); return true; }

    private void selectTool(int i) {
        if (i < 0 || i > 4) return;
        if (i == 3) {
            // tap lagi untuk ganti jenis benih yang dimiliki
            int start = tool == 3 ? seedSel + 1 : seedSel;
            for (int k = 0; k < Data.CROPS.length; k++) {
                int c = (start + k) % Data.CROPS.length;
                if (count("seed_" + Data.CROPS[c]) > 0) { seedSel = c; break; }
            }
            say("Benih " + Data.CROP_NAMES[seedSel]);
        }
        tool = i;
        g.sound("ui_select");
    }

    private void say(String s) { toast = s; toastTime = 2.5f; }
    private void pop(String s, float x, float y, int color) {
        Pop p = new Pop();
        p.s = s; p.x = x; p.y = y; p.color = color;
        pops.add(p);
    }

    // ------------------------------------------------------------ menu
    private static List<String> list(String... s) {
        List<String> l = new ArrayList<>();
        for (String x : s) l.add(x);
        return l;
    }

    private void menu(String title, List<String> text, Button... b) {
        screen = "menu";
        menuTitle = title; menuText = text;
        buttons.clear();
        for (Button x : b) buttons.add(x);
        layoutMenu();
    }

    private void talk(String title, String... text) { menu(title, list(text), new Button("OK", this::close)); }
    private void close() { screen = "play"; buttons.clear(); actionCooldown = 0.3f; }

    private void openTitle() {
        screen = "title";
        buttons.clear();
        if (g.load() != null) buttons.add(new Button("Lanjutkan", () -> { if (!loadGame()) newGame(); }));
        buttons.add(new Button("Main Baru", () -> {
            if (g.load() == null) newGame();
            else {
                menu("Hapus simpanan?", list("Progres lama akan hilang."),
                        new Button("Ya, mulai baru", this::newGame), new Button("Batal", this::openTitle));
                screen = "menu";
            }
        }));
    }

    private void openPause() {
        save();
        menu("Jeda (tersimpan)", list("Hari " + day + "   Misi " + Math.min(quest + 1, 5) + "/5"),
                new Button("Lanjut", this::close), new Button("Ke judul", this::openTitle));
    }

    /** Daftar berhalaman supaya muat di layar. */
    private void paged(String title, List<String> text, List<Button> items, Runnable again) {
        int per = 4, pages = Math.max(1, (items.size() + per - 1) / per);
        page = ((page % pages) + pages) % pages;
        List<Button> show = new ArrayList<>(items.subList(page * per, Math.min(items.size(), page * per + per)));
        if (pages > 1) show.add(new Button("Halaman " + (page + 1) + "/" + pages + " >", () -> { page++; again.run(); }));
        show.add(new Button("Tutup", this::close));
        menu(title, text, show.toArray(new Button[0]));
    }

    private void openBag() {
        List<Button> items = new ArrayList<>();
        for (Map.Entry<String, Integer> e : bag.entrySet()) {
            String id = e.getKey();
            Button b = new Button(Data.name(id) + " x" + e.getValue(), () -> {
                if (id.equals("potion_hp") || id.equals("bread")) drink();
                if (id.startsWith("seed_")) {
                    for (int i = 0; i < Data.CROPS.length; i++) if (id.equals("seed_" + Data.CROPS[i])) { seedSel = i; tool = 3; }
                    close();
                } else openBag();
            });
            b.icon = Data.icon(id);
            items.add(b);
        }
        paged("Tas", list(items.isEmpty() ? "Kosong" : "Tap untuk pakai / pilih benih"), items, this::openBag);
    }

    private void buy(int price, Runnable give) {
        if (gold < price) say("Koin kurang");
        else { gold -= price; give.run(); g.sound("shop_buy"); }
        shopMenu();
    }

    private void shopMenu() {
        List<Button> items = new ArrayList<>();
        for (int i = 0; i < Data.CROPS.length; i++) {
            String id = "seed_" + Data.CROPS[i];
            int price = Data.SEED_PRICE[i];
            Button b = new Button("Benih " + Data.CROP_NAMES[i] + " - " + price + " (" + Data.GROW_DAYS[i] + " hari)",
                    () -> buy(price, () -> add(id, 1)));
            b.icon = id;
            items.add(b);
        }
        Button potion = new Button("Ramuan HP - 40", () -> buy(40, () -> add("potion_hp", 1)));
        potion.icon = "potion_hp"; items.add(potion);
        Button bread = new Button("Roti (energi) - 25", () -> buy(25, () -> add("bread", 1)));
        bread.icon = "bread"; items.add(bread);
        if (sword < 2) {
            int price = sword == 0 ? 300 : 900;
            Button s = new Button((sword == 0 ? "Pedang Besi - " : "Pedang Emas - ") + price, () -> buy(price, () -> sword++));
            s.icon = SWORDS[sword + 1]; items.add(s);
        }
        paged("Toko - koin " + gold, list("Tap untuk membeli"), items, this::shopMenu);
    }

    private void sellMenu() {
        int total = 0;
        for (Map.Entry<String, Integer> e : bag.entrySet()) total += Data.sellPrice(e.getKey()) * e.getValue();
        final int sum = total;
        if (sum == 0) { talk("Kotak Jual", "Belum ada hasil panen atau bahan untuk dijual."); return; }
        menu("Kotak Jual", list("Jual semua hasil & bahan seharga " + sum + " koin?", "Cek dulu kebutuhan misimu."),
                new Button("Jual", () -> {
                    for (String id : new ArrayList<>(bag.keySet())) if (Data.sellPrice(id) > 0) bag.remove(id);
                    gold += sum;
                    g.sound("coin");
                    close();
                    save();
                }),
                new Button("Batal", this::close));
    }

    private void layoutMenu() {
        if (screen.equals("play")) return;
        float w = 210, h = 22;
        float y = screen.equals("title") ? vh * 0.55f : 44 + menuText.size() * 12;
        // menu panjang: perkecil jarak tombol
        float gap = buttons.size() > 5 ? 2 : 4;
        if (y + buttons.size() * (h + gap) > vh - 4) h = (vh - 4 - y) / buttons.size() - gap;
        for (Button b : buttons) {
            b.x = vw / 2 - w / 2; b.y = y; b.w = w; b.h = h;
            y += h + gap;
        }
    }

    // ------------------------------------------------------------ gambar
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
        if (c < 0 || r < 0 || c >= world.cols || r >= world.rows) return true;
        return world.tile[c][r] == t;
    }

    private void auto(String name, int c, int r, char t, float x, float y) {
        int i = (same(c, r - 1, t) ? 1 : 0) + (same(c + 1, r, t) ? 2 : 0) + (same(c, r + 1, t) ? 4 : 0) + (same(c - 1, r, t) ? 8 : 0);
        frame(name, T, T, i % 4, i / 4, x, y);
    }

    private void drawWorld() {
        float mw = world.cols * T, mh = world.rows * T;
        camX = mw <= vw ? (mw - vw) / 2 : Math.max(0, Math.min(mw - vw, px + 8 - vw / 2));
        camY = mh <= vh ? (mh - vh) / 2 : Math.max(0, Math.min(mh - vh, py + 8 - vh / 2));
        float ox = -Math.round(camX), oy = -Math.round(camY);

        int c0 = Math.max(0, (int) (camX / T)), r0 = Math.max(0, (int) (camY / T));
        for (int c = c0; c < world.cols && c * T + ox < vw; c++)
            for (int r = r0; r < world.rows && r * T + oy < vh; r++) {
                float x = c * T + ox, y = r * T + oy;
                char t = world.tile[c][r];
                int v = (c * 7 + r * 13 + c * r) % 11;
                if (world.cave) {
                    frame("cave_floor", T, T, v < 8 ? 0 : v - 7, 0, x, y);
                    if (t == World.WALL) sprite("cave_wall", x, y, T, T);
                    continue;
                }
                frame("grass", T, T, v < 8 ? 0 : v - 7, 0, x, y);
                if (t == World.PATH) auto("path_auto", c, r, t, x, y);
                else if (t == World.WATER) auto("water_auto", c, r, t, x, y);
                else if (t == World.FENCE) auto("fence_auto", c, r, t, x, y);
                else if (t == World.FIELD) {
                    Plot p = plots.get(r * world.cols + c);
                    if (p == null) g.rect(x + 1, y + 1, T - 2, T - 2, 0x6a4a28, 0.22f);
                    else {
                        sprite(p.watered ? "soil_wet" : "soil_dry", x, y, T, T);
                        if (p.crop >= 0) {
                            int stage = p.growth >= Data.GROW_DAYS[p.crop] ? 3
                                    : p.growth == 0 ? 0 : 1 + (p.growth * 2 - 1) / Data.GROW_DAYS[p.crop];
                            frame("grow_" + Data.CROPS[p.crop], T, T, Math.min(2 + (stage == 3 ? 1 : 0), stage), 0, x, y - 1);
                        }
                    }
                }
            }

        // benda, monster, dan pemain diurutkan dari atas ke bawah
        List<float[]> order = new ArrayList<>();
        List<Runnable> draw = new ArrayList<>();
        for (World.Thing t : world.things) {
            if (t.gone) continue;
            float x = t.x + ox, y = t.y + oy;
            if (x > vw || y > vh || x + t.w < 0 || y + t.h < 0) continue;
            order.add(new float[] {t.solid ? t.by + t.bh : t.type.equals("merchant") ? 999 : t.y + 4, draw.size()});
            draw.add(() -> {
                if (t.type.equals("torch")) frame(t.sprite, 16, 24, (int) (time * 8), 0, x, y);
                else if (t.type.equals("chest")) frame(t.sprite, 16, 16, t.hp == 0 ? 2 : 0, 0, x, y);
                else if (t.sprite.startsWith("npc_")) frame(t.sprite, 16, 16, (int) (time * 1.5f) % 2, 0, x, y);
                else if (t.sprite.equals("flowers")) frame(t.sprite, 16, 16, (int) (t.x + t.y) / 16, 0, x, y);
                else sprite(t.sprite, x, y, t.w, t.h);
            });
        }
        for (Mob m : mobs) {
            order.add(new float[] {m.y + m.size, draw.size()});
            draw.add(() -> {
                float x = m.x + ox, y = m.y + oy;
                sprite("shadow_small", x + 1, y + m.size - 5, m.size - 2, m.size / 3f);
                if (m.hurt <= 0 || (int) (m.hurt * 30) % 2 == 0) frame(m.type, m.size, m.size, (int) m.anim % 4, 0, x, y);
                if (m.hp < m.maxHp) {
                    g.rect(x, y - 3, m.size, 2, 0x201818, 1);
                    g.rect(x, y - 3, m.size * Math.max(0, m.hp / m.maxHp), 2, 0xe04040, 1);
                }
            });
        }
        order.add(new float[] {py + 15, draw.size()});
        draw.add(() -> drawPlayer(ox, oy));
        order.sort((a, b) -> Float.compare(a[0], b[0]));
        for (float[] o : order) draw.get((int) o[1]).run();

        for (Pop p : pops) g.text(p.s, p.x + ox, p.y + oy - 8, 0.55f, p.color);

        // siang dan malam
        float hour = 6 + clock / DAY_SECONDS * 18;
        float dark = world.cave ? 0.22f : hour < 17 ? 0 : Math.min(0.5f, (hour - 17) / 6f);
        if (dark > 0) g.rect(0, 0, vw, vh, world.cave ? 0x100818 : 0x101850, dark);
    }

    private void drawPlayer(float ox, float oy) {
        float x = px + ox, y = py + oy;
        if (hurtCooldown > 0.6f && (int) (time * 20) % 2 == 0) return;
        sprite("shadow_small", x + 1, y + 12, 14, 5);
        if (actionTime > 0 && actionKind >= 0 && actionKind < 3) {
            String sheet = actionKind == 0 ? "player_attack" : actionKind == 1 ? "player_hoe" : "player_water";
            float total = actionKind == 0 ? 0.25f : 0.28f;
            int f = Math.max(0, Math.min(2, (int) ((1 - actionTime / total) * 3)));
            frame(sheet, 32, 32, f, dir, x - 8, y - 12);
        } else {
            frame("player_walk", 16, 16, moving ? (int) walkAnim % 4 : 0, dir, x, y);
        }
    }

    public void render() {
        drawWorld();
        if (screen.equals("play")) drawHud();
        else drawMenu();
    }

    private void bar(float x, float y, float fill, int color) {
        g.rect(x, y, 66, 8, 0x201818, 0.9f);
        g.rect(x + 1, y + 1, 64 * Math.max(0, Math.min(1, fill)), 6, color, 1);
    }

    private void drawHud() {
        sprite("heart", 4, 3, 12, 12); bar(18, 5, hp / maxHp, 0xe03a36);
        sprite("energy", 4, 16, 12, 12); bar(18, 18, energy / 100f, 0x40b0e0);
        sprite("coin", 4, 29, 12, 12); g.text("" + gold, 19, 31, 0.6f, 0xffe070);
        int minutes = (int) (6 * 60 + clock / DAY_SECONDS * 18 * 60) / 10 * 10;
        String when = "Hari " + day + "  " + pad(minutes / 60) + ":" + pad(minutes % 60);
        g.rect(vw / 2 - g.textWidth(when, 0.55f) / 2 - 4, 3, g.textWidth(when, 0.55f) + 8, 12, 0x201818, 0.6f);
        g.text(when, vw / 2 - g.textWidth(when, 0.55f) / 2, 5, 0.55f, 0xffffff);

        sprite("btn_bag", vw - 56, 3, 24, 24);
        sprite("btn_menu", vw - 27, 3, 24, 24);

        sprite("btn_up", 40, vh - 100, 24, 24);
        sprite("btn_down", 40, vh - 28, 24, 24);
        sprite("btn_left", 4, vh - 64, 24, 24);
        sprite("btn_right", 76, vh - 64, 24, 24);
        sprite("btn_action", vw - 62, vh - 62, 52, 52);

        float hx = vw / 2 - 66;
        for (int i = 0; i < 5; i++) {
            float x = hx + i * 26.4f;
            sprite(i == tool ? "slot_selected" : "slot", x, vh - 28, 24, 24);
            String icon = i == 0 ? SWORDS[sword] : i == 3 ? "seed_" + Data.CROPS[seedSel]
                    : i == 4 && count("potion_hp") == 0 && count("bread") > 0 ? "bread" : TOOL_ICONS[i];
            sprite(icon, x + 4, vh - 24, 16, 16);
            if (i == 3) g.text("" + count("seed_" + Data.CROPS[seedSel]), x + 14, vh - 13, 0.45f, 0xffffff);
            if (i == 4) g.text("" + (count("potion_hp") > 0 ? count("potion_hp") : count("bread")), x + 14, vh - 13, 0.45f, 0xffffff);
        }
        if (toastTime > 0) {
            float w = g.textWidth(toast, 0.55f);
            g.rect(vw / 2 - w / 2 - 5, vh - 45, w + 10, 13, 0x201818, 0.75f);
            g.text(toast, vw / 2 - w / 2, vh - 43, 0.55f, 0xffffff);
        }
    }

    private static String pad(int n) { return (n < 10 ? "0" : "") + n; }

    private void drawMenu() {
        g.rect(0, 0, vw, vh, 0x000000, 0.55f);
        if (screen.equals("title")) {
            sprite("title_logo", vw / 2 - 96, vh * 0.12f, 192, 64);
        } else {
            g.rect(vw / 2 - 160, 14, 320, vh - 18, 0x3a2a20, 0.95f);
            g.text(menuTitle, vw / 2 - g.textWidth(menuTitle, 0.8f) / 2, 20, 0.8f, 0xffd860);
            float y = 38;
            for (String s : menuText) {
                float sc = Math.min(0.55f, 0.55f * 310 / Math.max(1, g.textWidth(s, 0.55f)));
                g.text(s, vw / 2 - g.textWidth(s, sc) / 2, y, sc, 0xffffff);
                y += 12;
            }
        }
        for (Button b : buttons) {
            g.rect(b.x, b.y, b.w, b.h, 0xe8d0a0, 1);
            g.rect(b.x + 1, b.y + 1, b.w - 2, b.h - 2, 0x8a5a34, 1);
            if (b.icon != null) sprite(b.icon, b.x + 4, b.y + b.h / 2 - 8, 16, 16);
            g.text(b.label, b.x + b.w / 2 - g.textWidth(b.label, 0.6f) / 2, b.y + b.h / 2 - 5, 0.6f, 0xffffff);
        }
    }
}
