package com.zonolox.luvadocolapso;

import com.zonolox.luvadocolapso.client.ClienteTamanho;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

public class Rede {
    private static final String V = "1";
    public static final SimpleChannel CANAL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(LuvaMod.ID, "principal"), () -> V, V::equals, V::equals);

    public static void registrar() {
        CANAL.registerMessage(0, Selecionar.class, Selecionar::escrever, Selecionar::ler, Selecionar::tratar);
        CANAL.registerMessage(1, Tamanho.class, Tamanho::escrever, Tamanho::ler, Tamanho::tratar);
    }

    /** Cliente -> servidor: escolheu um poder na roda. */
    public record Selecionar(int poder) {
        void escrever(FriendlyByteBuf b) { b.writeByte(poder); }
        static Selecionar ler(FriendlyByteBuf b) { return new Selecionar(b.readByte()); }
        void tratar(Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> {
                ServerPlayer p = c.get().getSender();
                if (p == null || poder < 0 || poder >= Poder.TODOS.length) return;
                ItemStack luva = LuvaItem.naMao(p);
                Poder novo = Poder.TODOS[poder];
                if (luva.isEmpty() || !LuvaItem.liberado(luva, novo, p)) return;
                LuvaItem.selecionar(luva, novo);
                p.level.playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.4f, 1.6f);
            });
            c.get().setPacketHandled(true);
        }
    }

    /** Servidor -> cliente: o mob encolheu ou cresceu. */
    public record Tamanho(int entidade, float escala) {
        void escrever(FriendlyByteBuf b) { b.writeVarInt(entidade); b.writeFloat(escala); }
        static Tamanho ler(FriendlyByteBuf b) { return new Tamanho(b.readVarInt(), b.readFloat()); }
        void tratar(Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> ClienteTamanho.aplicar(entidade, escala)));
            c.get().setPacketHandled(true);
        }
    }
}
