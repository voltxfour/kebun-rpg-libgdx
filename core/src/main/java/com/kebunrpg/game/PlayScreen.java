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

    private Texture playerTex;
    private Texture slimeTex;
    private Texture soilTex;
    private Texture seedTex;
    private Texture cropReadyTex;
    private Texture uiBtnTex;

    private float playerX = 120f;
    private float playerY = 120f;
    private final float playerSpeed = 75f;
    private int playerHp = 100;
    private int gold = 0;
    private float attackCooldown = 0f;
    private float hurtCooldown = 0f;

    private static final int TILE = 16;
    private static final int COLS = 11;
    private static final int ROWS = 7;
    private static final float FARM_ORIGIN_X = 64f;
    private static final float FARM_ORIGIN_Y = 80f;
    private final int[][] plotState = new int[COLS][ROWS];
    private final float[][] growTimer = new float[COLS][ROWS];

    private float slimeX = 360f;
    private float slimeY = 140f;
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

        playerTex = loadPixelOrFallback("sprites/player.png", Color.ROYAL);
        slimeTex = loadPixelOrFallback("sprites/slime.png", Color.LIME);
        soilTex = makeSolidPixel(new Color(0.45f, 0.28f, 0.15f, 1f));
        seedTex = makeSolidPixel(new Color(0.65f, 0.85f, 0.25f, 1f));
        cropReadyTex = loadPixelOrFallback("sprites/crops.png", Color.ORANGE);
        uiBtnTex = makeSolidPixel(new Color(1f, 1f, 1f, 0.35f));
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

        for (int c = 0; c < COLS; c++) {
            for (int r = 0; r < ROWS; r++) {
                float x = FARM_ORIGIN_X + c * TILE;
                float y = FARM_ORIGIN_Y + r * TILE;
                game.batch.draw(soilTex, x, y, TILE - 1, TILE - 1);
                if (plotState[c][r] == 1) {
                    game.batch.draw(seedTex, x + 4, y + 4, 8, 8);
                } else if (plotState[c][r] == 2) {
                    game.batch.draw(cropReadyTex, x + 2, y + 2, 12, 12);
                }
            }
        }

        if (slimeAlive) {
            game.batch.draw(slimeTex, slimeX, slimeY, TILE, TILE);
        }

        game.batch.draw(playerTex, playerX, playerY, TILE, TILE);

        game.batch.setColor(Color.RED);
        game.batch.draw(uiBtnTex, 10, GameMain.VIRTUAL_HEIGHT - 16, Math.max(0, playerHp), 8);
        game.batch.setColor(Color.GOLD);
        game.batch.draw(uiBtnTex, 10, GameMain.VIRTUAL_HEIGHT - 28, Math.min(120, gold * 4), 6);
        game.batch.setColor(Color.WHITE);

        drawRect(btnUp);
        drawRect(btnDown);
        drawRect(btnLeft);
        drawRect(btnRight);
        drawRect(btnAction);

        game.batch.end();
    }

    private void drawRect(Rectangle r) {
        game.batch.draw(uiBtnTex, r.x, r.y, r.width, r.height);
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

        playerX = MathUtils.clamp(playerX, 0, GameMain.VIRTUAL_WIDTH - TILE);
        playerY = MathUtils.clamp(playerY, 0, GameMain.VIRTUAL_HEIGHT - TILE);

        if (slimeAlive) {
            if (playerX > 250f) {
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
                        if (playerHp == 0) { playerHp = 100; playerX = 120f; playerY = 120f; }
                    }
                }
            }
        } else {
            slimeRespawnTimer += delta;
            if (slimeRespawnTimer >= 5f) {
                slimeAlive = true;
                slimeHp = 30;
                slimeX = 360f;
                slimeY = 140f;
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

        int col = (int) ((playerX + TILE / 2f - FARM_ORIGIN_X) / TILE);
        int row = (int) ((playerY + TILE / 2f - FARM_ORIGIN_Y) / TILE);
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
        playerTex.dispose();
        slimeTex.dispose();
        soilTex.dispose();
        seedTex.dispose();
        cropReadyTex.dispose();
        uiBtnTex.dispose();
    }
}
