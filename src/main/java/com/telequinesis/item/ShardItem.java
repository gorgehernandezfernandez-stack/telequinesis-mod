package com.telequinesis.item;

import com.telequinesis.ModRegistry;
import com.telequinesis.core.PsiData;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Fragmento psíquico: recupera energía al instante. */
public class ShardItem extends Item {
    private static final float RESTORE = 60f;

    public ShardItem(Properties p) {
        super(p);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            PsiData data = PsiData.of(sp);
            if (data == null || data.energy >= PsiData.MAX_ENERGY) return InteractionResultHolder.pass(stack);
            data.energy = Math.min(PsiData.MAX_ENERGY, data.energy + RESTORE);
            if (!sp.getAbilities().instabuild) stack.shrink(1);
            sp.getCooldowns().addCooldown(this, 30);
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), ModRegistry.S_SHIELD.get(), SoundSource.PLAYERS, 0.8f, 1.5f);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.telequinesis.fragmento.tip").withStyle(ChatFormatting.GRAY));
    }
}
