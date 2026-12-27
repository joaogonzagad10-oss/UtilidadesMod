package com.zonolox.luvadocolapso.client;

import com.zonolox.luvadocolapso.Escala;
import com.zonolox.luvadocolapso.LuvaItem;
import com.zonolox.luvadocolapso.LuvaMod;
import com.zonolox.luvadocolapso.Poder;
import com.zonolox.luvadocolapso.Rede;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = LuvaMod.ID, value = Dist.CLIENT)
public class ClienteEventos {
    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || mc.player == null) return;
        while (Teclas.RODA.consumeClick()) {
            if (mc.screen != null) continue;
            if (LuvaItem.naMao(mc.player).isEmpty())
                mc.player.displayClientMessage(new TranslatableComponent("msg.luvadocolapso.segure"), true);
            else mc.setScreen(new RodaScreen());
        }
        while (Teclas.PROXIMO.consumeClick()) {
            ItemStack luva = LuvaItem.naMao(mc.player);
            if (mc.screen != null || luva.isEmpty()) continue;
            int i = LuvaItem.poder(luva).ordinal();
            for (int k = 1; k < Poder.TODOS.length; k++) {
                Poder p = Poder.de(i + k);
                if (!LuvaItem.liberado(luva, p, mc.player)) continue;
                Rede.CANAL.sendToServer(new Rede.Selecionar(p.ordinal()));
                mc.player.displayClientMessage(new TranslatableComponent(p.chave()).withStyle(x -> x.withColor(p.cor)), true);
                break;
            }
        }
    }

    private static float escala(LivingEntity e) { return e instanceof Mob ? Escala.de(e) : 1f; }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void antes(RenderLivingEvent.Pre<?, ?> e) {
        float s = escala(e.getEntity());
        if (s == 1f) return;
        e.getPoseStack().pushPose();
        e.getPoseStack().scale(s, s, s);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void depois(RenderLivingEvent.Post<?, ?> e) {
        if (escala(e.getEntity()) != 1f) e.getPoseStack().popPose();
    }
}
