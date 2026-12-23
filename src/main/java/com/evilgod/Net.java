package com.evilgod;

import com.evilgod.client.ClientState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import java.util.Optional;

public class Net {
    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(EvilGod.ID, "main"), () -> "1", "1"::equals, "1"::equals);

    public record Action(int skill) {}
    public record State(int id, boolean demon, int form) {}
    public record Fx(int type, int caster, double x, double y, double z, float yaw, int extra) {}

    public static void register() {
        CH.registerMessage(0, Action.class,
                (m, b) -> b.writeVarInt(m.skill()),
                b -> new Action(b.readVarInt()),
                (m, c) -> {
                    ServerPlayer p = c.get().getSender();
                    c.get().enqueueWork(() -> { if (p != null) Skills.action(p, m.skill()); });
                    c.get().setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(1, State.class,
                (m, b) -> { b.writeVarInt(m.id()); b.writeBoolean(m.demon()); b.writeVarInt(m.form()); },
                b -> new State(b.readVarInt(), b.readBoolean(), b.readVarInt()),
                (m, c) -> {
                    c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientState.onState(m)));
                    c.get().setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(2, Fx.class,
                (m, b) -> {
                    b.writeVarInt(m.type()); b.writeVarInt(m.caster());
                    b.writeDouble(m.x()); b.writeDouble(m.y()); b.writeDouble(m.z());
                    b.writeFloat(m.yaw()); b.writeVarInt(m.extra());
                },
                b -> new Fx(b.readVarInt(), b.readVarInt(), b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat(), b.readVarInt()),
                (m, c) -> {
                    c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientState.onFx(m)));
                    c.get().setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void toTracking(ServerPlayer p, Object msg) {
        CH.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), msg);
    }
}
