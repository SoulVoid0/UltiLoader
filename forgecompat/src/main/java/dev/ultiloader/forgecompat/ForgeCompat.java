package dev.ultiloader.forgecompat;

import dev.ultiloader.forgecompat.bridge.ClientTickBridge;
import dev.ultiloader.forgecompat.bridge.TickBridge;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Runtime half of UltiLoader's Forge support. Forge mods converted by the
 * UltiLoader converter reference the classes in {@code shim} wherever Forge's
 * API has no identical NeoForge counterpart; {@code bridge} re-posts NeoForge
 * events in the shape Forge mods expect.
 */
@Mod(ForgeCompat.MOD_ID)
public final class ForgeCompat {
    public static final String MOD_ID = "ultiloader_forgecompat";

    public ForgeCompat(Dist dist) {
        TickBridge.register(NeoForge.EVENT_BUS);
        if (dist.isClient()) ClientTickBridge.register(NeoForge.EVENT_BUS);
    }
}
