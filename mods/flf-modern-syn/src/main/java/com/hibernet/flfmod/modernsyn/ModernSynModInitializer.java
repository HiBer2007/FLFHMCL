package com.hibernet.flfmod.modernsyn;

import net.fabricmc.api.ModInitializer;
import java.util.logging.Logger;

/// Fabric Mod initializer for ModernSyn version management.
public final class ModernSynModInitializer implements ModInitializer {

    private static final Logger LOG = Logger.getLogger(ModernSynModInitializer.class.getName());

    @Override
    public void onInitialize() {
        LOG.info("ModernSyn version management initialized.");
    }
}
