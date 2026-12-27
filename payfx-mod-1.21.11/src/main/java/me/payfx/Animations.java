package me.payfx;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;

import java.util.ArrayDeque;
import java.util.Locale;
import java.util.Random;

/** All drawing is done with rectangles, so there are no texture files. */
public class Animations {
    private record Pay(String name, double amount, int tier) {}

    private static final ArrayDeque<Pay> QUEUE = new ArrayDeque<>();
    private static final float[] LENGTH = {0, 3, 4.5f, 8, 9, 10, 13};
    private static final String[] TITLE = {"", "CHA-CHING!", "MONEY RAIN!", "ALIEN BANK HEIST!",
            "METEOR OF MONEY!", "GOLDEN DRAGON!", "BLACK HOLE BILLIONAIRE!"};
    private static Pay current;
    private static long start;
    private static int cue;
    private static DrawContext g;
    private static int w, h;

    static void queue(String name, double a) {
        int tier = a >= 1e9 ? 6 : a >= 1e8 ? 5 : a >= 1e7 ? 4 : a >= 1e6 ? 3 : a >= 1e5 ? 2 : 1;
        if (QUEUE.size() < 20) QUEUE.add(new Pay(name, a, tier));
    }

    static void clear() {
        QUEUE.clear();
        current = null;
    }

    static void render(DrawContext context, RenderTickCounter counter) {
        if (current == null) {
            current = QUEUE.poll();
            if (current == null) return;
            start = System.currentTimeMillis();
            cue = 0;
        }
        float t = (System.currentTimeMillis() - start) / 1000f;
        if (t > LENGTH[current.tier]) {
            current = null;
            return;
        }
        g = context;
        w = g.getScaledWindowWidth();
        h = g.getScaledWindowHeight();
        switch (current.tier) {
            case 1 -> small(t);
            case 2 -> rain(t);
            case 3 -> ufo(t);
            case 4 -> meteor(t);
            case 5 -> dragon(t);
            default -> blackHole(t);
        }
        banner(t);
    }

    // ---------- tier 1 and 2 ----------
    private static void small(float t) {
        once(0, 0, SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.2f);
        burst(w / 2f, h * .45f, t, 25, 90);
    }

    private static void rain(float t) {
        once(0, 0, SoundEvents.ENTITY_PLAYER_LEVELUP, 1.2f);
        rainFall(t, 70);
    }

    // ---------- tier 3: UFO steals a bank and throws money ----------
    private static void ufo(float t) {
        once(0, 0, SoundEvents.BLOCK_BEACON_ACTIVATE, 1.5f);
        once(1, 2, SoundEvents.BLOCK_BEACON_POWER_SELECT, .7f);
        once(2, 4.5f, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f);
        fill(0, 0, w, h, fade(0x66000022, Math.min(1, t)));
        float ux = t < 1.5f ? lerp(-80, w / 2f, ease(t / 1.5f))
                : t > 6.5f ? lerp(w / 2f, w + 100, ease((t - 6.5f) / 1.5f)) : w / 2f;
        float uy = h * .28f + (float) Math.sin(t * 4) * 4;
        float lift = ease((t - 2) / 2.5f);
        if (t > 1.5f && t < 4.6f) // tractor beam
            for (int y = (int) uy + 8; y < h - 20; y += 3) {
                int half = 14 + (int) ((y - uy) * .3f);
                fill(ux - half, y, ux + half, y + 3, (y / 3 + (int) (t * 12)) % 4 == 0 ? 0x8890FFB0 : 0x4450FF90);
            }
        if (lift < 1) bank(w / 2f, lerp(h - 20, uy + 8, lift), 1 - lift * .8f);
        saucer(ux, uy, 1.4f, t);
        if (t > 4.5f) {
            burst(ux, uy + 10, t - 4.5f, 60, 140);
            rainFall(t - 4.5f, 60);
        }
    }

    // ---------- tier 4: meteor destroys the bank ----------
    private static void meteor(float t) {
        once(0, 0, SoundEvents.ENTITY_BLAZE_SHOOT, .5f);
        once(1, 2.5f, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1f);
        once(2, 3, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f);
        fill(0, 0, w, h, fade(0x66330800, Math.min(1, t)));
        float bx = w / 2f, by = h - 25;
        if (t < 2.5f) {
            bank(bx, by, 1.3f);
            float p = t / 2.5f;
            p *= p;
            for (int i = 12; i >= 0; i--) {
                float q = Math.max(0, p - i * .025f);
                circle(lerp(w + 40, bx, q), lerp(-40, by - 30, q), 30 - i * 2,
                        i == 0 ? 0xFFFFD700 : fade(0xFFFF6A00, 1 - i / 13f));
            }
        } else {
            float a = t - 2.5f;
            shake(a);
            for (int i = 0; i < 3; i++) ring(bx, by, (a - i * .2f) * w * .7f, 0xFFFFC040, 1 - a / 1.5f);
            burst(bx, by, a, 120, 260);
            burst(bx, by - 40, a - .8f, 80, 180);
            rainFall(a, 90);
            end();
            fill(0, 0, w, h, fade(0xFFFFFFFF, 1 - a * 2));
        }
    }

    // ---------- tier 5: golden dragon ----------
    private static void dragon(float t) {
        once(0, 0, SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 1f);
        once(1, 3, SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 1.4f);
        once(2, 6, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f);
        fill(0, 0, w, h, fade(0x88200030, Math.min(1, t)));
        rainFall(t, 120);
        for (int i = 22; i >= 0; i--) { // body follows a wavy path
            float q = t - i * .07f;
            float x = w / 2f + (float) Math.sin(q * 1.1f) * w * .42f;
            float y = h * .42f + (float) Math.sin(q * 2.3f) * h * .2f;
            float r = 16 - i * .55f;
            if (i == 5) {
                float flap = (float) Math.sin(t * 7) * 45;
                triangle(x - 10, y, x - 80, y - 20 - flap, x - 25, y + 25, 0xFFD99400);
                triangle(x + 10, y, x + 80, y - 20 - flap, x + 25, y + 25, 0xFFD99400);
            }
            circle(x, y, r, i % 2 == 0 ? 0xFFFFC400 : 0xFFFFE066);
            if (i == 0) {
                triangle(x - 12, y - 10, x - 18, y - 32, x - 3, y - 14, 0xFFFFF3C0);
                triangle(x + 12, y - 10, x + 18, y - 32, x + 3, y - 14, 0xFFFFF3C0);
                circle(x - 6, y - 4, 3, 0xFFFF0000);
                circle(x + 6, y - 4, 3, 0xFFFF0000);
                if (t > 2) burst(x, y + 8, (t % .9f), 30, 150);
            }
        }
        for (int i = 0; i < 6; i++) firework(t - 3 - i * .8f, i);
    }

    // ---------- tier 6: black hole, supernova, UFO fleet ----------
    private static void blackHole(float t) {
        once(0, 0, SoundEvents.BLOCK_END_PORTAL_SPAWN, .8f);
        once(1, 5, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, .7f);
        once(2, 5.2f, SoundEvents.ENTITY_ENDER_DRAGON_DEATH, 1.3f);
        once(3, 7, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f);
        float cx = w / 2f, cy = h / 2f;
        fill(0, 0, w, h, fade(0xDD05000F, Math.min(1, t)));
        Random r = new Random(7);
        for (int i = 0; i < 150; i++) {
            float x = r.nextInt(w), y = r.nextInt(h);
            float pull = t < 5 ? ease(t / 5) * r.nextFloat() : 0;
            fill(lerp(x, cx, pull), lerp(y, cy, pull), lerp(x, cx, pull) + 2, lerp(y, cy, pull) + 2, 0xFFFFFFFF);
        }
        if (t < 5) {
            shake(5 - t);
            for (int i = 0; i < 220; i++) {
                float d = (r.nextFloat() + 1 - t * .15f) % 1;
                float ang = i * .7f + t * (2 + (1 - d) * 6);
                float x = cx + (float) Math.cos(ang) * d * w * .5f;
                float y = cy + (float) Math.sin(ang) * d * h * .35f;
                fill(x, y, x + 4, y + 3, i % 3 == 0 ? 0xFFFF55DD : i % 3 == 1 ? 0xFFFFD700 : 0xFF55FF55);
            }
            for (int i = 0; i < 5; i++) {
                float p = ease((t - i * .5f) / 3);
                float ang = i * 1.26f + p * 7;
                float d = (1 - p) * w * .45f;
                if (p < .97f) bank(cx + (float) Math.cos(ang) * d, cy + (float) Math.sin(ang) * d * .6f, 1 - p * .8f);
            }
            circle(cx, cy, 12 + t * 6 + 5, 0xFFAA33FF);
            circle(cx, cy, 12 + t * 6, 0xFF000000);
            end();
        } else {
            float a = t - 5;
            shake(a * .6f);
            for (int i = 0; i < 6; i++) ring(cx, cy, (a - i * .25f) * w * .6f, rainbow(i / 6f), 1 - a / 3);
            burst(cx, cy, a, 220, 320);
            burst(cx, cy, a - 1, 150, 240);
            rainFall(a, 180);
            for (int i = 0; i < 7; i++) firework(a - .5f - i * .7f, i);
            for (int i = 0; i < 5; i++)
                saucer((a * (90 + i * 25) + i * 130) % (w + 160) - 80, h * (.15f + i * .17f), .8f, t);
            end();
            fill(0, 0, w, h, fade(0xFFFFFFFF, 1.2f - a));
        }
    }

    // ---------- props ----------
    private static boolean shaking;

    private static void shake(float strength) {
        end();
        float s = Math.max(0, 1.5f - Math.abs(strength - .2f)) * 4;
        g.getMatrices().pushMatrix();
        g.getMatrices().translate((float) (Math.random() - .5) * s, (float) (Math.random() - .5) * s);
        shaking = true;
    }

    private static void end() {
        if (shaking) g.getMatrices().popMatrix();
        shaking = false;
    }

    private static void bank(float x, float y, float s) {
        g.getMatrices().pushMatrix();
        g.getMatrices().translate(x, y);
        g.getMatrices().scale(s, s);
        fill(-40, -38, 40, 0, 0xFFD8D0B8);
        triangle(-48, -38, 48, -38, 0, -66, 0xFFB8A888);
        for (int i = -32; i <= 24; i += 14) fill(i, -34, i + 8, -4, 0xFFFFFFFF);
        fill(-46, -4, 46, 0, 0xFF807860);
        text("$ BANK $", 0, -50, 1, 0xFF207020);
        g.getMatrices().popMatrix();
    }

    private static void saucer(float x, float y, float s, float t) {
        circle(x, y - 8 * s, 14 * s, 0xCC80E0FF);
        circle(x, y - 9 * s, 6 * s, 0xFF40D040); // alien
        circle(x - 2 * s, y - 10 * s, 1.5f * s, 0xFF000000);
        circle(x + 2 * s, y - 10 * s, 1.5f * s, 0xFF000000);
        ellipse(x, y, 40 * s, 10 * s, 0xFF9098A8);
        for (int i = -2; i <= 2; i++)
            circle(x + i * 14 * s, y + 2 * s, 2.5f * s, rainbow((t * 2 + i * .2f + 1) % 1));
    }

    private static void bill(float x, float y, float spin) {
        float half = Math.abs((float) Math.cos(spin)) * 7 + 1;
        fill(x - half, y - 4, x + half, y + 4, 0xFF2E8B3A);
        fill(x - half + 1, y - 3, x + half - 1, y + 3, 0xFF7CDB78);
        fill(x - 1, y - 2, x + 1, y + 2, 0xFF1D5E28);
    }

    private static void rainFall(float t, int count) {
        Random r = new Random(1);
        for (int i = 0; i < count; i++) {
            float x = r.nextInt(w), delay = r.nextFloat() * 2, speed = h * (.35f + r.nextFloat() * .4f);
            if (t > delay)
                bill(x + (float) Math.sin(t * 3 + i) * 10, ((t - delay) * speed) % (h + 20) - 10, t * 5 + i);
        }
    }

    private static void burst(float x, float y, float t, int count, float power) {
        if (t < 0 || t > 3) return;
        Random r = new Random(count);
        for (int i = 0; i < count; i++) {
            double ang = r.nextDouble() * Math.PI * 2;
            float v = power * (.3f + r.nextFloat() * .7f);
            float px = x + (float) Math.cos(ang) * v * t;
            float py = y + (float) Math.sin(ang) * v * t + 90 * t * t;
            if (i % 3 == 0) bill(px, py, t * 9 + i);
            else {
                circle(px, py, 3.5f, 0xFFE0A000);
                circle(px, py, 2, 0xFFFFE860);
            }
        }
    }

    private static void firework(float t, int i) {
        if (t < 0 || t > 1.5f) return;
        float x = w * ((i * .37f + .12f) % 1), y = h * (.18f + (i % 3) * .12f);
        for (int k = 0; k < 36; k++) {
            float ang = k * .1745f, d = (1 - (1 - t / 1.5f) * (1 - t / 1.5f)) * (50 + k % 2 * 30);
            float px = x + (float) Math.cos(ang) * d, py = y + (float) Math.sin(ang) * d + t * t * 15;
            fill(px - 1, py - 1, px + 2, py + 2, fade(rainbow(i * .21f % 1), 1 - t / 1.5f));
        }
    }

    private static void banner(float t) {
        end();
        float pop = ease(t / .4f) * (1 + (float) Math.sin(t * 8) * .04f);
        float y = current.tier < 3 ? h * .2f : h * .06f;
        int color = current.tier >= 5 ? rainbow(t % 1) : 0xFFFFD700;
        text(TITLE[current.tier], w / 2f, y, (1.3f + current.tier * .25f) * pop, color);
        double shown = current.amount * Math.min(1, t / (LENGTH[current.tier] * .5f));
        text("+$" + format(shown), w / 2f, y + 30, (1.5f + current.tier * .2f) * pop, 0xFF55FF55);
        text("from " + current.name, w / 2f, y + 55, 1.2f * pop, 0xFFFFFFFF);
    }

    // ---------- helpers ----------
    private static String format(double v) {
        String[] unit = {"", "K", "M", "B", "T"};
        int i = 0;
        while (v >= 1000 && i < 4) {
            v /= 1000;
            i++;
        }
        return String.format(Locale.US, i == 0 ? "%.0f%s" : "%.2f%s", v, unit[i]);
    }

    private static void once(int index, float at, SoundEvent sound, float pitch) {
        float t = (System.currentTimeMillis() - start) / 1000f;
        var player = MinecraftClient.getInstance().player;
        if (cue == index && t >= at && player != null) {
            player.playSound(sound, 1f, pitch);
            cue++;
        }
    }

    private static void text(String s, float x, float y, float scale, int color) {
        TextRenderer font = MinecraftClient.getInstance().textRenderer;
        g.getMatrices().pushMatrix();
        g.getMatrices().translate(x, y);
        g.getMatrices().scale(scale, scale);
        g.drawTextWithShadow(font, s, -font.getWidth(s) / 2, 0, color);
        g.getMatrices().popMatrix();
    }

    private static void fill(float x1, float y1, float x2, float y2, int color) {
        g.fill(Math.round(x1), Math.round(y1), Math.round(x2), Math.round(y2), color);
    }

    private static void ellipse(float x, float y, float rx, float ry, int color) {
        for (int dy = (int) -ry; dy <= ry; dy++) {
            float half = rx * (float) Math.sqrt(Math.max(0, 1 - dy * dy / (ry * ry)));
            fill(x - half, y + dy, x + half, y + dy + 1, color);
        }
    }

    private static void circle(float x, float y, float r, int color) {
        if (r > 0) ellipse(x, y, r, r, color);
    }

    private static void ring(float x, float y, float r, int color, float alpha) {
        if (r <= 0 || alpha <= 0) return;
        for (int i = 0; i < 180; i++) {
            float a = i * .0349f;
            float px = x + (float) Math.cos(a) * r, py = y + (float) Math.sin(a) * r;
            fill(px - 2, py - 2, px + 2, py + 2, fade(color, alpha));
        }
    }

    private static void triangle(float ax, float ay, float bx, float by, float cx, float cy, int color) {
        int top = (int) Math.min(ay, Math.min(by, cy)), bottom = (int) Math.max(ay, Math.max(by, cy));
        for (int y = top; y <= bottom; y++) {
            float[] span = {Float.MAX_VALUE, -Float.MAX_VALUE};
            edge(span, y, ax, ay, bx, by);
            edge(span, y, bx, by, cx, cy);
            edge(span, y, cx, cy, ax, ay);
            if (span[1] >= span[0]) fill(span[0], y, span[1], y + 1, color);
        }
    }

    private static void edge(float[] span, float y, float x1, float y1, float x2, float y2) {
        if (y1 == y2 || y < Math.min(y1, y2) || y > Math.max(y1, y2)) return;
        float x = x1 + (x2 - x1) * (y - y1) / (y2 - y1);
        span[0] = Math.min(span[0], x);
        span[1] = Math.max(span[1], x);
    }

    private static int fade(int color, float amount) {
        int a = (int) ((color >>> 24) * Math.max(0, Math.min(1, amount)));
        return (a << 24) | (color & 0xFFFFFF);
    }

    private static int rainbow(float hue) {
        return 0xFF000000 | java.awt.Color.HSBtoRGB(hue, .8f, 1);
    }

    private static float ease(float p) {
        p = Math.max(0, Math.min(1, p));
        return p * p * (3 - 2 * p);
    }

    private static float lerp(float a, float b, float p) {
        return a + (b - a) * p;
    }
}
