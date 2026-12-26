package com.kebunrpg.game;

/** Satu musuh. Posisi = titik kaki. */
final class Enemy {
    static final int GREEN = 0, BLUE = 1, SHROOM = 2, BAT = 3, RED = 4, BOSS = 5;
    private static final String[] SPRITE = {"slime_green", "slime_blue", "mushroom", "bat", "slime_red", "boss_slime"};
    private static final int[] HP = {30, 45, 55, 25, 70, 320};
    private static final int[] DAMAGE = {8, 10, 12, 8, 15, 20};
    private static final int[] GOLD = {4, 6, 8, 6, 12, 150};
    private static final float[] SPEED = {30, 34, 24, 52, 38, 30};

    final int type;
    final float homeX, homeY;
    float x, y, anim, flash, respawn, kx, ky, wanderTime, wx, wy, charge;
    int hp;
    boolean alive = true, summoned = false, temporary = false;

    Enemy(int type, float x, float y) {
        this.type = type;
        this.x = homeX = x;
        this.y = homeY = y;
        hp = HP[type];
    }

    String sprite() { return SPRITE[type]; }
    int maxHp() { return HP[type]; }
    int damage() { return DAMAGE[type]; }
    int gold() { return GOLD[type]; }
    float speed() { return SPEED[type]; }
    int size() { return type == BOSS ? 32 : 16; }
    float radius() { return type == BOSS ? 14f : 7f; }

    void revive() {
        alive = true;
        hp = HP[type];
        x = homeX;
        y = homeY;
        kx = ky = flash = 0;
        summoned = false;
    }
}
