package com.narutie;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Narutie.ID)
public final class ServerEvents {
    private ServerEvents() {}

    @SubscribeEvent
    public static void serverTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) Tasks.tick();
    }

    @SubscribeEvent
    public static void playerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        if (!p.isAlive() || p.isSpectator() || !PlayerEyes.isOn(p)) return;
        PlayerEyes.State s = PlayerEyes.state(p);
        if (s.chakraMode) Tenseigan.chakraTick(p);
        if (s.orbs) Tenseigan.orbsTick(p);
        if (s.bloodMode) Ketsuryugan.bloodModeTick(p);
        if (s.destField) Destruction.fieldTick(p);
        if (PlayerEyes.current(p) == Eye.KOKUGAN) Kokugan.tick(p);
    }

    /** Кровавый режим лечит на четверть нанесённого урона. */
    @SubscribeEvent
    public static void lifesteal(LivingHurtEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer p && p != event.getEntity()
                && PlayerEyes.state(p).bloodMode) {
            p.heal(event.getAmount() * 0.25F);
        }
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            PlayerEyes.setFlight(p, false);
            PlayerEyes.sync(p);
            Micro.sendAllTo(p);
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            PlayerEyes.endModes(p);
            PlayerEyes.forget(p);
        }
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            PlayerEyes.endModes(p);
            PlayerEyes.sync(p);
        }
    }

    @SubscribeEvent
    public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            PlayerEyes.endModes(p);
            PlayerEyes.sync(p);
        }
    }

    /** Марионетки не должны оставаться в мире после перезапуска. */
    @SubscribeEvent
    public static void join(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getEntity().getTags().contains(Util.PUPPET_TAG)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        Tasks.clearAll();
        PlayerEyes.clearAll();
        Util.clearAll();
        Micro.clearServer();
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("narutie")
                .requires(s -> s.hasPermission(2));
        for (Eye eye : Eye.values()) {
            root.then(Commands.literal(eye.id).executes(ctx -> {
                PlayerEyes.awaken(player(ctx.getSource()), eye);
                return 1;
            }));
        }
        root.then(Commands.literal("reset").executes(ctx -> {
            PlayerEyes.reset(player(ctx.getSource()));
            return 1;
        }));
        root.then(Commands.literal("moon").executes(ctx -> {
            MoonAwakening.set(player(ctx.getSource()), MoonAwakening.NEEDED);
            return 1;
        }));
        root.then(Commands.literal("form").then(Commands.argument("n", IntegerArgumentType.integer(1, 4))
                .executes(ctx -> {
                    Destruction.setForm(player(ctx.getSource()), IntegerArgumentType.getInteger(ctx, "n"));
                    return 1;
                })));
        root.then(Commands.literal("stage").then(Commands.argument("n", IntegerArgumentType.integer(1, 8))
                .executes(ctx -> {
                    Kokugan.setStage(player(ctx.getSource()), IntegerArgumentType.getInteger(ctx, "n"));
                    return 1;
                })));
        event.getDispatcher().register(root);
    }

    private static ServerPlayer player(CommandSourceStack source) throws CommandSyntaxException {
        return source.getPlayerOrException();
    }
}
