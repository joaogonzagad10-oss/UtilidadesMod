package com.zonolox.luvadocolapso;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraftforge.event.LootTableLoadEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.Set;

@Mod.EventBusSubscriber(modid = LuvaMod.ID)
public class Eventos {
    private static final Set<String> BAUS = Set.of(
            "chests/simple_dungeon", "chests/abandoned_mineshaft", "chests/desert_pyramid", "chests/jungle_temple",
            "chests/stronghold_corridor", "chests/stronghold_library", "chests/end_city_treasure", "chests/nether_bridge",
            "chests/bastion_treasure", "chests/ruined_portal", "chests/woodland_mansion", "chests/buried_treasure");

    @SubscribeEvent
    public static void jogador(TickEvent.PlayerTickEvent e) {
        if (e.phase == TickEvent.Phase.END && e.side == LogicalSide.SERVER && e.player instanceof ServerPlayer p) Poderes.tickJogador(p);
    }

    @SubscribeEvent
    public static void servidor(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END) Poderes.tickServidor();
    }

    @SubscribeEvent
    public static void parou(ServerStoppedEvent e) { Poderes.limparTudo(); }

    @SubscribeEvent
    public static void saiu(PlayerEvent.PlayerLoggedOutEvent e) { Poderes.esquecer(e.getPlayer()); }

    @SubscribeEvent
    public static void renasceu(PlayerEvent.PlayerRespawnEvent e) { Poderes.esquecer(e.getPlayer()); }

    @SubscribeEvent
    public static void congelado(LivingEvent.LivingUpdateEvent e) {
        if (e.getEntityLiving() instanceof Mob m && Poderes.estaCongelado(m)) e.setCanceled(true);
    }

    // ---- tamanho ----
    @SubscribeEvent
    public static void medidas(EntityEvent.Size e) {
        if (!(e.getEntity() instanceof Mob m)) return;
        float s = Escala.de(m);
        if (s == 1f) return;
        e.setNewSize(e.getNewSize().scale(s));
        e.setNewEyeHeight(e.getNewEyeHeight() * s);
    }

    @SubscribeEvent
    public static void entrou(EntityJoinWorldEvent e) {
        if (e.getEntity() instanceof Mob m && Escala.de(m) != 1f) m.refreshDimensions();
    }

    @SubscribeEvent
    public static void viu(PlayerEvent.StartTracking e) {
        if (e.getTarget() instanceof Mob m && Escala.de(m) != 1f && e.getPlayer() instanceof ServerPlayer p)
            Rede.CANAL.send(PacketDistributor.PLAYER.with(() -> p), new Rede.Tamanho(m.getId(), Escala.de(m)));
    }

    // ---- onde achar os nucleos ----
    @SubscribeEvent
    public static void bau(LootTableLoadEvent e) {
        if (!e.getName().getNamespace().equals("minecraft") || !BAUS.contains(e.getName().getPath())) return;
        LootPool.Builder b = LootPool.lootPool().name("luvadocolapso_nucleos").setRolls(ConstantValue.exactly(1))
                .when(LootItemRandomChanceCondition.randomChance(0.25f));
        LuvaMod.NUCLEOS.forEach((p, i) -> b.add(LootItem.lootTableItem(i.get()).setWeight(p == Poder.COLAPSO ? 1 : 4)));
        e.getTable().addPool(b.build());
    }

    @SubscribeEvent
    public static void morreu(LivingDropsEvent e) {
        LivingEntity m = e.getEntityLiving();
        if (!e.isRecentlyHit() || m.level.isClientSide) return;
        EntityType<?> t = m.getType();
        Poder p; double chance;
        if (t == EntityType.BLAZE) { p = Poder.METEORO; chance = 0.10; }
        else if (t == EntityType.WITHER_SKELETON) { p = Poder.BURACO; chance = 0.10; }
        else if (t == EntityType.STRAY) { p = Poder.CONGELAR; chance = 0.12; }
        else if (t == EntityType.WITCH) { p = Poder.VOLTAR; chance = 0.12; }
        else if (t == EntityType.ENDERMAN) { p = Poder.SALTO; chance = 0.08; }
        else if (t == EntityType.SLIME) { p = Poder.TAMANHO; chance = 0.03; }
        else if (t == EntityType.RAVAGER) { p = Poder.COLAPSO; chance = 0.40; }
        else if (t == EntityType.WITHER) { p = Poder.COLAPSO; chance = 1; }
        else return;
        chance += 0.02 * e.getLootingLevel();
        if (m.getRandom().nextDouble() < chance)
            e.getDrops().add(new ItemEntity(m.level, m.getX(), m.getY(), m.getZ(), new ItemStack(LuvaMod.NUCLEOS.get(p).get())));
    }
}
