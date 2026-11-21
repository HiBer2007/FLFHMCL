package com.hibernet.flfhmcl.earlydisplay;

import com.hibernet.flfhmcl.earlydisplay.lwjgl.GlfwBackend;
import com.hibernet.flfhmcl.earlydisplay.lwjgl.LwjglEarlyDisplay;
import com.hibernet.flfhmcl.util.FLFLogger;

import java.awt.GraphicsEnvironment;

/** Early Display 选择器：LWJGL(GLFW) / Swing / 关闭。 */
public final class EarlyDisplays {

    private static final FLFLogger LOG = FLFLogger.forClass(EarlyDisplays.class);

    private EarlyDisplays() {
    }

    public static EarlyDisplay create() {
        String mode = EarlyText.displayMode().toLowerCase(java.util.Locale.ROOT);
        if (mode.equals("none") || mode.equals("off")) {
            return new NoopEarlyDisplay();
        }
        if (mode.equals("swing")) {
            return new SwingEarlyDisplay();
        }

        boolean headless = GraphicsEnvironment.isHeadless();
        if (!headless) {
            // 诊断页需要可扩展窗口、原生滚动条和可靠关闭；Swing 在这些场景下比
            // GLFW 无边框窗口稳定。需要 GLFW 时可显式 -Dflf.earlyDisplay=lwjgl。
            if (mode.equals("lwjgl") || mode.equals("glfw") || mode.equals("sdl")) {
                try {
                    if (lwjglAvailable()) {
                        if (mode.equals("sdl")) {
                            LOG.warning("SDL 后端尚未实现，回退 GLFW");
                        }
                        return new LwjglEarlyDisplay(new GlfwBackend());
                    }
                } catch (Throwable t) {
                    LOG.warning("LWJGL 不可用: %s", t.getMessage());
                }
            }
            return new SwingEarlyDisplay();
        }
        return new NoopEarlyDisplay();
    }

    private static boolean lwjglAvailable() {
        try {
            Class.forName("org.lwjgl.glfw.GLFW");
            Class.forName("org.lwjgl.opengl.GL11");
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static final class NoopEarlyDisplay implements EarlyDisplay {
        @Override
        public void start() {
        }

        @Override
        public void rootLabel(String label) {
        }

        @Override
        public Meter push(String label, int steps) {
            return new Meter() {
                @Override
                public void setAbsolute(int value) {
                }

                @Override
                public void increment() {
                }

                @Override
                public void label(String text) {
                }

                @Override
                public void complete() {
                }
            };
        }

        @Override
        public void message(String text) {
        }

        @Override
        public void close() {
        }
    }
}
