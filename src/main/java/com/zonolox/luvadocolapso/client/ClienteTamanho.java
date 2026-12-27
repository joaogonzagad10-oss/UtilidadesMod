package com.zonolox.luvadocolapso.client;

import com.zonolox.luvadocolapso.Escala;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Mob;

public class ClienteTamanho {
    public static void aplicar(int id, float escala) {
        if (Minecraft.getInstance().level != null && Minecraft.getInstance().level.getEntity(id) instanceof Mob m) {
            m.getPersistentData().putFloat(Escala.TAG, escala);
            m.refreshDimensions();
        }
    }
}
