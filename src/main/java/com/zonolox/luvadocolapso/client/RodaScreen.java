package com.zonolox.luvadocolapso.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Matrix4f;
import com.zonolox.luvadocolapso.LuvaItem;
import com.zonolox.luvadocolapso.LuvaMod;
import com.zonolox.luvadocolapso.Poder;
import com.zonolox.luvadocolapso.Rede;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** A roda de poderes que abre no H. Fatias grandes, pensadas pro toque no celular. */
public class RodaScreen extends Screen {
    private static final int N = Poder.TODOS.length;
    private static final int QUADROS = 8;
    private static final double FATIA = Math.PI * 2 / N;

    private final long abriu = System.currentTimeMillis();
    private final float[] destaque = new float[N];
    private int ultimo = -1;

    public RodaScreen() { super(new TranslatableComponent("tela.luvadocolapso.titulo")); }

    @Override
    public boolean isPauseScreen() { return false; }

    private float raioFora() { return Math.min(Math.min(width, height) * 0.45f, 150f); }
    private float raioDentro() { return raioFora() * 0.44f; }

    /** Qual fatia esta debaixo do dedo/mouse, ou -1. A fatia 0 fica no topo. */
    private int fatia(double mx, double my) {
        double dx = mx - width / 2.0, dy = my - height / 2.0, d = Math.hypot(dx, dy);
        if (d < raioDentro() || d > raioFora() * 1.12) return -1;
        return Math.floorMod((int) Math.floor((Math.atan2(dy, dx) + Math.PI / 2 + FATIA / 2) / FATIA), N);
    }

    @Override
    public void render(PoseStack pose, int mx, int my, float parcial) {
        ItemStack luva = LuvaItem.naMao(minecraft.player);
        if (luva.isEmpty()) { onClose(); return; }
        fill(pose, 0, 0, width, height, 0x90080610);

        float t = (System.currentTimeMillis() - abriu) / 1000f;
        float abre = Mth.clamp(t / 0.18f, 0, 1);
        abre = 1 - (1 - abre) * (1 - abre) * (1 - abre);
        float cx = width / 2f, cy = height / 2f;
        float ro = raioFora() * (0.6f + 0.4f * abre), ri = raioDentro() * (0.6f + 0.4f * abre);
        int sob = fatia(mx, my);
        if (sob != ultimo) {
            if (sob >= 0) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_HAT, 1.7f, 0.25f));
            ultimo = sob;
        }
        Poder atual = LuvaItem.poder(luva);

        // fatias
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableTexture();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Matrix4f m = pose.last().pose();
        for (int i = 0; i < N; i++) {
            destaque[i] = Mth.lerp(0.25f, destaque[i], i == sob ? 1f : 0f);
            Poder p = Poder.TODOS[i];
            boolean livre = LuvaItem.liberado(luva, p, minecraft.player);
            float fora = ro + destaque[i] * 8f;
            double a0 = i * FATIA - Math.PI / 2 - FATIA / 2 + 0.022, a1 = a0 + FATIA - 0.044;
            int base = livre ? misturar(0x1B1822, p.cor, 0.10f + 0.30f * destaque[i]) : 0x121016;
            int borda = livre ? misturar(0x2A2633, p.cor, 0.28f + 0.45f * destaque[i]) : 0x1C1921;
            arco(m, cx, cy, ri, fora, a0, a1, base, borda, (int) (235 * abre));
            int brilho = livre ? p.cor : 0x3A3642;
            float grossa = p == atual ? 3.5f : 1.5f;
            arco(m, cx, cy, fora, fora + grossa, a0, a1, brilho, brilho, (int) (255 * abre));
            if (p == atual) arco(m, cx, cy, ri - 3f, ri - 1f, a0, a1, brilho, brilho, (int) (255 * abre));
            // recarga preenchendo a fatia
            int falta = LuvaItem.falta(luva, p, minecraft.level);
            if (falta > 0) arco(m, cx, cy, ri, ri + (fora - ri) * falta / p.recarga, a0, a1, 0, 0, 150);
        }
        // miolo
        int corMiolo = (sob >= 0 ? Poder.TODOS[sob] : atual).cor;
        arco(m, cx, cy, 0, ri - 5f, 0, Math.PI * 2, misturar(0x0D0B12, corMiolo, 0.22f), 0x0D0B12, (int) (240 * abre));
        // rachaduras girando em volta do miolo
        for (int i = 0; i < 12; i++) {
            double a = t * 0.5 + i * Math.PI / 6;
            arco(m, cx, cy, ri - 7f, ri - 5f, a, a + 0.28, corMiolo, corMiolo, (int) (170 * abre));
        }
        RenderSystem.enableCull();
        RenderSystem.enableTexture();

        // icones
        for (int i = 0; i < N; i++) {
            Poder p = Poder.TODOS[i];
            boolean livre = LuvaItem.liberado(luva, p, minecraft.player);
            double a = i * FATIA - Math.PI / 2;
            float r = (ri + ro) / 2 + destaque[i] * 4f;
            int tam = Math.round((raioFora() - raioDentro()) * 0.52f * (1 + 0.18f * destaque[i]) * abre);
            int x = Math.round(cx + (float) Math.cos(a) * r) - tam / 2, y = Math.round(cy + (float) Math.sin(a) * r) - tam / 2;
            if (livre) icone(pose, p, x, y, tam, 1f);
            else cadeado(pose, x, y, tam);
            int falta = LuvaItem.falta(luva, p, minecraft.level);
            if (falta > 0) drawCenteredString(pose, font, String.valueOf(falta / 20 + 1), x + tam / 2, y + tam / 2 - 4, 0xFFFFFF);
        }

        // texto no meio
        Poder p = sob >= 0 ? Poder.TODOS[sob] : atual;
        boolean livre = LuvaItem.liberado(luva, p, minecraft.player);
        int largura = Math.max(40, (int) (ri * 1.55f));
        String nome = new TranslatableComponent(p.chave()).getString();
        List<FormattedCharSequence> linhas = font.split(new TranslatableComponent(p.chave() + (livre ? ".desc" : ".onde")), (int) (largura / 0.8f));
        float alt = 12 + linhas.size() * 8f;
        float y = cy - alt / 2;
        drawCenteredString(pose, font, nome, (int) cx, (int) y, livre ? p.cor : 0x8A8494);
        pose.pushPose();
        pose.translate(cx, y + 12, 0);
        pose.scale(0.8f, 0.8f, 1);
        for (int i = 0; i < linhas.size(); i++)
            font.drawShadow(pose, linhas.get(i), -font.width(linhas.get(i)) / 2f, i * 10, livre ? 0xD8D4E0 : 0x9A93A6);
        pose.popPose();
        super.render(pose, mx, my, parcial);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int botao) {
        int i = fatia(mx, my);
        if (i < 0) { onClose(); return true; }
        ItemStack luva = LuvaItem.naMao(minecraft.player);
        Poder p = Poder.TODOS[i];
        if (luva.isEmpty() || !LuvaItem.liberado(luva, p, minecraft.player)) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.CHAIN_BREAK, 0.8f));
            return true;
        }
        LuvaItem.selecionar(luva, p); // muda na hora; o servidor confirma
        Rede.CANAL.sendToServer(new Rede.Selecionar(i));
        onClose();
        return true;
    }

    @Override
    public boolean keyPressed(int tecla, int scan, int mods) {
        if (Teclas.RODA.matches(tecla, scan)) { onClose(); return true; }
        return super.keyPressed(tecla, scan, mods);
    }

    // ---- desenho ----
    public static void icone(PoseStack pose, Poder p, int x, int y, int tam, float alfa) {
        int q = (int) (System.currentTimeMillis() / 90 % QUADROS);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, new ResourceLocation(LuvaMod.ID, "textures/gui/" + p.id + ".png"));
        RenderSystem.setShaderColor(1, 1, 1, alfa);
        RenderSystem.enableBlend();
        GuiComponent.blit(pose, x, y, tam, tam, 0, q * 32, 32, 32, 32, 32 * QUADROS);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    private static void cadeado(PoseStack pose, int x, int y, int tam) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, new ResourceLocation(LuvaMod.ID, "textures/gui/cadeado.png"));
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.enableBlend();
        GuiComponent.blit(pose, x, y, tam, tam, 0, 0, 32, 32, 32, 32);
    }

    private static void arco(Matrix4f m, float cx, float cy, float r0, float r1, double a0, double a1, int c0, int c1, int alfa) {
        int passos = Math.max(2, (int) Math.ceil((a1 - a0) / 0.09));
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i <= passos; i++) {
            double a = a0 + (a1 - a0) * i / passos;
            float c = (float) Math.cos(a), s = (float) Math.sin(a);
            b.vertex(m, cx + c * r1, cy + s * r1, 0).color(c1 >> 16 & 255, c1 >> 8 & 255, c1 & 255, alfa).endVertex();
            b.vertex(m, cx + c * r0, cy + s * r0, 0).color(c0 >> 16 & 255, c0 >> 8 & 255, c0 & 255, alfa).endVertex();
        }
        Tesselator.getInstance().end();
    }

    private static int misturar(int a, int b, float f) {
        int r = (int) Mth.lerp(f, a >> 16 & 255, b >> 16 & 255), g = (int) Mth.lerp(f, a >> 8 & 255, b >> 8 & 255), z = (int) Mth.lerp(f, a & 255, b & 255);
        return r << 16 | g << 8 | z;
    }
}
