package io.github.radishsprouts.lightlite.compat;

import net.minecraft.client.gui.screens.Screen;

/** Kept so existing callers still compile; the version handling lives in {@link Compat#setScreen}. */
public final class ScreenCompat {
    private ScreenCompat() {
    }

    public static void setScreen(Screen screen) {
        Compat.setScreen(screen);
    }
}
