package com.smartstorage.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

/** Nombres en español (es_es) aunque el juego esté en otro idioma. */
public final class ItemNames {
    private static ClientLanguage spanish;

    public static String of(ItemStack stack) {
        if (spanish == null) {
            // en_us primero como respaldo para mods sin traducción.
            spanish = ClientLanguage.loadFrom(Minecraft.getInstance().getResourceManager(),
                    List.of("en_us", "es_es"), false);
        }
        if (stack.getHoverName().getContents() instanceof TranslatableContents t && t.getArgs().length == 0) {
            return spanish.getOrDefault(t.getKey());
        }
        return stack.getHoverName().getString();
    }

    public static String id(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    /** Minúsculas y sin tildes, para que "carbon" encuentre "Carbón". */
    public static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).strip();
    }
}
