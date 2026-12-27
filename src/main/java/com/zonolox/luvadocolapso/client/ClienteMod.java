package com.zonolox.luvadocolapso.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.zonolox.luvadocolapso.LuvaItem;
import com.zonolox.luvadocolapso.LuvaMod;
import com.zonolox.luvadocolapso.Poder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ClientRegistry;
import net.minecraftforge.client.event.ColorHandlerEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.gui.ForgeIngameGui;
import net.minecraftforge.client.gui.OverlayRegistry;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = LuvaMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClienteMod {
    @SubscribeEvent
    public static void preparar(FMLClientSetupEvent e) {
        e.enqueueWork(() -> {
            ClientRegistry.registerKeyBinding(Teclas.RODA);
            ClientRegistry.registerKeyBinding(Teclas.PROXIMO);
        });
        OverlayRegistry.registerOverlayAbove(ForgeIngameGui.HOTBAR_ELEMENT, "Luva do Colapso",
                (gui, pose, parcial, w, h) -> hud(pose, w, h));
    }

    @SubscribeEvent
    public static void desenhistas(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(LuvaMod.PEDACO.get(), PedacoRenderer::new);
        e.registerEntityRenderer(LuvaMod.BURACO.get(), BuracoNegroRenderer::new);
    }

    /** As rachaduras pulsam na cor do poder escolhido. */
    @SubscribeEvent
    public static void cores(ColorHandlerEvent.Item e) {
        e.getItemColors().register((pilha, camada) -> {
            if (camada != 1) return -1;
            Poder p = LuvaItem.poder(pilha);
            float t = (System.currentTimeMillis() % 100000L) / 1000f;
            float f = 0.80f + 0.20f * Mth.sin(t * 3.2f);
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && LuvaItem.falta(pilha, p, mc.level) > 0) f *= 0.45f; // apagada na recarga
            return (int) (p.r() * f * 255) << 16 | (int) (p.g() * f * 255) << 8 | (int) (p.b() * f * 255);
        }, LuvaMod.LUVA.get());
    }

    /** Icone pequeno do poder atual, ao lado da barra de itens. */
    private static void hud(PoseStack pose, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || mc.player.isSpectator()) return;
        ItemStack luva = LuvaItem.naMao(mc.player);
        if (luva.isEmpty()) return;
        Poder p = LuvaItem.poder(luva);
        int x = w / 2 + 122, y = h - 21;
        GuiComponent.fill(pose, x - 1, y - 1, x + 19, y + 19, 0xFF000000 | p.cor);
        GuiComponent.fill(pose, x, y, x + 18, y + 18, 0xFF15131A);
        RodaScreen.icone(pose, p, x + 1, y + 1, 16, 1f);
        int falta = LuvaItem.falta(luva, p, mc.level);
        if (falta > 0) {
            int alt = Mth.ceil(18f * falta / p.recarga);
            RenderSystem.enableBlend();
            GuiComponent.fill(pose, x, y + 18 - alt, x + 18, y + 18, 0xB0000000);
            String s = String.valueOf(falta / 20 + 1);
            mc.font.drawShadow(pose, s, x + 9 - mc.font.width(s) / 2f, y + 5, 0xFFFFFF);
        }
    }
}
