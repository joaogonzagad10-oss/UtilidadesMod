package com.zonolox.luvadocolapso;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** Use com a luva no inventario para liberar o poder nela. */
public class NucleoItem extends Item {
    public final Poder poder;

    public NucleoItem(Poder poder, Properties p) {
        super(p);
        this.poder = poder;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(s);
        boolean temLuva = false;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack luva = player.getInventory().getItem(i);
            if (!(luva.getItem() instanceof LuvaItem)) continue;
            temLuva = true;
            if ((LuvaItem.liberados(luva) & 1 << poder.ordinal()) != 0) continue;
            LuvaItem.liberar(luva, poder);
            LuvaItem.selecionar(luva, poder);
            if (!player.getAbilities().instabuild) s.shrink(1);
            level.playSound(null, player.blockPosition(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 1f, 1.3f);
            Poderes.anel((ServerLevel) level, player.position().add(0, 1, 0), 1.2, poder, 40);
            player.displayClientMessage(new TranslatableComponent("msg.luvadocolapso.liberou",
                    new TranslatableComponent(poder.chave())).withStyle(e -> e.withColor(poder.cor)), true);
            return InteractionResultHolder.consume(s);
        }
        player.displayClientMessage(new TranslatableComponent(temLuva ? "msg.luvadocolapso.ja_tem" : "msg.luvadocolapso.sem_luva")
                .withStyle(ChatFormatting.RED), true);
        return InteractionResultHolder.fail(s);
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> l, TooltipFlag f) {
        l.add(new TranslatableComponent(poder.chave()).withStyle(e -> e.withColor(poder.cor)));
        l.add(new TranslatableComponent("dica.luvadocolapso.nucleo").withStyle(ChatFormatting.GRAY));
    }
}
