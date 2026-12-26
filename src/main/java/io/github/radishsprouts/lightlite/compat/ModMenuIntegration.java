package io.github.radishsprouts.lightlite.compat;

//? if fabric {
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import io.github.radishsprouts.lightlite.config.LightLiteConfigScreen;
//?}

/** Loaded only when Mod Menu is installed. An empty placeholder on non-Fabric loaders. */
//? if fabric {
public final class ModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return LightLiteConfigScreen::new;
    }
}
//?} else {
/*public final class ModMenuIntegration {
}
*///?}
