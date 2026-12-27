package com.zonolox.luvadocolapso;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.network.PacketDistributor;

import java.util.UUID;

/** Tamanho dos mobs encolhidos e gigantes. */
public class Escala {
    public static final String TAG = "luvadocolapso_escala";
    public static final float MINI = 0.35f, GIGANTE = 2.5f;
    private static final UUID MODIFICADOR = UUID.fromString("6f0b1a52-3c5e-4d0c-9d4e-5a1f3c7be101");

    public static float de(LivingEntity e) {
        float f = e.getPersistentData().getFloat(TAG);
        return f <= 0 ? 1f : f;
    }

    public static void mudar(Mob m, float nova) {
        if (nova == 1f) m.getPersistentData().remove(TAG);
        else m.getPersistentData().putFloat(TAG, nova);
        float vida = m.getHealth() / m.getMaxHealth();
        // mini: fraco e rapidinho; gigante: forte e mais lento
        double forca = nova < 1 ? -0.7 : nova > 1 ? 1.5 : 0;
        double velocidade = nova < 1 ? 0.15 : nova > 1 ? -0.1 : 0;
        modificar(m, Attributes.MAX_HEALTH, forca);
        modificar(m, Attributes.ATTACK_DAMAGE, forca);
        modificar(m, Attributes.MOVEMENT_SPEED, velocidade);
        m.setHealth(Math.max(1f, vida * m.getMaxHealth()));
        m.refreshDimensions();
        Rede.CANAL.send(PacketDistributor.TRACKING_ENTITY.with(() -> m), new Rede.Tamanho(m.getId(), nova));
    }

    private static void modificar(Mob m, Attribute a, double v) {
        AttributeInstance i = m.getAttribute(a);
        if (i == null) return;
        i.removeModifier(MODIFICADOR);
        if (v != 0) i.addPermanentModifier(new AttributeModifier(MODIFICADOR, "Luva do Colapso", v, AttributeModifier.Operation.MULTIPLY_TOTAL));
    }
}
