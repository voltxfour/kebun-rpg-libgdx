package com.kebunrpg.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.badlogic.gdx.utils.viewport.Viewport;

public class PlayScreen extends ScreenAdapter {
    private final GameMain game;
    private final OrthographicCamera camera;
    private final Viewport viewport;

    private Texture mapTex, playerTex, slimeTex, soilTex, seedTex, cropReadyTex, whiteTex;
    private Texture heartTex, coinTex, upTex, downTex, leftTex, rightTex, actionTex;

    private float playerX = 295f;
    private float playerY = 126f;
    private final float playerSpeed = 75f;
    private int playerHp = 100;
    private int gold = 0;
    private float attackCooldown = 0f;
    private float hurtCooldown = 0f;

    private static final int TILE = 16;
    private static final int COLS = 11;
    private static final int ROWS = 7;
    private static final float FARM_ORIGIN_X = 77f;
    private static final float FARM_ORIGIN_Y = 73f;
    private static final int PITCH = 19; // jarak antar petak
    private static final int CHAR = 20;  // ukuran karakter di layar
    private final int[][] plotState = new int[COLS][ROWS];
    private final float[][] growTimer = new float[COLS][ROWS];

    private float slimeX = 384f;
    private float slimeY = 126f;
    private int slimeHp = 30;
    private boolean slimeAlive = true;
    private float slimeRespawnTimer = 0f;

    private final Rectangle btnUp = new Rectangle(38, 66, 26, 26);
    private final Rectangle btnDown = new Rectangle(38, 12, 26, 26);
    private final Rectangle btnLeft = new Rectangle(10, 39, 26, 26);
    private final Rectangle btnRight = new Rectangle(66, 39, 26, 26);
    private final Rectangle btnAction = new Rectangle(405, 22, 54, 42);

    private final Vector3 touchPoint = new Vector3();

    public PlayScreen(GameMain game) {
        this.game = game;
        camera = new OrthographicCamera();
        viewport = new FitViewport(GameMain.VIRTUAL_WIDTH, GameMain.VIRTUAL_HEIGHT, camera);

        mapTex = loadPixelOrFallback("sprites/map.png", new Color(0.22f, 0.48f, 0.25f, 1f));
        playerTex = loadPixelOrFallback("sprites/player.png", Color.ROYAL);
        slimeTex = loadPixelOrFallback("sprites/slime.png", Color.LIME);
        soilTex = loadPixelOrFallback("sprites/soil.png", new Color(0.45f, 0.28f, 0.15f, 1f));
        seedTex = loadPixelOrFallback("sprites/seed.png", new Color(0.65f, 0.85f, 0.25f, 1f));
        cropReadyTex = loadPixelOrFallback("sprites/crops.png", Color.ORANGE);
        heartTex = loadPixelOrFallback("sprites/heart.png", Color.RED);
        coinTex = loadPixelOrFallback("sprites/coin.png", Color.GOLD);
        upTex = loadPixelOrFallback("sprites/btn_up.png", Color.LIGHT_GRAY);
        downTex = loadPixelOrFallback("sprites/btn_down.png", Color.LIGHT_GRAY);
        leftTex = loadPixelOrFallback("sprites/btn_left.png", Color.LIGHT_GRAY);
        rightTex = loadPixelOrFallback("sprites/btn_right.png", Color.LIGHT_GRAY);
        actionTex = loadPixelOrFallback("sprites/btn_action.png", Color.LIGHT_GRAY);
        whiteTex = makeSolidPixel(Color.WHITE);
    }

    private Texture loadPixelOrFallback(String internalPath, Color fallbackColor) {
        Texture tex;
        if (Gdx.files.internal(internalPath).exists()) {
            tex = new Texture(Gdx.files.internal(internalPath));
        } else {
            tex = makeSolidPixel(fallbackColor);
        }
        tex.setFilter(TextureFilter.Nearest, TextureFilter.Nearest);
        return tex;
    }

    private Texture makeSolidPixel(Color color) {
        Pixmap pm = new Pixmap(TILE, TILE, Pixmap.Format.RGBA8888);
        pm.setColor(color);
        pm.fill();
        Texture t = new Texture(pm);
        t.setFilter(TextureFilter.Nearest, TextureFilter.Nearest);
        pm.dispose();
        return t;
    }

    @Override
    public void render(float delta) {
        update(delta);

        ScreenUtils.clear(0.22f, 0.48f, 0.25f, 1f);
        camera.update();
        game.batch.setProjectionMatrix(camera.combined);

        game.batch.begin();

        game.batch.draw(mapTex, 0, 0, GameMain.VIRTUAL_WIDTH, GameMain.VIRTUAL_HEIGHT);

        for (int c = 0; c < COLS; c++) {
            for (int r = 0; r < ROWS; r++) {
                float x = FARM_ORIGIN_X + c * PITCH;
                float y = FARM_ORIGIN_Y + r * PITCH;
                game.batch.draw(soilTex, x, y, PITCH - 1, PITCH - 1);
                if (plotState[c][r] == 1) {
                    game.batch.draw(seedTex, x + 1, y + 2, 16, 16);
                } else if (plotState[c][r] == 2) {
                    game.batch.draw(cropReadyTex, x, y + 3, 18, 18);
                }
            }
        }

        if (slimeAlive) {
            game.batch.draw(slimeTex, slimeX, slimeY, CHAR, CHAR);
        }
        game.batch.draw(playerTex, playerX, playerY, CHAR, CHAR);

        drawBar(heartTex, GameMain.VIRTUAL_HEIGHT - 20, playerHp / 100f, 0.88f, 0.24f, 0.22f);
        drawBar(coinTex, GameMain.VIRTUAL_HEIGHT - 36, Math.min(1f, gold / 30f), 0.98f, 0.78f, 0.22f);

        draw(upTex, btnUp);
        draw(downTex, btnDown);
        draw(leftTex, btnLeft);
        draw(rightTex, btnRight);
        game.batch.draw(actionTex, btnAction.x + 6, btnAction.y, 42, 42);

        game.batch.end();
    }

    private void draw(Texture t, Rectangle r) {
        game.batch.draw(t, r.x, r.y, r.width, r.height);
    }

    private void drawBar(Texture icon, float y, float fill, float red, float green, float blue) {
        game.batch.draw(icon, 8, y, 14, 14);
        game.batch.setColor(0.18f, 0.14f, 0.14f, 1f);
        game.batch.draw(whiteTex, 24, y + 2, 72, 10);
        game.batch.setColor(red, green, blue, 1f);
        game.batch.draw(whiteTex, 26, y + 4, 68 * fill, 6);
        game.batch.setColor(Color.WHITE);
    }

    private void update(float delta) {
        if (attackCooldown > 0f) attackCooldown -= delta;
        if (hurtCooldown > 0f) hurtCooldown -= delta;

        for (int c = 0; c < COLS; c++) {
            for (int r = 0; r < ROWS; r++) {
                if (plotState[c][r] == 1) {
                    growTimer[c][r] += delta;
                    if (growTimer[c][r] >= 6f) {
                        plotState[c][r] = 2;
                    }
                }
            }
        }

        for (int i = 0; i < 5; i++) {
            if (!Gdx.input.isTouched(i)) continue;
            touchPoint.set(Gdx.input.getX(i), Gdx.input.getY(i), 0);
            viewport.unproject(touchPoint);

            if (btnUp.contains(touchPoint.x, touchPoint.y)) playerY += playerSpeed * delta;
            if (btnDown.contains(touchPoint.x, touchPoint.y)) playerY -= playerSpeed * delta;
            if (btnLeft.contains(touchPoint.x, touchPoint.y)) playerX -= playerSpeed * delta;
            if (btnRight.contains(touchPoint.x, touchPoint.y)) playerX += playerSpeed * delta;

            if (btnAction.contains(touchPoint.x, touchPoint.y) && attackCooldown <= 0f) {
                performSmartAction();
                attackCooldown = 0.35f;
            }
        }

        playerX = MathUtils.clamp(playerX, 0, GameMain.VIRTUAL_WIDTH - CHAR);
        playerY = MathUtils.clamp(playerY, 0, GameMain.VIRTUAL_HEIGHT - CHAR);

        if (slimeAlive) {
            if (playerX > 320f) {
                float dx = playerX - slimeX;
                float dy = playerY - slimeY;
                float dist = (float) Math.sqrt(dx * dx + dy * dy);
                if (dist > 4f) {
                    slimeX += (dx / dist) * 32f * delta;
                    slimeY += (dy / dist) * 32f * delta;
                }
                if (dist < 14f) {
                    if (hurtCooldown <= 0f) {
                        playerHp = Math.max(0, playerHp - 10);
                        hurtCooldown = 0.8f;
                        if (playerHp == 0) { playerHp = 100; playerX = 295f; playerY = 126f; }
                    }
                }
            }
        } else {
            slimeRespawnTimer += delta;
            if (slimeRespawnTimer >= 5f) {
                slimeAlive = true;
                slimeHp = 30;
                slimeX = 384f;
                slimeY = 126f;
                slimeRespawnTimer = 0f;
            }
        }
    }

    private void performSmartAction() {
        if (slimeAlive) {
            float dist = Vector3.dst(playerX, playerY, 0, slimeX, slimeY, 0);
            if (dist <= 28f) {
                slimeHp -= 10;
                if (slimeHp <= 0) {
                    slimeAlive = false;
                    gold += 5;
                }
                return;
            }
        }

        int col = (int) (MathUtils.floor((playerX + CHAR / 2f - FARM_ORIGIN_X) / PITCH));
        int row = (int) (MathUtils.floor((playerY + CHAR / 4f - FARM_ORIGIN_Y) / PITCH));
        if (col >= 0 && col < COLS && row >= 0 && row < ROWS) {
            if (plotState[col][row] == 0) {
                plotState[col][row] = 1;
                growTimer[col][row] = 0f;
            } else if (plotState[col][row] == 2) {
                plotState[col][row] = 0;
                gold += 3;
                playerHp = Math.min(100, playerHp + 15);
            }
        }
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, true);
    }

    @Override
    public void dispose() {
        for (Texture t : new Texture[] {mapTex, playerTex, slimeTex, soilTex, seedTex, cropReadyTex,
                whiteTex, heartTex, coinTex, upTex, downTex, leftTex, rightTex, actionTex}) {
            t.dispose();
        }
    }
}
