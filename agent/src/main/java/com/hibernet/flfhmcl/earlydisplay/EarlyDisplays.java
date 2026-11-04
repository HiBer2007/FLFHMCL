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
        String mode = System.getProperty("flf.earlyDisplay", "auto").toLowerCase();
        if (mode.equals("none") || mode.equals("off")) {
            return new NoopEarlyDisplay();
        }
        if (mode.equals("swing")) {
            return new SwingEarlyDisplay();
        }

        boolean headless = GraphicsEnvironment.isHeadless();
        if (!headless) {
            if (mode.equals("lwjgl") || mode.equals("glfw") || mode.equals("sdl") || mode.equals("auto")) {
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
        }
        if (!headless) {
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
