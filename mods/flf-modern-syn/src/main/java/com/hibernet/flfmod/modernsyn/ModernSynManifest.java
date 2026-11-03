package com.hibernet.flfmod.modernsyn;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/// Data model for `version.mds.json`.
///
/// Specifies the desired game version and mod loader versions.
public final class ModernSynManifest {

    private final String name;
    private final String version;
    private final List<Addon> addons;

    public ModernSynManifest() {
        this("", "", Collections.emptyList());
    }

    public ModernSynManifest(String name, String version, List<Addon> addons) {
        this.name = Objects.requireNonNullElse(name, "");
        this.version = Objects.requireNonNullElse(version, "");
        this.addons = Objects.requireNonNullElse(addons, Collections.emptyList());
    }

    public String getName() {
        return name;
    }

    public String getVersion() {
        return version;
    }

    public List<Addon> getAddons() {
        return addons;
    }

    public static final class Addon {
        private final String id;
        private final String version;

        public Addon() {
            this("", "");
        }

        public Addon(String id, String version) {
            this.id = Objects.requireNonNullElse(id, "");
            this.version = Objects.requireNonNullElse(version, "");
        }

        public String getId() {
            return id;
        }

        public String getVersion() {
            return version;
        }
    }
}
