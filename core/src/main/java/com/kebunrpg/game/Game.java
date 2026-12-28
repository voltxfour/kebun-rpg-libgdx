package com.kebunrpg.game;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** Logika game. Tampilan ada di Ui, isi menu ada di Menus. Tidak bergantung pada LibGDX (lihat Gfx). */
public class Game {
    static final int T = World.T;
    static final float DAY_SECONDS = 420f; // 06:00 sampai 24:00

    static final int SWORD = 0, STAFF = 1, HOE = 2, CAN = 3, SEED = 4, PICK = 5, AXE = 6, ROD = 7;
    static final String[] TOOL_NAMES = {"Pedang", "Tongkat Sihir", "Cangkul", "Penyiram", "Benih", "Beliung", "Kapak", "Joran"};
    static final String[] SWORDS = {"tool_sword_wood", "tool_sword_iron", "tool_sword_gold"};
    static final String[] ACTION_SHEETS = {"player_attack", "player_cast", "player_hoe", "player_water", null, "player_mine", "player_chop", "player_cast"};
    static final int MAX_MP = 60;

    static final class Mob {
        String type; float x, y, hp, maxHp, speed, dmg, hurt, anim, kx, ky, wanderX, wanderY, think, summon;
        int size = 16;
    }
    static final class Pop { String s; float x, y, life = 0.9f; int color; }
    static final class Plot { int crop = -1, growth, need; boolean watered; }
    static final class Bolt { float x, y, vx, vy, life = 0.8f; }

    final Gfx g;
    final Random rnd = new Random();
    final Ui ui;
    float vw = 400, vh = 240, time;

    float px, py, hp = 100, maxHp = 100, mp = MAX_MP, energy = 100, clock;
    int gold = 100, sword, staff, pickLevel, axeLevel, dir, tool, seedSel, day = 1, quest, slimeKills;
    boolean bossDead, chestOpened, bigHoe, bigCan, coop, barn, bigBag, fed, muted, started;
    int hearts, chickens, eggs, cows, sheep, milkReady, woolReady, orderDone;
    final float[] buffs = new float[Data.BUFFS.length];

    final Map<String, Integer> bag = new LinkedHashMap<>();
    final Map<String, Integer> chest = new LinkedHashMap<>();
    final Map<Integer, Plot> plots = new LinkedHashMap<>(); // hanya di kebun
    final Set<String> gone = new HashSet<>();               // pohon/batu yang sudah diambil hari ini
    World world;
    final List<Mob> mobs = new ArrayList<>();
    final List<Pop> pops = new ArrayList<>();
    final List<Bolt> bolts = new ArrayList<>();

    float walkAnim, actionTime, actionTotal = 0.3f, actionCooldown, hurtCooldown;
    boolean moving, pressed = true;
    int actionKind = -1;
    int fishState; // 0 tidak, 1 menunggu, 2 disambar
    private float fishTime;
    private boolean actionWas, boltPending;
    String toast = "";
    float toastTime;
    private final boolean[] wasDown = new boolean[5];

    public Game(Gfx g) {
        this.g = g;
        world = World.create("farm", 1);
        px = 12 * T; py = 11 * T;
        ui = new Ui(this);
        ui.openTitle();
    }

    // ------------------------------------------------------------ simpan & muat
    private void reset() {
        bag.clear(); chest.clear(); plots.clear(); gone.clear();
        hp = maxHp = 100; mp = MAX_MP; energy = 100; gold = 100; day = 1; clock = 0;
        sword = staff = pickLevel = axeLevel = dir = tool = seedSel = quest = slimeKills = 0;
        bossDead = chestOpened = bigHoe = bigCan = coop = bigBag = fed = false;
        barn = true; // lumbung sudah ada sejak awal
        hearts = chickens = eggs = cows = sheep = milkReady = woolReady = orderDone = 0;
        for (int i = 0; i < buffs.length; i++) buffs[i] = 0;
    }

    void newGame() {
        reset();
        started = true;
        bag.put("seed_carrot", 6); bag.put("seed_turnip", 3); bag.put("bread", 2);
        bag.put("water", 2); bag.put("potion_hp", 1);
        enter("farm", 12 * T, 11 * T);
        ui.screen = "play";
        ui.talk("Selamat datang!", "Pilih alat di bawah, lalu tekan tombol aksi.",
                "Cangkul, tanam, siram, lalu tidur di kasur rumahmu.", "Temui Pak Tani di Desa (jalan ke timur).");
    }

    public void save() {
        if (!started) return;
        StringBuilder s = new StringBuilder("v=1\n");
        String[] keys = {"hp", "mp", "energy", "gold", "sword", "staff", "pick", "axe", "day", "clock", "quest", "kills", "seedsel", "tool",
                "boss", "chest", "bighoe", "bigcan", "coop", "barn", "bigbag", "fed", "hearts", "chickens", "eggs", "cows", "sheep",
                "milkr", "woolr", "order", "muted"};
        int[] vals = {(int) hp, (int) mp, (int) energy, gold, sword, staff, pickLevel, axeLevel, day, (int) clock, quest, slimeKills, seedSel, tool,
                bit(bossDead), bit(chestOpened), bit(bigHoe), bit(bigCan), bit(coop), bit(barn), bit(bigBag), bit(fed), hearts, chickens, eggs, cows, sheep,
                milkReady, woolReady, orderDone, bit(muted)};
        for (int i = 0; i < keys.length; i++) s.append(keys[i]).append('=').append(vals[i]).append('\n');
        s.append("map=").append(world.name).append("\nx=").append((int) px).append("\ny=").append((int) py).append('\n');
        s.append("gone=").append(String.join(";", gone)).append('\n');
        for (int i = 0; i < buffs.length; i++) if (buffs[i] > 0) s.append("buff.").append(i).append('=').append((int) buffs[i]).append('\n');
        for (Map.Entry<String, Integer> e : bag.entrySet()) s.append("item.").append(e.getKey()).append('=').append(e.getValue()).append('\n');
        for (Map.Entry<String, Integer> e : chest.entrySet()) s.append("chest.").append(e.getKey()).append('=').append(e.getValue()).append('\n');
        for (Map.Entry<Integer, Plot> e : plots.entrySet()) {
            Plot p = e.getValue();
            s.append("plot.").append(e.getKey()).append('=').append(p.crop).append(',').append(p.growth).append(',')
             .append(bit(p.watered)).append(',').append(p.need).append('\n');
        }
        g.save(s.toString());
    }

    private static int bit(boolean b) { return b ? 1 : 0; }

    boolean loadGame() {
        String data = g.load();
        if (data == null || !data.startsWith("v=1")) return false;
        try {
            Map<String, String> kv = new LinkedHashMap<>();
            for (String line : data.split("\n")) {
                int i = line.indexOf('=');
                if (i > 0) kv.put(line.substring(0, i), line.substring(i + 1).trim());
            }
            reset();
            hearts = num(kv, "hearts", 0); maxHp = 100 + hearts * 25;
            hp = num(kv, "hp", 100); mp = num(kv, "mp", MAX_MP); energy = num(kv, "energy", 100); gold = num(kv, "gold", 100);
            sword = num(kv, "sword", 0); staff = num(kv, "staff", 0); pickLevel = num(kv, "pick", 0); axeLevel = num(kv, "axe", 0);
            day = num(kv, "day", 1); clock = num(kv, "clock", 0); quest = num(kv, "quest", 0); slimeKills = num(kv, "kills", 0);
            seedSel = num(kv, "seedsel", 0); tool = num(kv, "tool", 0);
            bossDead = num(kv, "boss", 0) == 1; chestOpened = num(kv, "chest", 0) == 1;
            bigHoe = num(kv, "bighoe", 0) == 1; bigCan = num(kv, "bigcan", 0) == 1; coop = num(kv, "coop", 0) == 1;
            barn = true; bigBag = num(kv, "bigbag", 0) == 1; fed = num(kv, "fed", 0) == 1;
            chickens = num(kv, "chickens", 0); eggs = num(kv, "eggs", 0); cows = num(kv, "cows", 0); sheep = num(kv, "sheep", 0);
            milkReady = num(kv, "milkr", 0); woolReady = num(kv, "woolr", 0); orderDone = num(kv, "order", 0);
            muted = num(kv, "muted", 0) == 1;
            String taken = kv.get("gone");
            if (taken != null) for (String k : taken.split(";")) if (!k.isEmpty()) gone.add(k);
            for (Map.Entry<String, String> e : kv.entrySet()) {
                String k = e.getKey();
                if (k.startsWith("item.")) bag.put(k.substring(5), Integer.parseInt(e.getValue()));
                if (k.startsWith("chest.")) chest.put(k.substring(6), Integer.parseInt(e.getValue()));
                if (k.startsWith("buff.")) buffs[Integer.parseInt(k.substring(5))] = Integer.parseInt(e.getValue());
                if (k.startsWith("plot.")) {
                    String[] a = e.getValue().split(",");
                    Plot p = new Plot();
                    p.crop = Integer.parseInt(a[0]); p.growth = Integer.parseInt(a[1]); p.watered = a[2].equals("1");
                    p.need = a.length > 3 ? Integer.parseInt(a[3]) : p.crop >= 0 ? Data.GROW_DAYS[p.crop] : 0;
                    plots.put(Integer.parseInt(k.substring(5)), p);
                }
            }
            enter(kv.containsKey("map") ? kv.get("map") : "farm", num(kv, "x", 12 * T), num(kv, "y", 11 * T));
            if (blocked(px + 3, py + 9, 10, 6)) enter("farm", 12 * T, 11 * T); // peta berubah sejak disimpan
            ui.screen = "play";
            started = true;
            return true;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private static int num(Map<String, String> m, String k, int fallback) { return m.containsKey(k) ? Integer.parseInt(m.get(k)) : fallback; }

    void sound(String name) { if (!muted) g.sound(name); }
    void playMusic() {
        String m = world.cave ? (world.name.equals("cave3") ? "music_boss" : "music_cave") : world.name.equals("forest") ? "music_forest" : "music_farm";
        g.music(muted ? "" : m);
    }

    // ------------------------------------------------------------ peta
    void enter(String map, float x, float y) {
        world = World.create(map, day);
        px = x; py = y;
        mobs.clear(); pops.clear(); bolts.clear();
        if (map.equals("farm")) {
            if (coop) world.addCoop(chickens);
            if (barn) {
                world.addBarn();
                world.exits.add(new World.Exit(31, 8, 2, 1, "barn", 10 * T + 8, 11 * T));
            }
        }
        if (map.equals("barn")) world.addAnimals(cows, sheep, chickens);
        for (World.Thing t : world.things) {
            if (gone.contains(key(t))) t.gone = true;
            if (isRock(t)) t.hp = rockHp(t.type);
            if (t.type.equals("wood_tree")) t.hp = 4;
        }
        for (String s : world.spawns) {
            String[] a = s.split(",");
            if (a[0].equals("boss_slime") && bossDead) continue;
            spawn(a[0], Integer.parseInt(a[1]) * T, Integer.parseInt(a[2]) * T);
        }
        if (chestOpened) for (World.Thing t : world.things) if (t.type.equals("chest")) t.hp = 0;
        fishState = 0; boltPending = false; actionTime = 0;
        playMusic();
        say(world.title);
    }

    static boolean isRock(World.Thing t) { return t.type.equals("rock") || t.type.startsWith("ore_"); }

    private static int rockHp(String type) {
        switch (type) {
            case "ore_copper": return 4;
            case "ore_bronze": case "ore_iron": return 5;
            case "ore_silver": return 6;
            case "ore_gold": return 7;
            case "ore_crystal": return 8;
            case "ore_diamond": return 10;
            default: return 3;
        }
    }

    String key(World.Thing t) { return world.name + ":" + (int) t.x + ":" + (int) t.y; }
    private void takeAway(World.Thing t) { t.gone = true; gone.add(key(t)); }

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

        boolean[] tap = new boolean[5];
        for (int i = 0; i < 5; i++) { tap[i] = down[i] && !wasDown[i]; wasDown[i] = down[i]; }

        if (!ui.screen.equals("play")) {
            actionWas = true; // tombol yang masih ditahan tidak dihitung tekan baru
            for (int i = 0; i < 5; i++) if (tap[i] && ui.tapMenu(tx[i], ty[i])) return;
            ui.layout();
            return;
        }

        float mx = 0, my = 0;
        boolean action = false;
        float padX = 52, padY = vh - 52;
        for (int i = 0; i < 5; i++) {
            if (!down[i]) continue;
            float x = tx[i], y = ty[i];
            float dx = x - padX, dy = y - padY;
            if (Math.abs(dx) < 50 && Math.abs(dy) < 56) {
                if (dx > 9) mx = 1; else if (dx < -9) mx = -1;
                if (dy > 9) my = 1; else if (dy < -9) my = -1;
            } else if (x > vw - 66 && y > vh - 66) {
                action = true;
            } else if (tap[i] && ui.tapHud(x, y)) {
                return;
            }
        }
        step(dt, mx, my, action);
    }

    /** Tombol kembali di HP. */
    public void back() { ui.back(); }
    public boolean atTitle() { return ui.screen.equals("title"); }

    void step(float dt, float mx, float my, boolean action) {
        clock += dt;
        if (clock >= DAY_SECONDS) { sleep("Sudah tengah malam, kamu ketiduran...", 70); return; }
        if (actionCooldown > 0) actionCooldown -= dt;
        if (hurtCooldown > 0) hurtCooldown -= dt;
        mp = Math.min(MAX_MP, mp + dt * (buff("regen") ? 6 : 1));
        for (int i = 0; i < buffs.length; i++) if (buffs[i] > 0) buffs[i] -= dt;
        if (actionTime > 0) {
            actionTime -= dt;
            if (actionTime <= 0 && boltPending) fireBolt();
        }

        moving = false;
        if ((mx != 0 || my != 0) && actionTime <= 0) {
            if (mx != 0) dir = mx < 0 ? 1 : 2;
            if (my != 0 && mx == 0) dir = my < 0 ? 3 : 0;
            float len = (float) Math.sqrt(mx * mx + my * my);
            float speed = buff("spd") ? 108 : 78;
            float nx = px + mx / len * speed * dt, ny = py + my / len * speed * dt;
            if (!blocked(nx + 3, py + 9, 10, 6)) { moving |= nx != px; px = nx; }
            if (!blocked(px + 3, ny + 9, 10, 6)) { moving |= ny != py; py = ny; }
        }
        walkAnim = moving ? walkAnim + dt * 8 : 0;
        px = Math.max(0, Math.min(world.cols * T - T, px));
        py = Math.max(0, Math.min(world.rows * T - T, py));

        pressed = action && !actionWas;
        actionWas = action;
        if (fishState > 0) fishStep(dt, mx, my);
        else if (action && actionCooldown <= 0) doAction();
        if (!ui.screen.equals("play")) return;

        for (World.Exit e : world.exits) {
            float cx = px + 8, cy = py + 12;
            if (cx >= e.x * T && cx < (e.x + e.w) * T && cy >= e.y * T && cy < (e.y + e.h) * T) {
                enter(e.to, e.tx, e.ty);
                save();
                return;
            }
        }
        updateBolts(dt);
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
            float vx, vy;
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
                int dmg = (int) (buff("def") ? m.dmg * 0.5f : m.dmg);
                hp -= dmg;
                hurtCooldown = 1f;
                fishState = 0;
                pop("-" + dmg, px, py, 0xff5050);
                sound("player_hurt");
            }
        }
        for (String s : summons) spawn(s, sx, sy);
        if (hp <= 0) die();
    }

    private void die() {
        int lost = gold / 10;
        gold -= lost;
        hp = maxHp; energy = 60;
        for (int i = 0; i < buffs.length; i++) buffs[i] = 0;
        enter("home", 4 * T, 4 * T);
        sound("player_die");
        ui.talk("Kamu pingsan!", "Seseorang membawamu pulang.", "Koin hilang: " + lost);
        save();
    }

    // ------------------------------------------------------------ mancing
    private void fishStep(float dt, float mx, float my) {
        if (mx != 0 || my != 0) { fishState = 0; say("Batal memancing"); return; }
        fishTime -= dt;
        if (pressed) {
            if (fishState == 2) catchFish(); else say("Terlalu cepat! Tunggu tanda seru");
            fishState = 0; actionCooldown = 0.6f;
        } else if (fishTime <= 0) {
            if (fishState == 1) { fishState = 2; fishTime = 0.9f; say("DISAMBAR! Tekan aksi!"); sound("ui_select"); }
            else { fishState = 0; say("Yah, ikannya lepas"); }
        }
    }

    private void startFishing() {
        if (!spend(2)) return;
        fishState = 1; fishTime = 1.2f + rnd.nextFloat() * 2.3f;
        sound("farm_water");
        say("Memancing... tunggu");
    }

    private void catchFish() {
        int roll = rnd.nextInt(100) + (buff("luck") ? 6 : 0);
        String id = roll < 60 ? "fish_mas" : roll < 92 ? "fish_lele" : "fish_emas";
        if (gather(id, 1)) { pop("+1 " + Data.name(id), px - 8, py, 0x80d0ff); sound("farm_harvest"); }
    }

    // ------------------------------------------------------------ aksi
    float frontX() { return px + 8 + (dir == 1 ? -14 : dir == 2 ? 14 : 0); }
    float frontY() { return py + 11 + (dir == 3 ? -14 : dir == 0 ? 13 : 0); }

    World.Thing thingInFront() {
        float fx = frontX(), fy = frontY();
        for (World.Thing t : world.things) {
            if (t.gone || t.type.equals("deco") || t.type.equals("torch") || t.type.equals("tree")
                    || t.type.equals("merchant") || t.type.equals("chicken")) continue;
            if (fx >= t.bx - 4 && fx <= t.bx + t.bw + 4 && fy >= t.by - 6 && fy <= t.by + t.bh + 8) return t;
        }
        return null;
    }

    boolean mobNear() {
        for (Mob m : mobs) if (Math.abs(m.x + m.size / 2f - px - 8) < 44 && Math.abs(m.y + m.size / 2f - py - 8) < 44) return true;
        return false;
    }

    private float cooldown() { return buff("aspd") ? 0.24f : 0.38f; }

    void doAction() {
        actionCooldown = cooldown();
        World.Thing t = thingInFront();
        if (t != null && !isRock(t) && !t.type.equals("wood_tree") && interact(t)) return;

        int c = (int) Math.floor(frontX() / T), r = (int) Math.floor(frontY() / T);
        boolean field = world.name.equals("farm") && world.at(c, r) == World.FIELD;
        Plot p = field ? plots.get(r * world.cols + c) : null;
        if (p != null && p.crop >= 0 && p.growth >= p.need) { harvest(p, c, r); return; }

        if (tool == SWORD) { attack(); return; }
        if (tool == STAFF) { cast(); return; }
        if (t != null && isRock(t)) {
            if (tool == PICK) mine(t); else say("Batu hanya bisa dipecah dengan Beliung");
            return;
        }
        if (t != null && t.type.equals("wood_tree")) {
            if (tool == AXE) chop(t); else say("Pohon hanya bisa ditebang dengan Kapak");
            return;
        }
        if (tool == PICK) { say("Beliung untuk batu di dalam Gua"); return; }
        if (tool == AXE) { say("Kapak untuk pohon di Hutan"); return; }
        if (tool == ROD) {
            if (world.at(c, r) == World.WATER) { if (pressed) startFishing(); }
            else say("Joran dipakai menghadap air");
            return;
        }
        if (!field) { say(TOOL_NAMES[tool] + " hanya untuk petak di dalam pagar kebun"); return; }
        if (tool == HOE) till(c, r);
        else if (tool == CAN) water(c, r, p);
        else plant(p);
    }

    private void harvest(Plot p, int c, int r) {
        String crop = Data.CROPS[p.crop];
        int n = buff("luck") && rnd.nextBoolean() ? 2 : 1;
        if (!gather(crop, n)) return;
        pop("+" + n + " " + Data.name(crop), c * T, r * T, 0xffd060);
        p.crop = -1; p.growth = 0;
        sound("farm_harvest");
    }

    /** Petak sasaran; alat lebar mengenai 3 petak sejajar. */
    private List<int[]> area(int c, int r, boolean wide) {
        List<int[]> l = new ArrayList<>();
        l.add(new int[] {c, r});
        if (wide) {
            int dx = dir == 1 || dir == 2 ? 0 : 1, dy = 1 - dx;
            l.add(new int[] {c - dx, r - dy});
            l.add(new int[] {c + dx, r + dy});
        }
        return l;
    }

    private void till(int c, int r) {
        List<Integer> fresh = new ArrayList<>();
        for (int[] a : area(c, r, bigHoe))
            if (world.at(a[0], a[1]) == World.FIELD && !plots.containsKey(a[1] * world.cols + a[0])) fresh.add(a[1] * world.cols + a[0]);
        if (fresh.isEmpty() || !spend(2)) return;
        for (int k : fresh) plots.put(k, new Plot());
        animate(HOE, 0.28f, "farm_hoe");
    }

    private void water(int c, int r, Plot front) {
        List<Plot> dry = new ArrayList<>();
        for (int[] a : area(c, r, bigCan)) {
            Plot q = world.at(a[0], a[1]) == World.FIELD ? plots.get(a[1] * world.cols + a[0]) : null;
            if (q != null && !q.watered) dry.add(q);
        }
        if (dry.isEmpty()) { if (front == null) say("Cangkul dulu tanahnya"); return; }
        if (!spend(2)) return;
        for (Plot q : dry) q.watered = true;
        animate(CAN, 0.28f, "farm_water");
    }

    private void plant(Plot p) {
        if (p == null) { say("Cangkul dulu tanahnya"); return; }
        if (p.crop >= 0) return;
        String seed = "seed_" + Data.CROPS[seedSel];
        if (count(seed) <= 0) { say("Benih habis. Ketuk tombol Benih untuk ganti"); return; }
        if (!spend(1)) return;
        add(seed, -1);
        p.crop = seedSel; p.growth = 0;
        boolean inSeason = (Data.SEASONS[seedSel] & 1 << Data.season(day)) != 0;
        p.need = Data.GROW_DAYS[seedSel] + (inSeason ? 0 : 1);
        if (!inSeason) say("Di luar musim: panen lebih lama 1 hari");
        sound("farm_plant");
    }

    private boolean spend(int cost) {
        if (energy < cost) { say("Energi habis. Makan, minum, atau tidur."); return false; }
        energy -= cost;
        return true;
    }

    private void animate(int kind, float length, String sound) {
        actionKind = kind; actionTime = actionTotal = length;
        sound(sound);
    }

    private void mine(World.Thing t) {
        if (!spend(3)) return;
        animate(PICK, cooldown() * 0.75f, "rock_hit");
        t.hp -= 1 + pickLevel * 2;
        if (t.hp > 0) return;
        String item = t.type.equals("rock") ? "stone" : t.type;
        int n = buff("luck") && rnd.nextInt(3) == 0 ? 2 : 1;
        if (!gather(item, n)) { t.hp = 1; return; }
        takeAway(t);
        pop("+" + n + " " + Data.name(item), t.x, t.y, 0xd0d0ff);
    }

    private void chop(World.Thing t) {
        if (!spend(3)) return;
        animate(AXE, cooldown() * 0.75f, "rock_hit");
        t.hp -= 1 + axeLevel * 2;
        if (t.hp > 0) return;
        if (!gather("wood", 3)) { t.hp = 1; return; }
        takeAway(t);
        pop("+3 Kayu", t.x, t.y + 24, 0xd0b080);
    }

    private int power(int base) { return buff("atk") ? base * 3 / 2 : base; }

    private void attack() {
        animate(SWORD, cooldown() * 0.66f, "sword_swing");
        float fx = frontX() + (dir == 1 ? -4 : dir == 2 ? 4 : 0), fy = frontY() + (dir == 3 ? -4 : 0);
        int dmg = power(10 + sword * 12);
        for (int i = mobs.size() - 1; i >= 0; i--) {
            Mob m = mobs.get(i);
            float dx = m.x + m.size / 2f - fx, dy = m.y + m.size / 2f - fy;
            float reach = 13 + m.size / 2f;
            if (dx * dx + dy * dy <= reach * reach) hit(i, m, dmg, m.size > 16 ? 40 : 160);
        }
    }

    private void hit(int i, Mob m, int dmg, float kb) {
        m.hp -= dmg; m.hurt = 0.2f;
        m.kx = dir == 1 ? -kb : dir == 2 ? kb : 0;
        m.ky = dir == 3 ? -kb : dir == 0 ? kb : 0;
        pop("" + dmg, m.x, m.y, 0xffffff);
        sound("enemy_hit");
        if (m.hp <= 0) kill(i, m);
    }

    private void cast() {
        if (mp < 10) { say("MP (mana) tidak cukup"); return; }
        mp -= 10;
        float length = buff("cspd") ? 0.22f : 0.45f;
        animate(STAFF, length, "sword_swing");
        actionCooldown = length + 0.15f;
        boltPending = true;
    }

    private void fireBolt() {
        boltPending = false;
        Bolt b = new Bolt();
        b.x = px + 8; b.y = py + 8;
        b.vx = dir == 1 ? -170 : dir == 2 ? 170 : 0;
        b.vy = dir == 3 ? -170 : dir == 0 ? 170 : 0;
        bolts.add(b);
    }

    private void updateBolts(float dt) {
        for (int k = bolts.size() - 1; k >= 0; k--) {
            Bolt b = bolts.get(k);
            b.x += b.vx * dt; b.y += b.vy * dt; b.life -= dt;
            boolean dead = b.life <= 0 || world.at((int) (b.x / T), (int) (b.y / T)) == World.WALL;
            for (int i = mobs.size() - 1; i >= 0 && !dead; i--) {
                Mob m = mobs.get(i);
                float dx = m.x + m.size / 2f - b.x, dy = m.y + m.size / 2f - b.y;
                float reach = 4 + m.size / 2f;
                if (dx * dx + dy * dy <= reach * reach) { hit(i, m, power(18 + staff * 14), 40); dead = true; }
            }
            if (dead) bolts.remove(k);
        }
    }

    private void kill(int i, Mob m) {
        mobs.remove(i);
        sound("enemy_die");
        if (m.type.startsWith("slime")) slimeKills++;
        String drop = m.type.equals("bat") ? "bat_wing" : m.type.equals("mushroom") ? "bread" : "slime_gel";
        int coins = m.type.equals("boss_slime") ? 500 : 4 + rnd.nextInt(8);
        if (buff("luck")) coins = coins * 3 / 2;
        gold += coins;
        gather(drop, 1);
        pop("+" + coins + " koin", m.x, m.y - 8, 0xffd060);
        if (m.type.equals("boss_slime")) {
            bossDead = true;
            sound("jingle_victory");
            ui.talk("Raja Slime kalah!", "Desa aman kembali. Buka peti di ujung gua,", "lalu lapor ke Pak Tani.");
        }
    }

    // ------------------------------------------------------------ interaksi
    boolean interact(World.Thing t) {
        switch (t.type) {
            case "home": enter("home", 8 * T + 8, 9 * T); return true;
            case "barndoor": enter("barn", 10 * T + 8, 11 * T); return true;
            case "bed": Menus.bed(this); return true;
            case "book": Menus.book(this); return true;
            case "calendar": Menus.calendar(this); return true;
            case "storage": Menus.chest(this); return true;
            case "stove": Menus.kitchen(this); return true;
            case "shipping": Menus.sell(this); return true;
            case "shop": Menus.shop(this); return true;
            case "smith": Menus.smith(this); return true;
            case "board": Menus.order(this); return true;
            case "farmer": questTalk(); return true;
            case "girl":
                ui.talk("Sari", Data.rainy(day + 1) ? "Besok sepertinya hujan. Tanamanmu akan tersiram."
                        : day % 2 == 0 ? "Slime merah di gua lantai 2 kuat. Beli pedang besi dulu!"
                        : "Cek kalender di rumahmu. Tanggal 7 harga jual naik!");
                return true;
            case "well":
                hp = Math.min(maxHp, hp + 5);
                say("Air sumur yang segar (+5 HP)");
                actionCooldown = 2f;
                return true;
            case "house": case "house2": say("Pintunya terkunci"); return true;
            case "chest": openTreasure(t); return true;
            case "coop":
                if (eggs > 0) { if (gather("egg", eggs)) { pop("+" + eggs + " Telur", t.x, t.y, 0xffffff); eggs = 0; sound("farm_harvest"); } }
                else say(chickens == 0 ? "Kandang kosong. Beli ayam di toko Desa" : "Belum ada telur. Cek besok pagi");
                return true;
            case "cow":
                if (milkReady > 0) { if (gather("milk", 1)) { milkReady--; pop("+1 Susu", t.x, t.y, 0xffffff); sound("farm_harvest"); } }
                else say(fed ? "Sapi kenyang. Susu siap besok" : "Sapi lapar. Isi tempat pakan");
                return true;
            case "sheep":
                if (woolReady > 0) { if (gather("wool", 1)) { woolReady--; pop("+1 Wol", t.x, t.y, 0xffffff); sound("farm_harvest"); } }
                else say(fed ? "Domba senang. Wol siap 1-2 hari lagi" : "Domba lapar. Isi tempat pakan");
                return true;
            case "trough": feed(); return true;
            default: return false;
        }
    }

    private void feed() {
        int need = cows + sheep;
        if (need == 0) say("Belum ada sapi/domba. Beli di toko Desa");
        else if (fed) say("Hewan sudah diberi makan hari ini");
        else if (count("feed") < need) say("Butuh " + need + " Pakan (punya " + count("feed") + ")");
        else { add("feed", -need); fed = true; sound("farm_plant"); say("Hewan makan dengan lahap"); }
    }

    private void openTreasure(World.Thing t) {
        if (chestOpened) say("Peti sudah kosong");
        else if (!bossDead) say("Kalahkan Raja Slime dulu!");
        else {
            chestOpened = true; t.hp = 0;
            gold += 800; add("ore_gold", 5); add("potion_hp", 3);
            sound("chest_open");
            ui.talk("Harta karun!", "800 koin, 5 Emas, 3 Ramuan HP.");
            save();
        }
    }

    void sleep(String message, int wakeEnergy) {
        for (Plot p : plots.values()) {
            if (p.watered && p.crop >= 0) p.growth = Math.min(p.need, p.growth + 1);
            p.watered = false;
        }
        day++; clock = 0; hp = maxHp; mp = MAX_MP; energy = wakeEnergy;
        for (int i = 0; i < buffs.length; i++) buffs[i] = 0;
        gone.clear();
        eggs = Math.min(12, eggs + chickens);
        if (fed) {
            milkReady = Math.min(8, milkReady + cows);
            if (day % 2 == 0) woolReady = Math.min(8, woolReady + sheep);
        }
        fed = false;
        String extra = "";
        if (Data.rainy(day) || Data.blessDay(day)) {
            for (Plot p : plots.values()) p.watered = true;
            extra = Data.rainy(day) ? " Hujan: kebun tersiram." : " Hari berkah: kebun tersiram.";
        }
        if (Data.marketDay(day)) extra = " Pasar Panen: harga jual naik!";
        enter("home", 4 * T, 4 * T);
        String[] f = Data.festival(day);
        if (f != null) {
            extra = " " + f[2] + "! " + f[3];
            if (!f[4].isEmpty()) add(f[4], Integer.parseInt(f[5]));
            gold += Integer.parseInt(f[6]);
        }
        ui.screen = "play";
        sound("jingle_morning");
        String today = Data.WEEKDAY_NAMES[Data.weekday(day)] + ", " + Data.dayOfSeason(day) + " " + Data.SEASON_NAMES[Data.season(day)];
        say(today + ". " + message);
        if (f != null) ui.talk(today, f[2] + "!", f[3]);
        else if (!extra.isEmpty()) say(today + "." + extra);
        save();
    }

    // ------------------------------------------------------------ misi & pesanan
    void questTalk() {
        switch (quest) {
            case 0:
                if (take("carrot", 3)) reward(60, "seed_turnip", 5, "Mantap! Ini 60 koin dan benih lobak.");
                else ui.talk("Pak Tani (Misi 1/5)", "Bawakan aku 3 Wortel.", "Punyamu: " + count("carrot"));
                break;
            case 1:
                if (slimeKills >= 5) reward(80, "potion_hp", 3, "Hutan lebih aman. Ini 80 koin dan 3 ramuan.");
                else ui.talk("Pak Tani (Misi 2/5)", "Kalahkan 5 Slime di Hutan (utara kebun).", "Sudah: " + slimeKills + "/5");
                break;
            case 2:
                if (take("stone", 3)) reward(120, "seed_strawberry", 5, "Sumur bisa diperbaiki! 120 koin untukmu.");
                else ui.talk("Pak Tani (Misi 3/5)", "Bawakan 3 Batu. Tambang di Gua pakai Beliung.", "Punyamu: " + count("stone"));
                break;
            case 3:
                if (take("ore_copper", 2)) reward(200, "seed_pumpkin", 3, "Tembaga bagus! 200 koin dan benih labu.");
                else ui.talk("Pak Tani (Misi 4/5)", "Ambil 2 Tembaga di Gua lantai 1.", "Punyamu: " + count("ore_copper"));
                break;
            case 4:
                if (bossDead) {
                    quest = 5; gold += 1000;
                    sound("jingle_victory");
                    ui.talk("TAMAT", "Kamu pahlawan desa! +1000 koin.", "Kebunmu tetap bisa dimainkan.");
                    save();
                } else ui.talk("Pak Tani (Misi 5/5)", "Raja Slime bersarang di dasar gua (lantai 3).", "Kalahkan dia!");
                break;
            default: ui.talk("Pak Tani", "Terima kasih, pahlawan kebun!");
        }
    }

    private void reward(int coins, String item, int n, String msg) {
        quest++; gold += coins; add(item, n);
        sound("jingle_quest");
        ui.talk("Misi selesai!", msg);
        save();
    }

    /** Satu pesanan per hari: {barang, jumlah, upah}. */
    String[] order() {
        List<String> pool = new ArrayList<>();
        for (String s : new String[] {"carrot", "turnip", "potato", "wood", "stone", "slime_gel", "fish_mas", "fish_lele"}) pool.add(s);
        if (quest >= 3) { pool.add("ore_copper"); pool.add("strawberry"); pool.add("bat_wing"); }
        if (coop && chickens > 0) pool.add("egg");
        if (cows > 0) pool.add("milk");
        Random r = new Random(day * 7919L);
        r.nextInt();
        String id = pool.get(r.nextInt(pool.size()));
        int n = Data.sellPrice(id) > 50 ? 2 + r.nextInt(2) : 3 + r.nextInt(4);
        return new String[] {id, "" + n, "" + (Data.sellPrice(id) * n * 2 + 20)};
    }

    String hint() {
        switch (quest) {
            case 0: return "Misi: Wortel " + Math.min(3, count("carrot")) + "/3 untuk Pak Tani";
            case 1: return "Misi: kalahkan Slime " + Math.min(5, slimeKills) + "/5";
            case 2: return "Misi: Batu " + Math.min(3, count("stone")) + "/3";
            case 3: return "Misi: Tembaga " + Math.min(2, count("ore_copper")) + "/2";
            case 4: return bossDead ? "Lapor ke Pak Tani" : "Misi: kalahkan Raja Slime";
            default: return orderDone == day ? "Bebas berkebun" : "Ada pesanan di Desa";
        }
    }

    // ------------------------------------------------------------ inventaris
    int bagSlots() { return bigBag ? 36 : 24; }
    static final int CHEST_SLOTS = 60;
    int count(String id) { Integer n = bag.get(id); return n == null ? 0 : n; }
    static void change(Map<String, Integer> m, String id, int n) {
        Integer old = m.get(id);
        int v = (old == null ? 0 : old) + n;
        if (v <= 0) m.remove(id); else m.put(id, v);
    }
    /** Tambah tanpa batas (hadiah). */
    void add(String id, int n) { change(bag, id, n); }
    boolean canHold(String id) { return bag.containsKey(id) || bag.size() < bagSlots(); }
    /** Tambah hasil; gagal kalau tas penuh. */
    boolean gather(String id, int n) {
        if (!canHold(id)) { say("Tas penuh! Simpan di peti rumah"); return false; }
        add(id, n);
        return true;
    }
    boolean take(String id, int n) { if (count(id) < n) return false; add(id, -n); return true; }

    boolean buff(String id) {
        for (int i = 0; i < Data.BUFFS.length; i++) if (Data.BUFFS[i].equals(id)) return buffs[i] > 0;
        return false;
    }

    /** Makan, minum, atau minum ramuan. */
    void use(String id) {
        Data.Item it = Data.item(id);
        if (count(id) <= 0 || !it.usable()) return;
        boolean useful = it.buff != null || (it.hp > 0 && hp < maxHp) || (it.mp > 0 && mp < MAX_MP) || (it.energy > 0 && energy < 100);
        if (!useful) { say("Belum perlu: masih penuh"); return; }
        add(id, -1);
        hp = Math.min(maxHp, hp + it.hp);
        mp = Math.min(MAX_MP, mp + it.mp);
        energy = Math.min(100, energy + it.energy);
        for (int i = 0; i < Data.BUFFS.length; i++) if (Data.BUFFS[i].equals(it.buff)) buffs[i] = Data.BUFF_SECONDS;
        sound(it.cat == Data.DRINK || it.cat == Data.POTION ? "item_drink" : "item_eat");
        say(it.name + " dipakai");
    }

    void say(String s) { toast = s; toastTime = 2.5f; }
    void pop(String s, float x, float y, int color) {
        Pop p = new Pop();
        p.s = s; p.x = x; p.y = y; p.color = color;
        pops.add(p);
    }

    public void render() { ui.render(); }
}
