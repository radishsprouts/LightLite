package io.github.radishsprouts.lightlite.compat;

//? if >=1.19 {
import net.minecraft.network.chat.Component;
//?}
import net.minecraft.network.chat.MutableComponent;
//? if <1.19 {
/*import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
*///?}

/** Creates text components across the 1.19 component API change. */
public final class Texts {
    private Texts() {
    }

    public static MutableComponent tr(String key, Object... args) {
        //? if >=1.19 {
        return Component.translatable(key, args);
        //?} else {
        /*// 1.18.2: components are concrete classes
        return new TranslatableComponent(key, args);
        *///?}
    }

    public static MutableComponent lit(String text) {
        //? if >=1.19 {
        return Component.literal(text);
        //?} else {
        /*return new TextComponent(text);
        *///?}
    }
}
