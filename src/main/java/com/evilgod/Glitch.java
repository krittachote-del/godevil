package com.evilgod;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.RandomSource;

/** Red "broken data" text that changes every few frames. */
public class Glitch {
    private static final String NOISE = "#%&@$?!<>=*/";

    public static MutableComponent text(String s, int salt) {
        RandomSource r = RandomSource.create(System.currentTimeMillis() / 90 * 31 + salt);
        MutableComponent out = Component.empty();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            float roll = r.nextFloat();
            ChatFormatting color = roll < .07F ? ChatFormatting.WHITE : roll < .3F ? ChatFormatting.DARK_RED : ChatFormatting.RED;
            if (c != ' ' && roll > .92F)
                out.append(Component.literal(String.valueOf(NOISE.charAt(r.nextInt(NOISE.length())))).withStyle(color));
            else if (c != ' ' && roll > .85F)
                out.append(Component.literal(String.valueOf(c)).withStyle(color, ChatFormatting.OBFUSCATED));
            else
                out.append(Component.literal(String.valueOf(c)).withStyle(color, ChatFormatting.BOLD));
        }
        return out;
    }

    public static Component name(String label) {
        return Component.empty()
                .append(Component.literal("##").withStyle(ChatFormatting.DARK_RED, ChatFormatting.OBFUSCATED))
                .append(text(" " + label + " ", 1))
                .append(Component.literal("##").withStyle(ChatFormatting.DARK_RED, ChatFormatting.OBFUSCATED));
    }
}
