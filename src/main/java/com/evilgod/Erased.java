package com.evilgod;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import java.io.IOException;
import java.nio.file.*;
import java.util.UUID;
import java.util.stream.Stream;

/** Takes a player out of the world save. Their files move to world/evilgod_erased, so it can be undone. */
public class Erased {
    public static void erase(ServerPlayer target) {
        MinecraftServer server = target.server;
        UUID id = target.getUUID();
        String name = target.getGameProfile().getName();
        target.connection.disconnect(Component.translatable("msg.evilgod.erased_kick"));
        Skills.later(40, () -> { // after the server has saved them on logout
            if (server.getPlayerList().getPlayer(id) == null) move(server, base(server).resolve(name + "_" + id), id, true);
        });
    }

    public static boolean restore(MinecraftServer server, String name) {
        if (server.getPlayerList().getPlayerByName(name) != null || !Files.isDirectory(base(server))) return false;
        try (Stream<Path> folders = Files.list(base(server))) {
            Path found = folders.filter(f -> {
                String n = f.getFileName().toString();
                int cut = n.lastIndexOf('_');
                return cut > 0 && n.substring(0, cut).equalsIgnoreCase(name);
            }).findFirst().orElse(null);
            if (found == null) return false;
            String n = found.getFileName().toString();
            return move(server, found, UUID.fromString(n.substring(n.lastIndexOf('_') + 1)), false);
        } catch (IOException | IllegalArgumentException e) {
            return false;
        }
    }

    private static Path base(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("evilgod_erased");
    }

    private static boolean move(MinecraftServer server, Path backup, UUID id, boolean erase) {
        Path data = server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
        Path[] live = {data.resolve(id + ".dat"), data.resolve(id + ".dat_old"),
                server.getWorldPath(LevelResource.PLAYER_STATS_DIR).resolve(id + ".json"),
                server.getWorldPath(LevelResource.PLAYER_ADVANCEMENTS_DIR).resolve(id + ".json")};
        try {
            Files.createDirectories(backup);
            boolean moved = false;
            for (int i = 0; i < live.length; i++) {
                Path saved = backup.resolve(i + "_" + live[i].getFileName());
                Path from = erase ? live[i] : saved, to = erase ? saved : live[i];
                if (!Files.exists(from)) continue;
                Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
                moved = true;
            }
            return moved;
        } catch (IOException e) {
            e.printStackTrace();
            return false;
        }
    }
}
