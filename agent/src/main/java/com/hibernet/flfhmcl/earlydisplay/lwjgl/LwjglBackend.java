package com.hibernet.flfhmcl.earlydisplay.lwjgl;

/** LWJGL 窗口/上下文后端（GLFW / SDL 可切换）。 */
public interface LwjglBackend {

    void create(String title, int width, int height) throws Exception;

    void makeCurrent();

    void show();

    void pollEvents();

    boolean shouldClose();

    void swapBuffers();

    void destroy();
}
