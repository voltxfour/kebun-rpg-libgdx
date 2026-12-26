package com.kebunrpg.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.ExtendViewport;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

public class PlayScreen extends ScreenAdapter {
    private static final int FARM = 0, FOREST = 1, CAVE = 2;
    private static final int TITLE = 0, PLAY = 1, DIALOG = 2, SHOP = 3, PAUSE = 4, SLEEP_ASK = 5, NEW_ASK = 6, WIN = 7;
    private static final int SWORD = 0, HOE = 1, CAN = 2, SEED = 3;
    private static final int DOWN = 0, LEFT = 1, RIGHT = 2, UP = 3;
    private static final int PLOT_X = 197, PLOT_Y = 119, PITCH = 18;
    private static final float SPEED = 78f, DAY_LENGTH = 360f;
    private static final float[][] NPC = {{484, 154}, {150, 232}, {262, 318}}; // pedagang, petani, gadis

    private final GameMain game;
    private final OrthographicCamera camera = new OrthographicCamera();
    private final ExtendViewport viewport;
    private final Art art;
    private final Sfx sfx = new Sfx();
    private final Vector3 touch = new Vector3();

    private Data d = new Data();
    private int state = TITLE;
    private int tool = SWORD, seedKind = 0;
    private int dir = DOWN;
    private boolean moving = false;
    private float walkTime = 0, clock = 0;
    private float actionTimer = 0, actionCooldown = 0, hurtTimer = 0, shake = 0, fade = 0;
    private int actionTool = SWORD;
    private String toast = "", speaker = "", dialog = "";
    private float toastTime = 0, openedAt = 0;
    private final boolean[] blocked = new boolean[10]; // jari yang dipakai untuk menu

    private final ArrayList<Enemy> enemies = new ArrayList<Enemy>();
    private final ArrayList<Pop> pops = new ArrayList<Pop>();

    private static final class Pop {
        final String text; final float x, r, g, b; float y, life = 0.9f;
        Pop(String text, float x, float y, float r, float g, float b) {
            this.text = text; this.x = x; this.y = y; this.r = r; this.g = g; this.b = b;
        }
    }

    private static final class Body {
        final float y; final Runnable draw;
        Body(float y, Runnable draw) { this.y = y; this.draw = draw; }
    }

    public PlayScreen(GameMain game) {
        this.game = game;
        viewport = new ExtendViewport(GameMain.VIRTUAL_WIDTH, GameMain.VIRTUAL_HEIGHT, camera);
        art = new Art(game.batch);
        Gdx.input.setCatchKey(Input.Keys.BACK, true);
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean touchDown(int sx, int sy, int pointer, int button) {
                touch.set(sx, sy, 0);
                viewport.unproject(touch);
                // Koordinat layar UI: (0,0) kiri atas.
                float ux = touch.x - camera.position.x + viewport.getWorldWidth() / 2f;
                float uy = viewport.getWorldHeight() / 2f - (touch.y - camera.position.y);
                tap(ux, uy, pointer);
                return true;
            }

            @Override
            public boolean keyDown(int key) {
                if (key == Input.Keys.BACK) {
                    if (state == PLAY) { state = PAUSE; save(); }
                    else if (state == NEW_ASK) state = TITLE;
                    else if (state != TITLE) state = PLAY;
                    else Gdx.app.exit();
                }
                return true;
            }
        });
    }

    // ------------------------------------------------------------ alur permainan

    private void start(boolean fresh) {
        d = fresh ? new Data() : Data.load();
        tool = SWORD;
        dir = DOWN;
        hurtTimer = actionTimer = 0;
        spawn(d.map);
        state = PLAY;
        fade = 1f;
        if (fresh) {
            save();
            say("Petunjuk", "Selamat datang! Geser jari di tombol arah untuk berjalan. Tombol pedang = aksi. "
                    + "Pilih alat di bawah. Temui Pak Tani (topi jerami) di dekat rumah.");
        }
    }

    private void save() {
        if (state != TITLE && state != NEW_ASK) d.save();
    }

    private void spawn(int map) {
        d.map = map;
        enemies.clear();
        pops.clear();
        if (map == FOREST) {
            add(Enemy.GREEN, 180, 140); add(Enemy.GREEN, 150, 260); add(Enemy.GREEN, 390, 150);
            add(Enemy.BLUE, 520, 130); add(Enemy.BLUE, 300, 260);
            add(Enemy.SHROOM, 570, 320); add(Enemy.SHROOM, 90, 330);
        } else if (map == CAVE) {
            add(Enemy.BAT, 130, 200); add(Enemy.BAT, 500, 200); add(Enemy.BAT, 320, 190);
            add(Enemy.RED, 110, 110); add(Enemy.RED, 530, 110);
            if (!d.bossDead) add(Enemy.BOSS, 320, 100);
        }
        sfx.music(map == FARM ? "music_farm" : map == FOREST ? "music_forest" : "music_cave");
    }

    private void add(int type, float x, float y) { enemies.add(new Enemy(type, x, y)); }

    private void travel(int map, float x, float y) {
        spawn(map);
        d.x = x;
        d.y = y;
        fade = 1f;
        sfx.play("door");
        toast(map == FARM ? "Desa dan Kebun" : map == FOREST ? "Hutan Pinus" : "Gua Raja Slime");
        save();
    }

    private void say(String who, String text) {
        speaker = who;
        dialog = text;
        state = DIALOG;
        openedAt = clock;
    }

    private void toast(String text) {
        toast = text;
        toastTime = 2.2f;
    }

    private void fail(String text) {
        toast(text);
        sfx.play("error");
    }

    private void pop(String text, float x, float y, float r, float g, float b) {
        pops.add(new Pop(text, x, y, r, g, b));
    }

    private void sleep(boolean fainted) {
        d.day++;
        d.time = 0;
        d.energy = fainted ? 60 : 100;
        d.hp = 100;
        d.collectedToday = false;
        for (int c = 0; c < Data.COLS; c++) {
            for (int r = 0; r < Data.ROWS; r++) {
                if (d.plot[c][r] == Data.PLANTED && d.wet[c][r]) d.grow[c][r] += 60f;
                d.wet[c][r] = false;
            }
        }
        spawn(FARM);
        d.x = 88;
        d.y = 124;
        dir = DOWN;
        state = PLAY;
        fade = 1.5f;
        sfx.play("sleep");
        toast(fainted ? "Kamu ketiduran! Hari " + d.day : "Selamat pagi! Hari " + d.day);
        save();
    }

    private void die() {
        int lost = d.gold / 5;
        d.gold -= lost;
        d.hp = 100;
        d.energy = Math.max(d.energy, 50);
        spawn(FARM);
        d.x = 88;
        d.y = 124;
        fade = 1.5f;
        sfx.play("death");
        say("Kamu pingsan", "Seseorang membawamu pulang. Koin hilang: " + lost + ". Makan atau minum ramuan sebelum bertarung lagi.");
        save();
    }

    private String questText() {
        switch (d.quest) {
            case 0: return "Temui Pak Tani";
            case 1: return "Panen tanaman " + Math.min(d.harvested, 5) + "/5";
            case 2: return "Beli pedang besi (80 koin)";
            case 3: return "Kalahkan monster " + Math.min(d.kills, 8) + "/8";
            case 4: return "Kalahkan Raja Slime di gua";
            default: return "Tamat! Bebas berkebun";
        }
    }

    private void checkQuest() {
        int reward = 0;
        if (d.quest == 1 && d.harvested >= 5) reward = 30;
        else if (d.quest == 2 && d.sword >= 2) { reward = 20; d.kills = 0; }
        else if (d.quest == 3 && d.kills >= 8) reward = 50;
        else if (d.quest == 4 && d.bossDead) reward = 100;
        if (reward > 0) {
            d.quest++;
            d.gold += reward;
            sfx.play("quest");
            toast("Misi selesai! +" + reward + " koin");
            save();
            checkQuest(); // misalnya Raja Slime sudah kalah lebih dulu
        }
    }

    // ------------------------------------------------------------ sentuhan

    private float actionX() { return viewport.getWorldWidth() - 58; }
    private float actionY() { return viewport.getWorldHeight() - 58; }
    private float padY() { return viewport.getWorldHeight() - 56; }
    private float hotbarX() { return (int) (viewport.getWorldWidth() / 2 - 62); }

    private static boolean in(float px, float py, float x, float y, float w, float h) {
        return px >= x && px <= x + w && py >= y && py <= y + h;
    }

    private void tap(float x, float y, int pointer) {
        float w = viewport.getWorldWidth(), h = viewport.getWorldHeight();
        float cx = w / 2;
        if (state != PLAY && pointer < blocked.length) blocked[pointer] = true;
        switch (state) {
            case TITLE:
                if (Data.exists() && in(x, y, cx - 70, 110, 140, 28)) start(false);
                else if (in(x, y, cx - 70, 146, 140, 28)) {
                    if (Data.exists()) state = NEW_ASK; else start(true);
                }
                break;
            case NEW_ASK:
                if (in(x, y, cx - 100, 130, 90, 28)) start(true);
                else if (in(x, y, cx + 10, 130, 90, 28)) state = TITLE;
                break;
            case DIALOG:
            case WIN:
                if (clock - openedAt > 0.6f) state = PLAY; // cegah tertutup tak sengaja
                break;
            case SLEEP_ASK:
                if (in(x, y, cx - 100, 120, 90, 28)) sleep(false);
                else if (in(x, y, cx + 10, 120, 90, 28)) state = PLAY;
                break;
            case PAUSE:
                if (in(x, y, cx - 70, 130, 140, 24)) state = PLAY;
                else if (in(x, y, cx - 70, 160, 140, 24)) { save(); state = TITLE; sfx.music(""); }
                break;
            case SHOP:
                for (int i = 0; i < 6; i++) {
                    if (in(x, y, cx - 130, 40 + i * 25, 260, 23)) shop(i);
                }
                break;
            default:
                if (in(x, y, w - 30, 4, 26, 26)) {
                    state = PAUSE;
                    save();
                    if (pointer < blocked.length) blocked[pointer] = true;
                } else if (in(x, y, hotbarX(), h - 32, 124, 32)) {
                    int slot = MathUtils.clamp((int) ((x - hotbarX()) / 31), 0, 3);
                    if (slot == SEED && tool == SEED) seedKind = 1 - seedKind;
                    tool = slot;
                    sfx.play("ui");
                    if (tool == SEED) toast(seedKind == 0 ? "Benih wortel" : "Benih lobak");
                } else if (in(x, y, actionX() - 46, h - 40, 36, 36)) {
                    eat();
                } else if (in(x, y, actionX(), actionY(), 54, 54)) {
                    act(true);
                }
        }
    }

    private void shop(int item) {
        sfx.play("ui");
        if (item == 0) { if (pay(15)) d.carrotSeed += 5; }
        else if (item == 1) { if (pay(30)) d.turnipSeed += 5; }
        else if (item == 2) { if (pay(20)) d.potion++; }
        else if (item == 3) {
            if (d.sword >= 2) fail("Sudah punya pedang besi");
            else if (pay(80)) { d.sword = 2; toast("Pedang besi: serangan 2x lipat!"); }
        } else if (item == 4) {
            int total = d.carrot * 8 + d.turnip * 18 + d.egg * 6 + d.milk * 12;
            if (total == 0) fail("Tidak ada hasil untuk dijual");
            else {
                d.gold += total;
                d.carrot = d.turnip = d.egg = d.milk = 0;
                sfx.play("coin");
                toast("Terjual! +" + total + " koin");
            }
        } else state = PLAY;
        checkQuest();
        save();
    }

    private boolean pay(int price) {
        if (d.gold < price) { fail("Koin tidak cukup"); return false; }
        d.gold -= price;
        sfx.play("coin");
        return true;
    }

    private void eat() {
        if (d.hp >= 100 && d.energy >= 100) { fail("Masih kenyang"); return; }
        if (d.potion > 0 && d.hp <= 50) { d.potion--; d.hp = Math.min(100, d.hp + 60); }
        else if (d.carrot > 0) { d.carrot--; restore(15, 20); }
        else if (d.egg > 0) { d.egg--; restore(15, 20); }
        else if (d.milk > 0) { d.milk--; restore(20, 30); }
        else if (d.turnip > 0) { d.turnip--; restore(25, 35); }
        else if (d.potion > 0) { d.potion--; d.hp = Math.min(100, d.hp + 60); }
        else { fail("Tidak ada makanan"); return; }
        sfx.play("eat");
        pop("NYAM", d.x, d.y - 20, 0.6f, 1f, 0.6f);
    }

    private void restore(int hp, int energy) {
        d.hp = Math.min(100, d.hp + hp);
        d.energy = Math.min(100, d.energy + energy);
    }

    // ------------------------------------------------------------ aksi

    private float faceX() { return dir == LEFT ? -1 : dir == RIGHT ? 1 : 0; }
    private float faceY() { return dir == UP ? -1 : dir == DOWN ? 1 : 0; }

    /** Petak yang akan dikenai: di depan pemain, atau yang diinjak. */
    private int[] targetPlot() {
        if (d.map != FARM) return null;
        for (int reach = 12; reach >= 0; reach -= 12) {
            int c = MathUtils.floor((d.x + faceX() * reach - PLOT_X) / PITCH);
            int r = MathUtils.floor((d.y - 3 + faceY() * reach - PLOT_Y) / PITCH);
            if (c >= 0 && c < Data.COLS && r >= 0 && r < Data.ROWS) return new int[] {c, r};
        }
        return null;
    }

    private boolean near(float x, float y, float range) {
        return Math.abs(d.x - x) < range && Math.abs(d.y - y) < range;
    }

    /** fresh = tombol baru ditekan (bukan ditahan). Bicara hanya saat fresh. */
    private void act(boolean fresh) {
        if (actionCooldown > 0) return;
        actionCooldown = 0.32f;

        if (d.map == FARM) {
            if (fresh) {
                if (near(NPC[0][0], NPC[0][1], 28)) { state = SHOP; sfx.play("ui"); return; }
                if (near(NPC[1][0], NPC[1][1], 24)) { talkFarmer(); return; }
                if (near(NPC[2][0], NPC[2][1], 24)) {
                    say("Sari", d.collectedToday ? "Hewan-hewan sudah diurus hari ini. Datang lagi besok, ya!"
                            : "Berdirilah di dekat pagar kandang lalu tekan aksi untuk ambil susu dan telur.");
                    return;
                }
                if (near(88, 118, 18)) { state = SLEEP_ASK; return; }
                if (d.x > 424 && d.x < 618 && d.y > 222 && d.y < 358) {
                    if (d.collectedToday) fail("Sudah diambil hari ini");
                    else {
                        d.collectedToday = true;
                        d.egg += 2;
                        d.milk += 1;
                        sfx.play("harvest");
                        toast("Dapat 2 telur dan 1 susu");
                    }
                    return;
                }
            }
            int[] t = targetPlot();
            if (t != null && farm(t[0], t[1])) return;
        }
        if (tool == SWORD || d.map != FARM) attack();
    }

    private void talkFarmer() {
        sfx.play("ui");
        if (d.quest == 0) {
            d.quest = 1;
            say("Pak Tani", "Cangkul tanahnya, tanam benih, lalu siram. Tanaman hanya tumbuh kalau basah. "
                    + "Panen 5 kali, nanti kuberi hadiah!");
        } else if (d.gold < 15 && d.carrotSeed + d.turnipSeed == 0 && d.carrot + d.turnip == 0) {
            d.carrotSeed = 5;
            say("Pak Tani", "Kehabisan benih? Ini 5 benih wortel. Gratis!");
        } else if (d.quest == 1) say("Pak Tani", "Pilih cangkul, lalu benih, lalu penyiram. Panen saat tanaman sudah besar.");
        else if (d.quest == 2) say("Pak Tani", "Jual hasil panen ke pedagang di kanan atas, lalu beli pedang besi.");
        else if (d.quest == 3) say("Pak Tani", "Monster mengganas di hutan. Ikuti jalan ke timur. Bawa bekal!");
        else if (d.quest == 4) say("Pak Tani", "Raja Slime ada di gua, di utara hutan. Hati-hati saat ia menyeruduk.");
        else say("Pak Tani", "Kamu pahlawan desa ini! Terima kasih.");
        checkQuest();
        save();
    }

    private boolean farm(int c, int r) {
        float px = PLOT_X + c * PITCH + PITCH / 2f, py = PLOT_Y + r * PITCH + PITCH / 2f;
        if (d.ripe(c, r)) {
            if (d.kind[c][r] == 0) d.carrot++; else d.turnip++;
            d.plot[c][r] = Data.TILLED;
            d.grow[c][r] = 0;
            d.wet[c][r] = false;
            d.harvested++;
            pop(d.kind[c][r] == 0 ? "+WORTEL" : "+LOBAK", px, py - 10, 1f, 0.85f, 0.3f);
            sfx.play("harvest");
            checkQuest();
            return true;
        }
        if (tool == HOE && d.plot[c][r] == Data.GRASS) {
            if (!spend(2)) return true;
            d.plot[c][r] = Data.TILLED;
            animate(HOE);
            sfx.play("hoe");
            return true;
        }
        if (tool == SEED && d.plot[c][r] == Data.TILLED) {
            int have = seedKind == 0 ? d.carrotSeed : d.turnipSeed;
            if (have <= 0) { fail("Benih habis. Beli di pedagang"); return true; }
            if (seedKind == 0) d.carrotSeed--; else d.turnipSeed--;
            d.plot[c][r] = Data.PLANTED;
            d.kind[c][r] = seedKind;
            d.grow[c][r] = 0;
            sfx.play("plant");
            return true;
        }
        if (tool == CAN && d.plot[c][r] != Data.GRASS && !d.wet[c][r]) {
            if (!spend(1)) return true;
            d.wet[c][r] = true;
            animate(CAN);
            sfx.play("water");
            return true;
        }
        return false;
    }

    private boolean spend(int energy) {
        if (d.energy < energy) { fail("Lelah! Makan atau tidur dulu"); return false; }
        d.energy -= energy;
        return true;
    }

    private void animate(int which) {
        actionTool = which;
        actionTimer = 0.27f;
    }

    private void attack() {
        animate(SWORD);
        sfx.play("slash");
        float hx = d.x + faceX() * 14, hy = d.y - 7 + faceY() * 14;
        ArrayList<Enemy> summons = new ArrayList<Enemy>();
        for (Enemy e : enemies) {
            if (!e.alive) continue;
            float dx = e.x - hx, dy = e.y - e.size() / 2f + 1 - hy;
            float reach = 14 + e.radius();
            if (dx * dx + dy * dy > reach * reach) continue;
            int dmg = d.sword >= 2 ? 24 : 12;
            e.hp -= dmg;
            e.flash = 0.2f;
            float push = e.type == Enemy.BOSS ? 50 : 150;
            e.kx = faceX() * push;
            e.ky = faceY() * push;
            pop("-" + dmg, e.x, e.y - e.size(), 1f, 1f, 1f);
            sfx.play("hit");
            if (e.hp <= 0) {
                e.alive = false;
                e.respawn = 25f;
                d.gold += e.gold();
                d.kills++;
                pop("+" + e.gold(), e.x, e.y - 4, 1f, 0.85f, 0.3f);
                sfx.play("enemy_die");
                if (e.type == Enemy.BOSS) {
                    d.bossDead = true;
                    state = WIN;
                    openedAt = clock;
                    sfx.music("music_farm");
                }
                checkQuest();
                if (e.type == Enemy.BOSS) save();
            } else if (e.type == Enemy.BOSS && !e.summoned && e.hp <= e.maxHp() / 2) {
                e.summoned = true;
                for (int side = -1; side <= 1; side += 2) {
                    Enemy m = new Enemy(Enemy.GREEN, e.x + side * 40, e.y);
                    m.temporary = true;
                    summons.add(m);
                }
                sfx.play("boss_roar");
                toast("Raja Slime memanggil anak buah!");
            }
        }
        enemies.addAll(summons);
    }

    // ------------------------------------------------------------ pembaruan

    private boolean solid(float x, float y) {
        if (x < 6 || x > MapData.W - 6 || y < 12 || y > MapData.H - 1) return true;
        for (int[] s : MapData.SOLID[d.map]) {
            if (x + 5 > s[0] && x - 5 < s[0] + s[2] && y > s[1] && y - 6 < s[1] + s[3]) return true;
        }
        if (d.map == FARM) {
            for (float[] n : NPC) {
                if (Math.abs(x - n[0]) < 10 && Math.abs(y - n[1]) < 7) return true;
            }
        }
        return false;
    }

    private void update(float dt) {
        clock += dt;
        for (int i = 0; i < blocked.length; i++) if (!Gdx.input.isTouched(i)) blocked[i] = false;
        if (toastTime > 0) toastTime -= dt;
        if (fade > 0) fade -= dt * 2f;
        if (state != PLAY) { moving = false; return; }

        if (actionTimer > 0) actionTimer -= dt;
        if (actionCooldown > 0) actionCooldown -= dt;
        if (hurtTimer > 0) hurtTimer -= dt;
        if (shake > 0) shake -= dt;
        for (int i = pops.size() - 1; i >= 0; i--) {
            Pop p = pops.get(i);
            p.y -= 16 * dt;
            p.life -= dt;
            if (p.life <= 0) pops.remove(i);
        }

        d.time += dt;
        if (d.time >= DAY_LENGTH) { sleep(true); return; }
        for (int c = 0; c < Data.COLS; c++) {
            for (int r = 0; r < Data.ROWS; r++) {
                if (d.plot[c][r] == Data.PLANTED && d.wet[c][r]) d.grow[c][r] += dt;
            }
        }

        // Kontrol: tombol arah (bisa diagonal) dan tahan tombol aksi.
        float mx = 0, my = 0;
        boolean holding = false;
        for (int i = 0; i < 5; i++) {
            if (!Gdx.input.isTouched(i) || blocked[i]) continue;
            touch.set(Gdx.input.getX(i), Gdx.input.getY(i), 0);
            viewport.unproject(touch);
            float ux = touch.x - camera.position.x + viewport.getWorldWidth() / 2f;
            float uy = viewport.getWorldHeight() / 2f - (touch.y - camera.position.y);
            float px = ux - 56, py = uy - padY();
            if (px * px + py * py < 70 * 70 && px * px + py * py > 6 * 6) {
                float len = (float) Math.sqrt(px * px + py * py);
                // 8 arah
                mx = Math.abs(px / len) > 0.38f ? Math.signum(px) : 0;
                my = Math.abs(py / len) > 0.38f ? Math.signum(py) : 0;
            } else if (in(ux, uy, actionX(), actionY(), 54, 54)) holding = true;
        }

        moving = (mx != 0 || my != 0) && actionTimer <= 0;
        if (moving) {
            if (mx != 0 && (my == 0 || dir == LEFT || dir == RIGHT)) dir = mx < 0 ? LEFT : RIGHT;
            else dir = my < 0 ? UP : DOWN;
            float step = SPEED * dt * (mx != 0 && my != 0 ? 0.7071f : 1f);
            float oldX = d.x, oldY = d.y;
            if (!solid(d.x + mx * step, d.y)) d.x += mx * step;
            if (!solid(d.x, d.y + my * step)) d.y += my * step;
            moving = d.x != oldX || d.y != oldY;
        }
        if (moving) {
            int before = (int) (walkTime / 0.26f);
            walkTime += dt;
            if ((int) (walkTime / 0.26f) != before) sfx.play("step");
        } else walkTime = 0;

        if (holding) act(false);
        if (state != PLAY) return;

        // Pindah area
        if (d.map == FARM && d.x > MapData.W - 10 && d.y > 160 && d.y < 204) travel(FOREST, 22, d.y);
        else if (d.map == FOREST && d.x < 10 && d.y > 160 && d.y < 204) travel(FARM, MapData.W - 22, d.y);
        else if (d.map == FOREST && d.x > 308 && d.x < 352 && d.y < 50) travel(CAVE, 320, 340);
        else if (d.map == CAVE && d.y > MapData.H - 8) travel(FOREST, 330, 66);

        updateEnemies(dt);
    }

    private void updateEnemies(float dt) {
        for (int i = 0; i < enemies.size(); i++) {
            Enemy e = enemies.get(i);
            if (!e.alive) {
                if (e.type != Enemy.BOSS && !e.temporary) {
                    e.respawn -= dt;
                    if (e.respawn <= 0 && !near(e.homeX, e.homeY, 90)) e.revive();
                }
                continue;
            }
            e.anim += dt;
            if (e.flash > 0) e.flash -= dt;
            float dx = d.x - e.x, dy = d.y - e.y;
            float dist = (float) Math.sqrt(dx * dx + dy * dy);
            float vx = 0, vy = 0;
            boolean aggro = dist < (e.type == Enemy.BOSS ? 170 : 90);
            if (aggro && dist > 3) {
                float speed = e.speed();
                if (e.type == Enemy.BOSS) {
                    e.charge += dt;
                    float phase = e.charge % 4.5f;
                    if (phase > 3f && phase < 3.6f) speed = 0;          // ancang-ancang
                    else if (phase >= 3.6f) speed = 115;                // seruduk
                }
                vx = dx / dist * speed;
                vy = dy / dist * speed;
            } else if (!aggro) {
                e.wanderTime -= dt;
                if (e.wanderTime <= 0) {
                    e.wanderTime = MathUtils.random(1f, 2.5f);
                    boolean far = Math.abs(e.x - e.homeX) + Math.abs(e.y - e.homeY) > 40;
                    e.wx = far ? Math.signum(e.homeX - e.x) * 14 : MathUtils.random(-14f, 14f);
                    e.wy = far ? Math.signum(e.homeY - e.y) * 14 : MathUtils.random(-14f, 14f);
                }
                vx = e.wx;
                vy = e.wy;
            }
            vx += e.kx;
            vy += e.ky;
            e.kx *= Math.max(0, 1 - 10 * dt);
            e.ky *= Math.max(0, 1 - 10 * dt);
            float nx = e.x + vx * dt, ny = e.y + vy * dt;
            boolean flies = e.type == Enemy.BAT;
            if (flies) {
                e.x = MathUtils.clamp(nx, 54, MapData.W - 54);
                e.y = MathUtils.clamp(ny, 62, MapData.H - 34);
            } else {
                if (!solid(nx, e.y)) e.x = nx;
                if (!solid(e.x, ny)) e.y = ny;
            }

            float touchRange = e.radius() + 5;
            if (hurtTimer <= 0 && Math.abs(d.x - e.x) < touchRange && Math.abs(d.y - e.y) < touchRange) {
                d.hp = Math.max(0, d.hp - e.damage());
                hurtTimer = 1f;
                shake = 0.2f;
                pop("-" + e.damage(), d.x, d.y - 18, 1f, 0.35f, 0.3f);
                sfx.play("hurt");
                if (d.hp == 0) { die(); return; }
            }
        }
    }

    // ------------------------------------------------------------ gambar

    @Override
    public void render(float delta) {
        update(Math.min(delta, 1 / 20f));

        float w = viewport.getWorldWidth(), h = viewport.getWorldHeight();
        ScreenUtils.clear(0.08f, 0.07f, 0.09f, 1f);
        viewport.apply();

        float px = state == TITLE || state == NEW_ASK ? 290 : d.x;
        float py = state == TITLE || state == NEW_ASK ? 180 : d.y;
        float camX = w >= MapData.W ? MapData.W / 2f : MathUtils.clamp(px, w / 2, MapData.W - w / 2);
        float camY = h >= MapData.H ? MapData.H / 2f : MathUtils.clamp(MapData.H - py, h / 2, MapData.H - h / 2);
        camX = Math.round(camX - w / 2) + w / 2;
        camY = Math.round(camY - h / 2) + h / 2;
        float sx = shake > 0 ? MathUtils.random(-2, 2) : 0;
        camera.position.set(camX + sx, camY, 0);
        camera.update();
        game.batch.setProjectionMatrix(camera.combined);
        game.batch.begin();
        art.flip = MapData.H;
        drawWorld();

        // Lapisan UI: kembalikan kamera ke pojok layar.
        game.batch.end();
        float keepX = camera.position.x, keepY = camera.position.y;
        camera.position.set(w / 2, h / 2, 0);
        camera.update();
        game.batch.setProjectionMatrix(camera.combined);
        game.batch.begin();
        art.flip = h;
        drawUi(w, h);
        game.batch.end();
        camera.position.set(keepX, keepY, 0);
        camera.update();
    }

    private void drawWorld() {
        String[] maps = {"map_farm", "map_forest", "map_cave"};
        int map = state == TITLE || state == NEW_ASK ? FARM : d.map;
        art.img(maps[map], 0, 0, MapData.W, MapData.H);
        ArrayList<Body> bodies = new ArrayList<Body>();
        for (final int[] t : MapData.TREES[map]) {
            bodies.add(new Body(t[1], () -> art.img("tree", t[0] - 14, t[1] - 39, 28, 40)));
        }
        if (map == FARM) {
            drawPlots();
            String[] npc = {"npc_merchant", "npc_farmer", "npc_girl"};
            for (int i = 0; i < 3; i++) {
                final float nx = NPC[i][0], ny = NPC[i][1];
                final String name = npc[i];
                bodies.add(new Body(ny, () -> art.frame(name, 16, 16, 0, (int) (clock * 1.6f) % 2, (int) nx - 8, (int) ny - 16)));
            }
            bodies.add(new Body(292, () -> art.frame("cow", 32, 24, 0, (int) (clock * 2) % 4, 505, 268)));
            float[][] hens = {{465, 270}, {570, 320}, {470, 325}};
            for (int i = 0; i < hens.length; i++) {
                final float hx = hens[i][0] + Math.round(MathUtils.sin(clock * 0.7f + i * 2) * 8), hy = hens[i][1];
                final int f = (int) (clock * 4 + i) % 4;
                bodies.add(new Body(hy, () -> art.frame("chicken", 16, 16, 0, f, (int) hx - 8, (int) hy - 16)));
            }
        }
        if (state != TITLE && state != NEW_ASK) {
            for (final Enemy e : enemies) {
                if (!e.alive) continue;
                bodies.add(new Body(e.y, () -> drawEnemy(e)));
            }
            bodies.add(new Body(d.y, this::drawPlayer));
        }
        Collections.sort(bodies, new Comparator<Body>() {
            public int compare(Body a, Body b) { return Float.compare(a.y, b.y); }
        });
        for (Body b : bodies) b.draw.run();

        if (state == TITLE || state == NEW_ASK) return;
        for (Pop p : pops) art.textCenter(p.text, p.x, (int) p.y, 1, p.r, p.g, p.b);
        if (map == FARM) {
            float bob = Math.round(MathUtils.sin(clock * 4) * 2);
            if (d.quest == 0) art.text("!", NPC[1][0] - 3, NPC[1][1] - 34 + bob, 2, 1f, 0.9f, 0.2f);
            art.textCenter("TOKO", NPC[0][0], 76, 1, 1f, 0.95f, 0.7f);
            art.textCenter("RUMAH", 88, 30, 1, 1f, 0.95f, 0.7f);
            art.textCenter("HUTAN >", 610, 176, 1, 1f, 0.95f, 0.7f);
        }
    }

    private void drawPlots() {
        int[] target = state != TITLE && tool != SWORD ? targetPlot() : null;
        for (int c = 0; c < Data.COLS; c++) {
            for (int r = 0; r < Data.ROWS; r++) {
                float x = PLOT_X + c * PITCH, y = PLOT_Y + r * PITCH;
                if (d.plot[c][r] == Data.GRASS) {
                    art.rect(x + 1, y + 1, PITCH - 2, PITCH - 2, 0.42f, 0.55f, 0.22f, 0.35f);
                } else {
                    art.img("soil", x, y, PITCH - 1, PITCH - 1);
                    if (d.wet[c][r]) art.rect(x, y, PITCH - 1, PITCH - 1, 0.05f, 0.08f, 0.3f, 0.42f);
                }
                if (d.plot[c][r] == Data.PLANTED) {
                    if (d.ripe(c, r)) art.img(d.kind[c][r] == 0 ? "crops" : "crops_turnip", x + 1, y - 2, 16, 16);
                    else if (d.grow[c][r] >= Data.growTime(d.kind[c][r]) / 2) art.img("seed", x + 1, y - 1, 16, 16);
                    else art.img("seed", x + 5, y + 6, 8, 8);
                }
                if (target != null && target[0] == c && target[1] == r) {
                    art.rect(x, y, PITCH - 1, 1, 1f, 1f, 1f, 0.9f);
                    art.rect(x, y + PITCH - 2, PITCH - 1, 1, 1f, 1f, 1f, 0.9f);
                    art.rect(x, y, 1, PITCH - 1, 1f, 1f, 1f, 0.9f);
                    art.rect(x + PITCH - 2, y, 1, PITCH - 1, 1f, 1f, 1f, 0.9f);
                }
            }
        }
    }

    private void drawPlayer() {
        int x = Math.round(d.x), y = Math.round(d.y);
        art.rect(x - 6, y - 2, 12, 3, 0f, 0f, 0f, 0.25f);
        if (hurtTimer > 0.8f) {
            art.frame("player_hurt", 16, 16, 0, (int) (clock * 12) % 2, x - 8, y - 16);
        } else if (hurtTimer > 0 && (int) (clock * 14) % 2 == 0) {
            return;                                            // berkedip saat kebal
        } else if (actionTimer > 0) {
            String sheet = actionTool == SWORD ? "player_attack" : actionTool == HOE ? "player_hoe" : "player_water";
            int f = MathUtils.clamp((int) ((0.27f - actionTimer) / 0.09f), 0, 2);
            art.frame(sheet, 32, 32, dir, f, x - 16, y - 24);
        } else {
            // Kolom 1 -> 2 -> 3 -> 0: langsung melangkah begitu bergerak.
            int f = moving ? (1 + (int) (walkTime / 0.13f)) % 4 : 0;
            art.frame("player_walk", 16, 16, dir, f, x - 8, y - 16);
        }
    }

    private void drawEnemy(Enemy e) {
        int s = e.size();
        int x = Math.round(e.x), y = Math.round(e.y);
        art.rect(x - s / 3, y - 2, s * 2 / 3, 3, 0f, 0f, 0f, 0.25f);
        boolean telegraph = e.type == Enemy.BOSS && e.charge % 4.5f > 3f && e.charge % 4.5f < 3.6f;
        int f = (int) (e.anim * (telegraph ? 14 : 6)) % 4;
        int lift = e.type == Enemy.BAT ? 6 : 0;
        if (e.flash <= 0 || (int) (clock * 20) % 2 == 0) art.frame(e.sprite(), s, s, 0, f, x - s / 2, y - s - lift);
        if (telegraph) art.textCenter("!", x, y - s - 10, 2, 1f, 0.3f, 0.2f);
        if (e.hp < e.maxHp() && e.type != Enemy.BOSS) {
            art.rect(x - 8, y - s - lift - 4, 16, 3, 0.15f, 0.1f, 0.1f, 1f);
            art.rect(x - 7, y - s - lift - 3, 14f * e.hp / e.maxHp(), 1, 1f, 0.3f, 0.25f, 1f);
        }
    }

    private void button(float x, float y, float w, float h, String label) {
        art.panel(x, y, w, h);
        art.textCenter(label, x + w / 2, (int) (y + h / 2 - 3), 1, 1f, 0.95f, 0.8f);
    }

    private void bar(float y, int value, float r, float g, float b) {
        art.rect(22, y, 74, 9, 0.18f, 0.14f, 0.14f, 1f);
        art.rect(23, y + 1, 72f * value / 100f, 7, r, g, b, 1f);
        art.text(String.valueOf(value), 26, y + 1, 1, 1f, 1f, 1f);
    }

    private void drawUi(float w, float h) {
        float cx = (int) (w / 2);
        if (state == TITLE || state == NEW_ASK) {
            art.rect(0, 0, w, h, 0f, 0f, 0f, 0.45f);
            art.textCenter("KEBUN RPG", cx, 46, 5, 1f, 0.85f, 0.3f);
            art.textCenter("Berkebun, bertarung, selamatkan desa", cx, 90, 1, 1f, 1f, 1f);
            if (state == TITLE) {
                if (Data.exists()) button(cx - 70, 110, 140, 28, "LANJUTKAN");
                button(cx - 70, 146, 140, 28, "MAIN BARU");
            } else {
                art.textCenter("Data lama akan dihapus. Yakin?", cx, 112, 1, 1f, 0.6f, 0.5f);
                button(cx - 100, 130, 90, 28, "YA, BARU");
                button(cx + 10, 130, 90, 28, "BATAL");
            }
            return;
        }

        // Gelap saat sore/malam dan di dalam gua.
        float hour = 6 + d.time / DAY_LENGTH * 18;
        float night = d.map == CAVE ? 0.2f : MathUtils.clamp((hour - 17) / 4f, 0f, 1f) * 0.45f;
        if (night > 0) art.rect(0, 0, w, h, 0.04f, 0.04f, 0.2f, night);

        art.img("heart", 6, 4, 13, 13);
        bar(6, d.hp, 0.85f, 0.24f, 0.22f);
        art.text("E", 9, 19, 1, 0.5f, 0.9f, 1f);
        bar(18, d.energy, 0.2f, 0.6f, 0.8f);
        art.img("coin", 6, 30, 12, 12);
        art.text(String.valueOf(d.gold), 22, 33, 1, 1f, 0.85f, 0.3f);
        int hh = (int) hour % 24, mm = (int) ((hour - (int) hour) * 6) * 10;
        art.text("Hari " + d.day + "  " + (hh < 10 ? "0" : "") + hh + ":" + (mm < 10 ? "0" : "") + mm, 6, 46, 1, 1f, 1f, 1f);
        art.textCenter(questText(), cx + 12, 6, 1, 1f, 0.95f, 0.6f);
        button(w - 30, 4, 26, 26, "II");

        for (Enemy e : enemies) {
            if (e.type == Enemy.BOSS && e.alive) {
                art.textCenter("RAJA SLIME", cx, 20, 1, 1f, 0.5f, 0.4f);
                art.rect(cx - 70, 30, 140, 7, 0.15f, 0.1f, 0.1f, 1f);
                art.rect(cx - 69, 31, 138f * e.hp / e.maxHp(), 5, 0.9f, 0.2f, 0.3f, 1f);
            }
        }

        // Tombol arah, aksi, makan
        art.img("btn_up", 43, padY() - 40, 26, 26);
        art.img("btn_down", 43, padY() + 14, 26, 26);
        art.img("btn_left", 16, padY() - 13, 26, 26);
        art.img("btn_right", 70, padY() - 13, 26, 26);
        art.img("btn_action", actionX(), actionY(), 54, 54);
        button(actionX() - 46, h - 40, 36, 36, "");
        art.img("icon_potion", actionX() - 36, h - 36, 16, 16);
        art.textCenter("MAKAN", actionX() - 28, h - 17, 1, 1f, 1f, 1f);

        // Pilihan alat
        String[] icons = {"sword", "icon_hoe", "icon_can", seedKind == 0 ? "crops" : "crops_turnip"};
        for (int i = 0; i < 4; i++) {
            float x = hotbarX() + i * 31;
            if (i == tool) art.rect(x - 1, h - 33, 30, 30, 1f, 0.9f, 0.3f, 1f);
            art.panel(x, h - 32, 28, 28);
            art.img(icons[i], x + 6, h - 26, 16, 16);
        }
        art.text(String.valueOf(seedKind == 0 ? d.carrotSeed : d.turnipSeed), hotbarX() + 96, h - 13, 1, 1f, 1f, 1f);

        if (toastTime > 0) art.textCenter(toast, cx, h - 46, 1, 1f, 1f, 1f);

        if (state == DIALOG) {
            ArrayList<String> lines = Art.wrap(dialog, 46);
            float ph = 34 + lines.size() * 11;
            art.panel(cx - 148, h - ph - 8, 296, ph);
            art.text(speaker, cx - 138, h - ph, 1, 1f, 0.85f, 0.3f);
            for (int i = 0; i < lines.size(); i++) art.text(lines.get(i), cx - 138, h - ph + 14 + i * 11, 1, 1f, 1f, 1f);
            art.text("Ketuk untuk tutup", cx + 38, h - 19, 1, 0.7f, 0.7f, 0.7f);
        } else if (state == SHOP) {
            art.panel(cx - 140, 8, 280, 208);
            art.textCenter("TOKO - koin: " + d.gold, cx, 17, 1, 1f, 0.85f, 0.3f);
            art.textCenter("Punya: wortel " + d.carrot + "  lobak " + d.turnip + "  telur " + d.egg + "  susu " + d.milk,
                    cx, 29, 1, 0.8f, 0.8f, 0.8f);
            String[] items = {"5 benih wortel - 15 koin", "5 benih lobak - 30 koin", "Ramuan (" + d.potion + ") - 20 koin",
                    d.sword >= 2 ? "Pedang besi (sudah punya)" : "Pedang besi - 80 koin", "JUAL SEMUA HASIL", "TUTUP"};
            for (int i = 0; i < items.length; i++) button(cx - 130, 40 + i * 25, 260, 23, items[i]);
            if (toastTime > 0) art.textCenter(toast, cx, 198, 1, 1f, 0.7f, 0.5f);
        } else if (state == PAUSE) {
            art.panel(cx - 110, 30, 220, 164);
            art.textCenter("JEDA", cx, 42, 2, 1f, 0.85f, 0.3f);
            art.textCenter("Wortel " + d.carrot + "   Lobak " + d.turnip, cx, 66, 1, 1f, 1f, 1f);
            art.textCenter("Telur " + d.egg + "   Susu " + d.milk + "   Ramuan " + d.potion, cx, 79, 1, 1f, 1f, 1f);
            art.textCenter("Benih: wortel " + d.carrotSeed + ", lobak " + d.turnipSeed, cx, 92, 1, 1f, 1f, 1f);
            art.textCenter("Pedang " + (d.sword >= 2 ? "besi" : "kayu"), cx, 105, 1, 1f, 1f, 1f);
            button(cx - 70, 130, 140, 24, "LANJUT MAIN");
            button(cx - 70, 160, 140, 24, "SIMPAN DAN KELUAR");
        } else if (state == SLEEP_ASK) {
            art.panel(cx - 120, 66, 240, 92);
            art.textCenter("Tidur sampai besok?", cx, 80, 1, 1f, 1f, 1f);
            art.textCenter("(permainan disimpan)", cx, 96, 1, 0.7f, 0.7f, 0.7f);
            button(cx - 100, 120, 90, 28, "TIDUR");
            button(cx + 10, 120, 90, 28, "BATAL");
        } else if (state == WIN) {
            art.panel(cx - 130, 50, 260, 120);
            art.textCenter("KAMU MENANG!", cx, 68, 3, 1f, 0.85f, 0.3f);
            art.textCenter("Raja Slime kalah. Desa aman.", cx, 104, 1, 1f, 1f, 1f);
            art.textCenter("Hari ke-" + d.day + "  Koin " + d.gold, cx, 120, 1, 1f, 1f, 1f);
            art.textCenter("Ketuk untuk terus bermain", cx, 148, 1, 0.7f, 0.7f, 0.7f);
        }

        if (fade > 0) art.rect(0, 0, w, h, 0f, 0f, 0f, Math.min(1f, fade));
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, false);
    }

    @Override
    public void pause() {
        save();
    }

    @Override
    public void dispose() {
        save();
        art.dispose();
        sfx.dispose();
    }
}
