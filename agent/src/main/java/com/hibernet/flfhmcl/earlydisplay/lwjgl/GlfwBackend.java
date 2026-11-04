package com.hibernet.flfhmcl.earlydisplay.lwjgl;

import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWErrorCallback;
import org.lwjgl.opengl.GL;

/** 默认后端：LWJGL + GLFW + OpenGL。 */
public final class GlfwBackend implements LwjglBackend {

    private long window;
    private volatile boolean closing;

    @Override
    public void create(String title, int width, int height) {
        GLFWErrorCallback.createPrint(System.err).set();
        if (!GLFW.glfwInit()) {
            throw new IllegalStateException("glfwInit failed");
        }

        GLFW.glfwDefaultWindowHints();
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_RESIZABLE, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_FLOATING, GLFW.GLFW_TRUE);
        GLFW.glfwWindowHint(GLFW.GLFW_DECORATED, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, 2);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, 1);

        window = GLFW.glfwCreateWindow(width, height, title, 0, 0);
        if (window == 0) {
            GLFW.glfwTerminate();
            throw new IllegalStateException("glfwCreateWindow failed");
        }

        // 居中到主显示器工作区
        long monitor = GLFW.glfwGetPrimaryMonitor();
        int[] areaX = new int[1];
        int[] areaY = new int[1];
        int[] areaW = new int[1];
        int[] areaH = new int[1];
        GLFW.glfwGetMonitorWorkarea(monitor, areaX, areaY, areaW, areaH);
        GLFW.glfwSetWindowPos(window,
                areaX[0] + (areaW[0] - width) / 2,
                areaY[0] + (areaH[0] - height) / 2);

        GLFW.glfwMakeContextCurrent(window);
        GL.createCapabilities();
        GLFW.glfwSwapInterval(1);
        GLFW.glfwShowWindow(window);
    }

    @Override
    public void makeCurrent() {
        GLFW.glfwMakeContextCurrent(window);
    }

    @Override
    public void show() {
        GLFW.glfwShowWindow(window);
    }

    @Override
    public void pollEvents() {
        GLFW.glfwPollEvents();
    }

    @Override
    public boolean shouldClose() {
        return closing || GLFW.glfwWindowShouldClose(window);
    }

    @Override
    public void swapBuffers() {
        GLFW.glfwSwapBuffers(window);
    }

    @Override
    public void destroy() {
        closing = true;
        if (window != 0) {
            GLFW.glfwDestroyWindow(window);
            window = 0;
        }
        GLFW.glfwTerminate();
    }
}
