package com.hibernet.flfhmcl.earlydisplay;

import com.hibernet.flfhmcl.earlydisplay.lwjgl.LwjglEarlyDisplay;

import java.util.concurrent.atomic.AtomicInteger;

/** 与 FML ProgressMeter 对应的进度条模型。 */
public final class ProgressMeter implements EarlyDisplay.Meter {

    private final EarlyDisplay display;
    private final String id;
    private final int steps;
    private final AtomicInteger current = new AtomicInteger();
    private volatile String label;

    public ProgressMeter(EarlyDisplay display, String id, String label, int steps) {
        this.display = display;
        this.id = id;
        this.label = label;
        this.steps = steps;
    }

    public String id() {
        return id;
    }

    public int steps() {
        return steps;
    }

    public int current() {
        return current.get();
    }

    public String label() {
        return label;
    }

    public float progress() {
        return steps <= 0 ? 0f : Math.min(1f, current.get() / (float) steps);
    }

    @Override
    public void setAbsolute(int value) {
        current.set(value);
        if (display instanceof NativeEarlyDisplay nativeDisplay) {
            nativeDisplay.setProgress(id, value);
        }
    }

    @Override
    public void increment() {
        setAbsolute(current.incrementAndGet());
    }

    @Override
    public void label(String text) {
        this.label = text;
        if (display instanceof NativeEarlyDisplay nativeDisplay) {
            nativeDisplay.setLabel(id, text);
        }
    }

    @Override
    public void complete() {
        if (display instanceof NativeEarlyDisplay nativeDisplay) {
            nativeDisplay.pop(id);
        }
        if (display instanceof SwingEarlyDisplay swingDisplay) {
            swingDisplay.pop(this);
        }
        if (display instanceof LwjglEarlyDisplay lwjglDisplay) {
            lwjglDisplay.pop(this);
        }
    }
}
