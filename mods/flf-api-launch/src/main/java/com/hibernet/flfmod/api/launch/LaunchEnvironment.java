package com.hibernet.flfmod.api.launch;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/// 一次启动的环境/参数注入上下文。
public final class LaunchEnvironment {

    private final LaunchContext context;
    private final Map<String, String> environment = new LinkedHashMap<>();
    private final Map<String, String> systemProperties = new LinkedHashMap<>();
    private final List<String> jvmArguments = new ArrayList<>();
    private final List<String> gameArguments = new ArrayList<>();

    public LaunchEnvironment(LaunchContext context) {
        this.context = context;
    }

    public LaunchContext context() {
        return context;
    }

    public Map<String, String> environment() {
        return environment;
    }

    public Map<String, String> systemProperties() {
        return systemProperties;
    }

    public List<String> jvmArguments() {
        return jvmArguments;
    }

    public List<String> gameArguments() {
        return gameArguments;
    }

    public LaunchEnvironment env(String name, String value) {
        if (name != null && value != null) {
            environment.put(name, value);
        }
        return this;
    }

    public LaunchEnvironment property(String name, String value) {
        if (name != null && value != null) {
            systemProperties.put(name, value);
        }
        return this;
    }

    public LaunchEnvironment jvm(String argument) {
        if (argument != null && !argument.isBlank()) {
            jvmArguments.add(argument);
        }
        return this;
    }

    public LaunchEnvironment game(String argument) {
        if (argument != null && !argument.isBlank()) {
            gameArguments.add(argument);
        }
        return this;
    }
}
