package com.hibernet.flfhmcl.earlydisplay;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/// 跨平台 Swing 兜底实现（不依赖 JavaFX / Win32）。
public final class SwingEarlyDisplay implements EarlyDisplay {

    private static final int WIDTH = 640;
    private static final int HEIGHT = 360;
    private static final int MAX_BARS = 4;

    private final List<ProgressMeter> meters = new CopyOnWriteArrayList<>();
    private final List<String> messages = new CopyOnWriteArrayList<>();
    private JFrame frame;
    private Panel panel;
    private volatile String rootLabel = "正在启动 FLFHMCL";
    private long animationStart = System.currentTimeMillis();

    @Override
    public void start() {
        if (frame != null) {
            return;
        }
        SwingUtilities.invokeLater(() -> {
            frame = new JFrame("FLFHMCL");
            frame.setUndecorated(true);
            frame.setAlwaysOnTop(true);
            frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
            panel = new Panel();
            frame.setContentPane(panel);
            frame.setSize(WIDTH, HEIGHT);
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
            new Timer(50, event -> {
                if (panel != null) {
                    panel.repaint();
                }
            }).start();
        });
    }

    @Override
    public void rootLabel(String label) {
        rootLabel = label;
    }

    @Override
    public Meter push(String label, int steps) {
        ProgressMeter meter = new ProgressMeter(this, "s" + meters.size(), label, steps);
        meters.add(meter);
        return meter;
    }

    @Override
    public void message(String text) {
        messages.add(text);
        while (messages.size() > 4) {
            messages.remove(0);
        }
    }

    void pop(ProgressMeter meter) {
        meters.remove(meter);
    }

    @Override
    public void close() {
        SwingUtilities.invokeLater(() -> {
            if (frame != null) {
                frame.dispose();
                frame = null;
            }
        });
    }

    private final class Panel extends JPanel {
        Panel() {
            setBackground(new Color(11, 15, 20));
            setDoubleBuffered(true);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            g.setColor(new Color(226, 232, 240));
            g.setFont(new Font("Microsoft YaHei", Font.BOLD, 18));
            g.drawString("FLFHMCL", 20, 30);

            g.setColor(new Color(148, 163, 184));
            g.setFont(new Font("Microsoft YaHei", Font.PLAIN, 12));
            g.drawString(rootLabel, 20, 56);
            drawIndeterminate(g, 20, 64, WIDTH - 40, 5);

            int y = 92;
            List<ProgressMeter> visible = new ArrayList<>(meters);
            for (int i = 0; i < Math.min(MAX_BARS, visible.size()); i++) {
                ProgressMeter meter = visible.get(i);
                g.setColor(new Color(203, 213, 225));
                g.drawString(meter.label(), 20, y);
                drawBar(g, 20, y + 8, WIDTH - 40, 4,
                        meter.steps() <= 0 ? 0.35f : meter.progress());
                y += 30;
            }

            int messageY = HEIGHT - 16 - messages.size() * 15;
            g.setColor(new Color(100, 116, 139));
            for (String message : messages) {
                g.drawString(message, 20, messageY);
                messageY += 15;
            }
        }

        private void drawBar(Graphics2D g, int x, int y, int width, int height, float progress) {
            g.setColor(new Color(30, 41, 59));
            g.fillRect(x, y, width, height);
            g.setColor(new Color(38, 140, 240));
            g.fillRect(x, y, (int) (width * Math.min(1f, Math.max(0f, progress))), height);
        }

        private void drawIndeterminate(Graphics2D g, int x, int y, int width, int height) {
            g.setColor(new Color(30, 41, 59));
            g.fillRect(x, y, width, height);
            long elapsed = System.currentTimeMillis() - animationStart;
            int block = width / 4;
            int offset = (int) ((elapsed / 4) % (width + block)) - block;
            g.setColor(new Color(38, 140, 240));
            g.fillRect(x + Math.max(0, offset), y, Math.min(block, width), height);
        }
    }
}
