package com.evilgod.client;

/**
 * Epic Fight animates the player itself in battle mode, so during Excalibur we switch to vanilla mode
 * and back. Done by reflection: if Epic Fight is missing or different, nothing happens.
 */
public class EpicBridge {
    private static boolean restore;

    public static void vanillaPose(boolean on) {
        try {
            Class<?> engine = Class.forName("yesman.epicfight.client.ClientEngine");
            Object patch = engine.getMethod("getPlayerPatch").invoke(engine.getMethod("getInstance").invoke(null));
            if (patch == null) return;
            if (on && (boolean) patch.getClass().getMethod("isEpicFightMode").invoke(patch)) {
                patch.getClass().getMethod("toVanillaMode", boolean.class).invoke(patch, true);
                restore = true;
            } else if (!on && restore) {
                restore = false;
                patch.getClass().getMethod("toEpicFightMode", boolean.class).invoke(patch, true);
            }
        } catch (Throwable ignored) {
        }
    }
}
