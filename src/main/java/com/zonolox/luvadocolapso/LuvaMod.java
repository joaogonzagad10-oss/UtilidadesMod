package com.zonolox.luvadocolapso;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.EnumMap;
import java.util.Map;

@Mod(LuvaMod.ID)
public class LuvaMod {
    public static final String ID = "luvadocolapso";

    public static final DeferredRegister<Item> ITENS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final DeferredRegister<EntityType<?>> ENTIDADES = DeferredRegister.create(ForgeRegistries.ENTITIES, ID);

    public static final CreativeModeTab ABA = new CreativeModeTab(ID) {
        @Override
        public ItemStack makeIcon() {
            return new ItemStack(LUVA.get());
        }
    };

    public static final RegistryObject<Item> LUVA = ITENS.register("luva",
            () -> new LuvaItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant().tab(ABA)));

    public static final Map<Poder, RegistryObject<Item>> NUCLEOS = new EnumMap<>(Poder.class);

    static {
        for (Poder p : Poder.TODOS) {
            if (p == Poder.PUXAO) continue; // a luva ja vem com o Puxao
            NUCLEOS.put(p, ITENS.register("nucleo_" + p.id,
                    () -> new NucleoItem(p, new Item.Properties().stacksTo(16).rarity(Rarity.RARE).tab(ABA))));
        }
    }

    public static final RegistryObject<EntityType<PedacoEntity>> PEDACO = ENTIDADES.register("pedaco",
            () -> EntityType.Builder.<PedacoEntity>of(PedacoEntity::new, MobCategory.MISC)
                    .sized(0.9f, 0.9f).clientTrackingRange(8).updateInterval(1).setShouldReceiveVelocityUpdates(false)
                    .build("pedaco"));

    public static final RegistryObject<EntityType<BuracoNegroEntity>> BURACO = ENTIDADES.register("buraco_negro",
            () -> EntityType.Builder.<BuracoNegroEntity>of(BuracoNegroEntity::new, MobCategory.MISC)
                    .sized(1.5f, 1.5f).fireImmune().clientTrackingRange(8).updateInterval(20)
                    .build("buraco_negro"));

    public LuvaMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITENS.register(bus);
        ENTIDADES.register(bus);
        Rede.registrar();
    }
}
