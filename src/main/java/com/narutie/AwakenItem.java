package com.narutie;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** Предметы пробуждения. */
public class AwakenItem extends Item {
    private final Eye eye;

    public AwakenItem(Eye eye) {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
        this.eye = eye;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
        ItemStack stack = user.getItemInHand(hand);
        if (user instanceof ServerPlayer player) {
            if (PlayerEyes.has(player, eye)) {
                say(player, eye.title + " уже пробуждён");
                return InteractionResultHolder.fail(stack);
            }
            if (eye == Eye.TENSEIGAN) {
                long time = level.getDayTime() % 24000;
                if (level.dimension() != Level.OVERWORLD || time < 13000 || time > 23000
                        || !level.canSeeSky(player.blockPosition().above())) {
                    say(player, "Нужна луна: используй ночью под открытым небом");
                    return InteractionResultHolder.fail(stack);
                }
            } else if (eye == Eye.KETSURYUGAN && player.getHealth() > 6.0F) {
                say(player, "Кровь молчит... Нужно быть на грани смерти (3 сердца или меньше)");
                return InteractionResultHolder.fail(stack);
            }
            if (!player.getAbilities().instabuild) stack.shrink(1);
            player.setHealth(player.getMaxHealth());
            PlayerEyes.awaken(player, eye);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static void say(ServerPlayer player, String text) {
        player.displayClientMessage(Component.literal(text).withStyle(ChatFormatting.GRAY), true);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal(switch (eye) {
            case TENSEIGAN -> "Ночью под луной пробуждает Тенсейган";
            case KETSURYUGAN -> "На грани смерти пробуждает Кэцурюган";
            case KOKUGAN -> "Печать кармы: пробуждает Кокуган";
            case DESTRUCTION -> "Пробуждает Волшебные глаза разрушения";
            case HAWK -> "Пробуждает Ястребиный глаз";
        }).withStyle(ChatFormatting.GRAY));
    }
}
