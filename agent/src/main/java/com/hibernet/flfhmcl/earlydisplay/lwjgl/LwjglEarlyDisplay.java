package com.hibernet.flfhmcl.earlydisplay.lwjgl;

import com.hibernet.flfhmcl.earlydisplay.EarlyDisplay;
import com.hibernet.flfhmcl.earlydisplay.ProgressMeter;
import com.hibernet.flfhmcl.util.FLFLogger;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** LWJGL/OpenGL 版 Early Display：根条 indeterminate + 最多 4 条子条。 */
public final class LwjglEarlyDisplay implements EarlyDisplay {

    private static final FLFLogger LOG = FLFLogger.forClass(LwjglEarlyDisplay.class);

    private static final int WIDTH = 640;
    private static final int HEIGHT = 360;
    private static final int MAX_BARS = 4;
    private static final int TEX_WIDTH = 1024;
    private static final int TEX_HEIGHT = 1024;

    private final LwjglBackend backend;
    private final List<ProgressMeter> meters = new CopyOnWriteArrayList<>();
    private final List<String> messages = new CopyOnWriteArrayList<>();
    private final CountDownLatch ready = new CountDownLatch(1);

    private volatile String rootLabel = "正在启动 FLFHMCL";
    private volatile boolean running = true;
    private volatile boolean textDirty = true;
    private Thread thread;
    private int texture;

    public LwjglEarlyDisplay(LwjglBackend backend) {
        this.backend = backend;
    }

    @Override
    public void start() {
        if (thread != null) {
            return;
        }
        thread = new Thread(this::run, "FLF-EarlyDisplay");
        thread.setDaemon(true);
        thread.start();
        try {
            ready.await(3, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void run() {
        try {
            backend.create("FLFHMCL", WIDTH, HEIGHT);
            backend.makeCurrent();
            GL.createCapabilities();
            setupTexture();
            ready.countDown();

            while (running && !backend.shouldClose()) {
                backend.pollEvents();
                render();
                backend.swapBuffers();
                Thread.sleep(33);
            }
        } catch (Throwable t) {
            LOG.warning("LWJGL Early Display 失败: %s", t.getMessage());
        } finally {
            ready.countDown();
            try {
                backend.destroy();
            } catch (Throwable ignored) {
                // ignore
            }
        }
    }

    private void setupTexture() {
        texture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
    }

    private void render() {
        GL11.glViewport(0, 0, WIDTH, HEIGHT);
        GL11.glClearColor(0.043f, 0.059f, 0.078f, 1f);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);

        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glLoadIdentity();
        GL11.glOrtho(0, WIDTH, HEIGHT, 0, -1, 1);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glLoadIdentity();

        uploadText();

        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(1f, 1f, 1f, 1f);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0f, 0f); GL11.glVertex2f(0, 0);
        GL11.glTexCoord2f((float) WIDTH / TEX_WIDTH, 0f); GL11.glVertex2f(WIDTH, 0);
        GL11.glTexCoord2f((float) WIDTH / TEX_WIDTH, (float) HEIGHT / TEX_HEIGHT);
        GL11.glVertex2f(WIDTH, HEIGHT);
        GL11.glTexCoord2f(0f, (float) HEIGHT / TEX_HEIGHT); GL11.glVertex2f(0, HEIGHT);
        GL11.glEnd();
        GL11.glDisable(GL11.GL_TEXTURE_2D);

        // 进度条统一绘制在 Java2D 纹理里，避免 GL 状态差异
    }

    private void uploadText() {
        BufferedImage image = new BufferedImage(TEX_WIDTH, TEX_HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(11, 15, 20));
        g.fillRect(0, 0, TEX_WIDTH, TEX_HEIGHT);

        g.setColor(new Color(226, 232, 240));
        g.setFont(new Font("Microsoft YaHei", Font.BOLD, 18));
        g.drawString("FLFHMCL", 16, 26);

        // FML 风格：400×200 的进度区域居中
        final int areaX = (WIDTH - 400) / 2;
        final int areaY = 120;
        final int areaWidth = 400;

        g.setColor(new Color(203, 213, 225));
        g.setFont(new Font("Microsoft YaHei", Font.PLAIN, 12));
        g.drawString(rootLabel, areaX, areaY);
        drawBarFrame(g, areaX, areaY + 8, areaWidth, 9);
        drawIndeterminate(g, areaX, areaY + 8, areaWidth, 9);

        int y = areaY + 44;
        for (int i = 0; i < Math.min(MAX_BARS, meters.size()); i++) {
            ProgressMeter meter = meters.get(i);
            g.setColor(new Color(203, 213, 225));
            g.drawString(meter.label(), areaX, y);
            drawBarFrame(g, areaX, y + 8, areaWidth, 6);
            int barWidth = (int) (areaWidth * Math.min(1f, Math.max(0f, meter.progress())));
            g.setColor(new Color(56, 160, 255));
            g.fillRect(areaX + 1, y + 9, Math.max(0, barWidth - 2), 4);
            y += 34;
        }

        g.setColor(new Color(100, 116, 139));
        g.setFont(new Font("Microsoft YaHei", Font.PLAIN, 11));
        int messageY = HEIGHT - 10 - messages.size() * 14;
        for (String message : messages) {
            g.drawString(message, 16, messageY);
            messageY += 14;
        }
        g.dispose();

        int[] pixels = image.getRGB(0, 0, TEX_WIDTH, TEX_HEIGHT, null, 0, TEX_WIDTH);
        ByteBuffer buffer = BufferUtils.createByteBuffer(TEX_WIDTH * TEX_HEIGHT * 4);
        for (int pixel : pixels) {
            buffer.put((byte) (pixel >> 16));
            buffer.put((byte) (pixel >> 8));
            buffer.put((byte) pixel);
            buffer.put((byte) (pixel >>> 24));
        }
        buffer.flip();

        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, TEX_WIDTH, TEX_HEIGHT, 0,
                GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buffer);
    }

    /// 进度条边框 + 背景（FML 风格的白/灰描边）。
    private void drawBarFrame(Graphics2D g, int x, int y, int width, int height) {
        g.setColor(new Color(71, 85, 105));
        g.fillRect(x, y, width, height);
        g.setColor(new Color(15, 23, 42));
        g.fillRect(x + 1, y + 1, Math.max(0, width - 2), Math.max(0, height - 2));
    }

    private void drawIndeterminate(Graphics2D g, int x, int y, int width, int height) {
        int block = width / 3;
        int offset = (int) ((System.currentTimeMillis() / 6) % (width + block)) - block;
        int start = Math.max(0, offset);
        int end = Math.min(width, offset + block);
        if (end > start) {
            g.setColor(new Color(56, 160, 255));
            g.fillRect(x + 1 + start, y + 1, Math.max(0, end - start - 2), height - 2);
        }
    }

    @Override
    public void rootLabel(String label) {
        this.rootLabel = label;
        textDirty = true;
    }

    @Override
    public Meter push(String label, int steps) {
        ProgressMeter meter = new ProgressMeter(this, "lwjgl-" + meters.size(), label, steps);
        meters.add(meter);
        textDirty = true;
        return meter;
    }

    public void pop(ProgressMeter meter) {
        meters.remove(meter);
        textDirty = true;
    }

    @Override
    public void message(String text) {
        messages.add(text);
        while (messages.size() > 4) {
            messages.remove(0);
        }
        textDirty = true;
    }

    @Override
    public void close() {
        running = false;
        if (thread != null) {
            try {
                thread.join(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
