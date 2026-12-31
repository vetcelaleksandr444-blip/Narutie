package com.narutie;

import com.narutie.client.ClientState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

public final class Net {
    private Net() {}

    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Narutie.ID, "main"), () -> "1", "1"::equals, "1"::equals);

    /** Клиент -> сервер: использовать скилл 0..8. */
    public record Skill(int index, boolean shift) {}
    /** Клиент -> сервер: -1 вкл/выкл, иначе выбрать глаз. */
    public record Select(int eye) {}
    public record Sync(int mask, int eye, boolean on, int[] cooldowns) {}
    public record Activate(int eye) {}

    public static void register() {
        CHANNEL.registerMessage(0, Skill.class,
                (m, b) -> { b.writeByte(m.index()); b.writeBoolean(m.shift()); },
                b -> new Skill(b.readByte(), b.readBoolean()),
                (m, ctx) -> onServer(ctx, p -> Skills.use(p, m.index(), m.shift())));
        CHANNEL.registerMessage(1, Select.class,
                (m, b) -> b.writeByte(m.eye()),
                b -> new Select(b.readByte()),
                (m, ctx) -> onServer(ctx, p -> {
                    if (m.eye() < 0) PlayerEyes.toggle(p);
                    else PlayerEyes.activate(p, Eye.byOrdinal(m.eye()));
                }));
        CHANNEL.registerMessage(2, Sync.class,
                (m, b) -> {
                    b.writeVarInt(m.mask());
                    b.writeVarInt(m.eye());
                    b.writeBoolean(m.on());
                    b.writeVarIntArray(m.cooldowns());
                },
                (FriendlyByteBuf b) -> new Sync(b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readVarIntArray()),
                (m, ctx) -> {
                    ctx.get().enqueueWork(() ->
                            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientState.sync(m)));
                    ctx.get().setPacketHandled(true);
                });
        CHANNEL.registerMessage(3, Activate.class,
                (m, b) -> b.writeByte(m.eye()),
                b -> new Activate(b.readByte()),
                (m, ctx) -> {
                    ctx.get().enqueueWork(() ->
                            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientState.activate(m.eye())));
                    ctx.get().setPacketHandled(true);
                });
    }

    private interface ServerAction {
        void run(ServerPlayer player);
    }

    private static void onServer(Supplier<NetworkEvent.Context> ctx, ServerAction action) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player != null && player.isAlive() && !player.isSpectator()) action.run(player);
        });
        ctx.get().setPacketHandled(true);
    }

    public static void toServer(Object message) {
        CHANNEL.sendToServer(message);
    }

    public static void sendSync(ServerPlayer p, int mask, int eye, boolean on, int[] cooldowns) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Sync(mask, eye, on, cooldowns));
    }

    public static void sendActivate(ServerPlayer p, Eye eye) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Activate(eye.ordinal()));
    }
}
