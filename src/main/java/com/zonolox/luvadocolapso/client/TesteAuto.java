package com.zonolox.luvadocolapso.client;

import com.zonolox.luvadocolapso.*;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.WorldPreset;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.function.Consumer;

@Mod.EventBusSubscriber(modid = LuvaMod.ID, value = Dist.CLIENT)
public class TesteAuto {
    static int t = -1; static boolean criou;
    static WorldPreset plano() { try { var f = WorldPreset.class.getDeclaredField("FLAT"); f.setAccessible(true); return (WorldPreset) f.get(null); } catch (Exception e) { throw new RuntimeException(e); } }
    static void log(String s) { System.out.println("TESTE " + t + " " + s); }
    static void srv(Consumer<ServerPlayer> c) {
        var s = Minecraft.getInstance().getSingleplayerServer();
        s.execute(() -> { try { c.accept(s.getPlayerList().getPlayers().get(0)); } catch (Throwable e) { log("FALHA " + e); e.printStackTrace(); } });
    }
    static void cmd(String... cs) { srv(p -> { for (String c : cs) p.server.getCommands().performCommand(p.server.createCommandSourceStack().withSuppressedOutput(), c); }); }
    static void usar(Poder d) {
        srv(p -> { ItemStack l = p.getMainHandItem(); LuvaItem.selecionar(l, d);
            l.use(p.level, p, InteractionHand.MAIN_HAND);
            log("usou " + d + " recarga=" + LuvaItem.falta(l, d, p.level) + " pos=" + p.position()); });
    }
    static void foto(String n) { Minecraft mc = Minecraft.getInstance(); Screenshot.grab(mc.gameDirectory, n + ".png", mc.getMainRenderTarget(), x -> {}); log("foto " + n); }
    static void olhar(float yaw, float pitch) { var p = Minecraft.getInstance().player; p.setYRot(yaw); p.setXRot(pitch); srv(s -> { s.setYRot(yaw); s.setXRot(pitch); }); }
    static void contar(String o) { srv(p -> { StringBuilder b = new StringBuilder(o); p.getLevel().getAllEntities().forEach(e -> { if (e != p && e.distanceTo(p) < 40 && !(e instanceof net.minecraft.world.entity.item.ItemEntity) && e.getType() != net.minecraft.world.entity.EntityType.SLIME) b.append(" [").append(e.getType().toShortString()).append(String.format(" %.1f,%.1f,%.1f", e.getX(), e.getY(), e.getZ())).append(e instanceof net.minecraft.world.entity.LivingEntity l ? " vida=" + l.getHealth() + " alt=" + l.getBbHeight() : "").append("]"); }); log(b.toString()); }); }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (!criou && mc.screen instanceof TitleScreen) {
            criou = true;
            var ra = RegistryAccess.BUILTIN.get();
            mc.createLevel("t", new LevelSettings("t", GameType.CREATIVE, false, Difficulty.NORMAL, true, new GameRules(), DataPackConfig.DEFAULT), ra, plano().create(ra, 5L, false, false));
            return;
        }
        if (mc.player == null || mc.level == null) return;
        t++;
        switch (t) {
            case 40 -> { cmd("time set 5000", "gamerule doDaylightCycle false", "gamerule doMobSpawning false", "weather clear", "kill @e[type=!player]", "fill -30 -64 -30 30 -61 30 stone", "fill -30 -60 -30 30 -60 30 grass_block", "tp @p 0.5 -59 0.5 0 12",
                    "summon cow 0.5 -59 7.5 {NoAI:0b}", "summon pig 3.5 -59 8.5", "summon creeper -3.5 -59 9.5 {NoAI:1b}");
                srv(p -> { ItemStack l = new ItemStack(LuvaMod.LUVA.get()); l.getOrCreateTag().putInt("Liberados", 255); p.setItemInHand(InteractionHand.MAIN_HAND, l); int i = 1; for (var n : LuvaMod.NUCLEOS.values()) p.getInventory().setItem(i++, new ItemStack(n.get())); }); }
            case 80 -> { olhar(0, 12); srv(p -> LuvaItem.selecionar(p.getMainHandItem(), Poder.BURACO)); }
            case 90 -> foto("01_mao");
            case 92 -> mc.setScreen(new RodaScreen());
            case 115 -> foto("02_roda");
            case 117 -> { mc.setScreen(null); srv(p -> { var c = p.getLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.Cow.class, p.getBoundingBox().inflate(30)); if (!c.isEmpty()) c.get(0).teleportTo(0.5, -59, 7.5); }); olhar(0, 8); }
            case 122 -> usar(Poder.PUXAO);
            case 150 -> { foto("03_puxao"); contar("segurando"); }
            case 152 -> usar(Poder.PUXAO);
            case 185 -> contar("depois do arremesso");
            case 190 -> olhar(0, 50);
            case 195 -> usar(Poder.PUXAO);
            case 200 -> olhar(0, 0);
            case 215 -> { foto("04_bloco"); contar("bloco"); }
            case 217 -> usar(Poder.PUXAO);
            case 250 -> { contar("bloco caiu"); olhar(0, 25); }
            case 255 -> usar(Poder.METEORO);
            case 260 -> olhar(0, 0);
            case 285 -> foto("05_meteoro");
            case 287 -> usar(Poder.METEORO);
            case 293 -> foto("06_meteoro_voando");
            case 330 -> { contar("meteoro caiu"); foto("07_cratera"); cmd("tp @p 0.5 -59 0.5 180 8", "summon zombie 0.5 -59 -8 {NoAI:0b,IsBaby:0b,ArmorItems:[{},{},{},{id:stone,Count:1b}]}", "summon sheep 4 -59 -9", "summon chicken -3 -59 -9"); }
            case 340 -> { olhar(180, 2); contar("normal"); }
            case 345 -> usar(Poder.TAMANHO);
            case 356 -> { contar("mini"); foto("08_mini"); usar(Poder.TAMANHO); }
            case 370 -> { contar("gigante"); foto("09_gigante"); }
            case 372 -> usar(Poder.CONGELAR);
            case 380 -> { foto("10_congelar"); contar("congelado A"); }
            case 420 -> contar("congelado B");
            case 421 -> { cmd("kill @e[type=!player]", "tp @p 0.5 -59 0.5 180 9", "summon zombie -4 -59 -9", "summon cow 5 -59 -8", "summon sheep 1 -59 -13", "summon pig -3 -59 -5"); olhar(180, 9); }
            case 426 -> { contar("antes do buraco"); usar(Poder.BURACO); }
            case 445 -> contar("sugando 1");
            case 466 -> contar("sugando 2");
            case 465 -> foto("11_buraco");
            case 500 -> foto("12_buraco2");
            case 540 -> { contar("buraco fim"); olhar(90, 10); }
            case 545 -> usar(Poder.SALTO);
            case 560 -> { srv(p -> log("salto pos=" + p.position())); usar(Poder.VOLTAR); }
            case 575 -> srv(p -> log("voltou pos=" + p.position()));
            case 580 -> { cmd("tp @p 20.5 -59 20.5 180 15", "summon zombie 20.5 -59 15", "summon cow 23 -59 14", "summon husk 16 -59 15"); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); }
            case 600 -> { foto("13_terceira"); usar(Poder.COLAPSO); }
            case 614 -> foto("14_colapso");
            case 628 -> { foto("15_colapso2"); contar("colapso"); }
            case 640 -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            case 700 -> { foto("16_frente"); contar("colapso fim"); mc.options.setCameraType(CameraType.FIRST_PERSON); cmd("gamemode survival @p"); srv(p -> p.getMainHandItem().getTag().putInt("Liberados", 5)); }
            case 720 -> mc.setScreen(new RodaScreen());
            case 740 -> { foto("17_bloqueados"); mc.setScreen(null); }
            case 745 -> srv(p -> { log("receita=" + p.server.getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation("luvadocolapso:luva")).isPresent());
                p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(LuvaMod.NUCLEOS.get(Poder.SALTO).get())); p.getOffhandItem().use(p.level, p, InteractionHand.OFF_HAND); log("liberados=" + LuvaItem.liberados(p.getMainHandItem()));
                int n = 0; var tab = p.server.getLootTables().get(new net.minecraft.resources.ResourceLocation("chests/simple_dungeon"));
                for (int k = 0; k < 400; k++) for (ItemStack s : tab.getRandomItems(new net.minecraft.world.level.storage.loot.LootContext.Builder(p.getLevel()).withRandom(p.getRandom()).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, p.position()).create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST))) if (s.getItem() instanceof NucleoItem) n++;
                log("nucleos em 400 baus=" + n); });
            case 760 -> { log("FIM"); mc.stop(); }
            default -> {}
        }
    }
}
