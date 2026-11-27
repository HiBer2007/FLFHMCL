package com.hibernet.flfhmcl.earlydisplay;

import com.hibernet.flfhmcl.ui.EarlyLoader;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Desktop;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.nio.file.Path;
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
    private Timer repaintTimer;
    private volatile String rootLabel = "正在启动 FLFHMCL";
    private volatile String detailTitle = "";
    private volatile List<String> detailLines = List.of();
    private volatile boolean detailError;
    private volatile boolean expanded;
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
            repaintTimer = new Timer(50, event -> {
                if (panel != null) {
                    panel.repaint();
                }
            });
            repaintTimer.start();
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
    public void showDetails(String title, List<String> lines, boolean error) {
        detailTitle = title == null ? "" : title;
        detailLines = lines == null ? List.of() : List.copyOf(lines);
        detailError = error;
        expanded = true;
        SwingUtilities.invokeLater(() -> {
            if (frame == null) {
                return;
            }
            frame.setTitle("FLFHMCL - " + detailTitle);
            installExitOnClose(frame);
            frame.getRootPane().registerKeyboardAction(event -> exitNow(),
                    javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
                    javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);

            JPanel detail = detailPane();
            int width = Math.max(900, WIDTH);
            int height = Math.max(560, Math.min(860, 180 + detailLines.size() * 22));
            frame.setContentPane(detail);
            frame.setSize(width, height);
            frame.setLocationRelativeTo(null);
            frame.revalidate();
            frame.repaint();
        });
    }

    @Override
    public void showWarning(String title, List<String> lines, Runnable onContinue) {
        detailTitle = title == null ? "" : title;
        detailLines = lines == null ? List.of() : List.copyOf(lines);
        detailError = false;
        expanded = true;
        SwingUtilities.invokeLater(() -> {
            if (frame == null) {
                return;
            }
            frame.setTitle("FLFHMCL - " + detailTitle);
            installExitOnClose(frame);
            JPanel warning = warningPane(onContinue);
            frame.setContentPane(warning);
            frame.setSize(Math.max(900, WIDTH), Math.max(560, Math.min(860, 180 + detailLines.size() * 22)));
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
            frame.toFront();
            frame.requestFocus();
            frame.revalidate();
            frame.repaint();
        });
    }

    private JPanel warningPane(Runnable onContinue) {
        Color background = new Color(30, 24, 8);
        Color panel = new Color(18, 16, 10);
        Color yellow = new Color(250, 204, 21);

        JPanel content = new JPanel(new BorderLayout(0, 10));
        content.setBackground(background);
        content.setBorder(javax.swing.BorderFactory.createEmptyBorder(5, 6, 6, 6));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JPanel brandRow = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 0));
        brandRow.setOpaque(false);
        JLabel brand = new JLabel("FLFHMCL");
        brand.setForeground(new Color(180, 160, 110));
        brand.setFont(new Font("Microsoft YaHei", Font.BOLD, 13));
        brandRow.add(brand);
        header.add(brandRow, BorderLayout.NORTH);

        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new javax.swing.BoxLayout(titles, javax.swing.BoxLayout.Y_AXIS));
        JLabel heading = new JLabel(detailTitle);
        heading.setAlignmentX(java.awt.Component.CENTER_ALIGNMENT);
        heading.setForeground(yellow);
        heading.setFont(new Font("Microsoft YaHei", Font.BOLD, 20));
        titles.add(heading);
        titles.add(javax.swing.Box.createVerticalStrut(8));
        JLabel count = new JLabel(EarlyText.warningCount(detailLines.size()));
        count.setAlignmentX(java.awt.Component.CENTER_ALIGNMENT);
        count.setForeground(new Color(220, 210, 190));
        count.setFont(new Font("Microsoft YaHei", Font.PLAIN, 13));
        titles.add(count);
        header.add(titles, BorderLayout.CENTER);
        content.add(header, BorderLayout.NORTH);

        JTextArea text = new JTextArea(String.join("\n\n", detailLines));
        text.setEditable(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setBackground(panel);
        text.setForeground(new Color(230, 220, 190));
        text.setCaretColor(new Color(230, 220, 190));
        text.setFont(new Font("Microsoft YaHei", Font.PLAIN, 12));
        text.setBorder(javax.swing.BorderFactory.createEmptyBorder(10, 12, 10, 12));
        JScrollPane scroll = new JScrollPane(text);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        content.add(scroll, BorderLayout.CENTER);

        JPanel actions = new JPanel(new GridLayout(1, 3, 8, 8));
        actions.setOpaque(false);
        actions.add(button(EarlyText.continueToHmcl(), onContinue));
        actions.add(button(EarlyText.openLog(), () -> open(logFile())));
        actions.add(button(EarlyText.exit(), SwingEarlyDisplay::exitNow));
        content.add(actions, BorderLayout.SOUTH);
        return content;
    }

    private JPanel detailPane() {
        Color background = new Color(26, 8, 11);
        Color panel = new Color(12, 12, 14);
        Color red = new Color(248, 113, 113);

        JPanel content = new JPanel(new BorderLayout(0, 10));
        content.setBackground(background);
        content.setBorder(javax.swing.BorderFactory.createEmptyBorder(5, 6, 6, 6));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);

        JPanel brandRow = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 0));
        brandRow.setOpaque(false);
        JLabel brand = new JLabel("FLFHMCL");
        brand.setForeground(new Color(148, 163, 184));
        brand.setFont(new Font("Microsoft YaHei", Font.BOLD, 13));
        brandRow.add(brand);
        header.add(brandRow, BorderLayout.NORTH);

        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new javax.swing.BoxLayout(titles, javax.swing.BoxLayout.Y_AXIS));
        JLabel heading = new JLabel(detailTitle);
        heading.setAlignmentX(java.awt.Component.CENTER_ALIGNMENT);
        heading.setForeground(red);
        heading.setFont(new Font("Microsoft YaHei", Font.BOLD, 20));
        titles.add(heading);
        titles.add(javax.swing.Box.createVerticalStrut(8));

        JLabel count = new JLabel(EarlyText.errorCount(detailLines.size()));
        count.setAlignmentX(java.awt.Component.CENTER_ALIGNMENT);
        count.setForeground(new Color(203, 213, 225));
        count.setFont(new Font("Microsoft YaHei", Font.PLAIN, 13));
        titles.add(count);
        header.add(titles, BorderLayout.CENTER);
        content.add(header, BorderLayout.NORTH);

        JTextArea text = new JTextArea(String.join("\n\n", detailLines));
        text.setEditable(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setBackground(panel);
        text.setForeground(new Color(203, 213, 225));
        text.setCaretColor(new Color(203, 213, 225));
        text.setFont(new Font("Microsoft YaHei", Font.PLAIN, 12));
        text.setBorder(javax.swing.BorderFactory.createEmptyBorder(10, 12, 10, 12));

        JScrollPane scroll = new JScrollPane(text);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        content.add(scroll, BorderLayout.CENTER);

        JPanel actions = new JPanel(new GridLayout(2, 2, 8, 8));
        actions.setOpaque(false);
        JButton mods = button(EarlyText.openMods(), () -> open(modsDirectory()));
        JButton logs = button(EarlyText.openLog(), () -> open(logFile()));
        JButton crash = button(EarlyText.openCrash(), () -> open(crashDirectory()));
        JButton exit = button(EarlyText.exit(), SwingEarlyDisplay::exitNow);
        actions.add(mods);
        actions.add(logs);
        actions.add(crash);
        actions.add(exit);
        content.add(actions, BorderLayout.SOUTH);
        return content;
    }

    private static void installExitOnClose(JFrame frame) {
        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                exitNow();
            }
        });
    }

    private static void exitNow() {
        EarlyLoader.exitProcess(1);
    }

    private static JButton button(String text, Runnable action) {
        JButton button = new JButton(text);
        button.setFont(new Font("Microsoft YaHei", Font.PLAIN, 13));
        button.setForeground(new Color(226, 232, 240));
        button.setBackground(new Color(42, 44, 50));
        button.setOpaque(true);
        button.setContentAreaFilled(true);
        button.setFocusPainted(false);
        button.setUI(new javax.swing.plaf.basic.BasicButtonUI());
        button.setBorder(javax.swing.BorderFactory.createLineBorder(new Color(75, 85, 99)));
        button.addActionListener(event -> {
            try {
                action.run();
            } catch (Throwable ignored) {
                // 按钮动作失败不应关闭诊断页
            }
        });
        return button;
    }

    private static void open(Path path) {
        if (path == null || !java.nio.file.Files.exists(path)) {
            return;
        }
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(path.toFile());
            }
        } catch (Throwable ignored) {
            // ignore
        }
    }

    private static Path modsDirectory() {
        String explicit = System.getProperty("flf.modsDir");
        if (explicit != null && !explicit.isBlank()) {
            return Path.of(explicit);
        }
        String addMods = System.getProperty("fabric.addMods", "");
        for (String raw : addMods.split(java.util.regex.Pattern.quote(File.pathSeparator))) {
            if (raw.endsWith(".jar")) {
                Path parent = Path.of(raw).getParent();
                if (parent != null) {
                    return parent;
                }
            }
        }
        return Path.of(System.getProperty("user.dir", "."), "mods");
    }

    private static Path logFile() {
        for (Path candidate : new Path[]{
                home().resolve("logs").resolve("latest.log"),
                home().resolve(".hmcl").resolve("logs").resolve("latest.log"),
                Path.of(System.getProperty("user.dir", "."), "logs", "latest.log")}) {
            if (java.nio.file.Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        return home().resolve("logs").resolve("latest.log");
    }

    private static Path crashDirectory() {
        for (Path candidate : new Path[]{
                home().resolve("crash-report"),
                home().resolve(".hmcl").resolve("crash-report")}) {
            if (java.nio.file.Files.isDirectory(candidate)) {
                return candidate;
            }
        }
        return home().resolve("crash-report");
    }

    private static Path home() {
        String property = System.getProperty("flf.home");
        if (property != null && !property.isBlank()) {
            return Path.of(property);
        }
        String hmcl = System.getProperty("hmcl.home");
        if (hmcl != null && !hmcl.isBlank()) {
            return Path.of(hmcl);
        }
        return Path.of(System.getProperty("user.dir", "."));
    }

    @Override
    public void close() {
        SwingUtilities.invokeLater(() -> {
            if (repaintTimer != null) {
                repaintTimer.stop();
                repaintTimer = null;
            }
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
            drawIndeterminate(g, 20, 64, getWidth() - 40, 5);

            if (expanded) {
                paintDetails(g);
                return;
            }

            int y = 92;
            List<ProgressMeter> visible = new ArrayList<>(meters);
            for (int i = 0; i < Math.min(MAX_BARS, visible.size()); i++) {
                ProgressMeter meter = visible.get(i);
                g.setColor(new Color(203, 213, 225));
                g.drawString(meter.label(), 20, y);
                drawBar(g, 20, y + 8, getWidth() - 40, 4,
                        meter.steps() <= 0 ? 0.35f : meter.progress());
                y += 30;
            }

            int messageY = getHeight() - 16 - messages.size() * 15;
            g.setColor(new Color(100, 116, 139));
            for (String message : messages) {
                g.drawString(message, 20, messageY);
                messageY += 15;
            }
        }

        private void paintDetails(Graphics2D g) {
            int x = 24;
            int y = 92;
            int width = getWidth() - 48;
            g.setFont(new Font("Microsoft YaHei", Font.BOLD, 14));
            g.setColor(detailError ? new Color(248, 113, 113) : new Color(250, 204, 21));
            g.drawString(detailTitle, x, y);
            y += 26;

            g.setFont(new Font("Microsoft YaHei", Font.PLAIN, 12));
            g.setColor(new Color(203, 213, 225));
            for (String line : detailLines) {
                for (String wrapped : wrap(line, g.getFontMetrics(), width)) {
                    g.drawString(wrapped, x, y);
                    y += 19;
                    if (y > getHeight() - 20) {
                        g.setColor(new Color(148, 163, 184));
                        g.drawString("……（完整内容见 .flfhmcl/logs/latest.log）", x, y);
                        return;
                    }
                }
            }
        }

        private List<String> wrap(String text, java.awt.FontMetrics metrics, int maxWidth) {
            List<String> result = new ArrayList<>();
            if (text == null) {
                return result;
            }
            for (String paragraph : text.split("\\R", -1)) {
                if (paragraph.isBlank()) {
                    result.add("");
                    continue;
                }
                StringBuilder line = new StringBuilder();
                for (String word : paragraph.split("(?<=\\s)|(?=\\s)")) {
                    if (metrics.stringWidth(line + word) > maxWidth && line.length() > 0) {
                        result.add(line.toString());
                        line.setLength(0);
                    }
                    line.append(word);
                }
                if (line.length() > 0) {
                    result.add(line.toString());
                }
            }
            return result;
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
