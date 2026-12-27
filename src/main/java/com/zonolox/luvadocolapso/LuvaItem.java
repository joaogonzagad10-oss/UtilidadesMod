package com.zonolox.luvadocolapso;

import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

public class LuvaItem extends Item {
    private static final int TODOS_LIBERADOS = (1 << Poder.TODOS.length) - 1;

    public LuvaItem(Properties p) { super(p); }

    // ---- dados guardados na propria luva ----
    public static Poder poder(ItemStack s) {
        CompoundTag t = s.getTag();
        return t == null ? Poder.PUXAO : Poder.de(t.getInt("Poder"));
    }

    public static void selecionar(ItemStack s, Poder p) { s.getOrCreateTag().putInt("Poder", p.ordinal()); }

    public static int liberados(ItemStack s) {
        CompoundTag t = s.getTag();
        return 1 | (t == null ? 0 : t.getInt("Liberados"));
    }

    public static boolean liberado(ItemStack s, Poder p, @Nullable Player dono) {
        return (dono != null && dono.getAbilities().instabuild) || (liberados(s) & 1 << p.ordinal()) != 0;
    }

    public static void liberar(ItemStack s, Poder p) {
        s.getOrCreateTag().putInt("Liberados", liberados(s) | 1 << p.ordinal());
    }

    /** Ticks que faltam pro poder recarregar. */
    public static int falta(ItemStack s, Poder p, Level level) {
        CompoundTag t = s.getTag();
        if (t == null) return 0;
        long resta = t.getLong("Pronto_" + p.id) - level.getGameTime();
        return resta <= 0 || resta > p.recarga ? 0 : (int) resta;
    }

    private static void recarregar(ItemStack s, Poder p, Player dono) {
        int tempo = dono.getAbilities().instabuild ? Math.min(p.recarga, 10) : p.recarga;
        s.getOrCreateTag().putLong("Pronto_" + p.id, dono.level.getGameTime() + tempo);
    }

    /** Acha a luva na mao (principal primeiro). */
    public static ItemStack naMao(Player p) {
        if (p.getMainHandItem().getItem() instanceof LuvaItem) return p.getMainHandItem();
        if (p.getOffhandItem().getItem() instanceof LuvaItem) return p.getOffhandItem();
        return ItemStack.EMPTY;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            Poder p = poder(s);
            int falta = falta(s, p, level);
            if (!liberado(s, p, player)) {
                player.displayClientMessage(new TranslatableComponent("msg.luvadocolapso.bloqueado").withStyle(ChatFormatting.RED), true);
            } else if (falta > 0) {
                player.displayClientMessage(new TranslatableComponent("msg.luvadocolapso.recarregando", falta / 20 + 1).withStyle(ChatFormatting.GRAY), true);
            } else if (Poderes.usar(sp, p)) {
                recarregar(s, p, player);
            }
        }
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack antes, ItemStack depois, boolean mudouSlot) {
        return mudouSlot || antes.getItem() != depois.getItem();
    }

    @Override
    public void fillItemCategory(CreativeModeTab aba, NonNullList<ItemStack> lista) {
        if (this.allowdedIn(aba)) {
            ItemStack cheia = new ItemStack(this);
            cheia.getOrCreateTag().putInt("Liberados", TODOS_LIBERADOS);
            lista.add(cheia);
        }
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> l, TooltipFlag f) {
        Poder p = poder(s);
        l.add(new TranslatableComponent("dica.luvadocolapso.atual", new TranslatableComponent(p.chave())
                .withStyle(e -> e.withColor(p.cor))).withStyle(ChatFormatting.GRAY));
        l.add(new TranslatableComponent("dica.luvadocolapso.contagem", Integer.bitCount(liberados(s)), Poder.TODOS.length)
                .withStyle(ChatFormatting.DARK_GRAY));
        l.add(new TranslatableComponent("dica.luvadocolapso.tecla").withStyle(ChatFormatting.DARK_GRAY));
    }
}
