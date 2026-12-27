package com.zonolox.luvadocolapso;

import com.mojang.math.Vector3f;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/** O que cada poder faz. Tudo roda no servidor. */
public class Poderes {
    public static final String CONGELADO = "luvadocolapso_congelado";

    private record Foto(ResourceKey<Level> dim, Vec3 pos, float yaw, float pitch, float vida, int fome) {}

    private static class Arremesso {
        final LivingEntity alvo; final ServerPlayer dono; int idade;
        Arremesso(LivingEntity a, ServerPlayer d) { alvo = a; dono = d; }
    }

    private static class Onda {
        final ServerLevel level; final BlockPos centro; final ServerPlayer dono; int raio = 1, tick; int lancados;
        final List<UUID> atingidos = new ArrayList<>();
        Onda(ServerLevel l, BlockPos c, ServerPlayer d) { level = l; centro = c; dono = d; }
    }

    private static final Map<UUID, Entity> SEGURANDO = new HashMap<>();
    private static final Map<UUID, Deque<Foto>> PASSADO = new HashMap<>();
    private static final List<Arremesso> ARREMESSOS = new ArrayList<>();
    private static final List<Onda> ONDAS = new ArrayList<>();

    public static void limparTudo() {
        SEGURANDO.clear();
        PASSADO.clear();
        ARREMESSOS.clear();
        ONDAS.clear();
    }

    public static void esquecer(Player p) {
        SEGURANDO.remove(p.getUUID());
        PASSADO.remove(p.getUUID());
    }

    /** @return true se funcionou (entra em recarga) */
    public static boolean usar(ServerPlayer p, Poder poder) {
        return switch (poder) {
            case PUXAO -> puxao(p);
            case METEORO -> meteoro(p);
            case BURACO -> buraco(p);
            case CONGELAR -> congelar(p);
            case VOLTAR -> voltar(p);
            case SALTO -> salto(p);
            case TAMANHO -> tamanho(p);
            case COLAPSO -> colapso(p);
        };
    }

    // ------------------------------------------------------------------ mira

    @Nullable
    public static LivingEntity noCaminho(Level level, Vec3 de, Vec3 ate, double folga, Predicate<LivingEntity> filtro) {
        LivingEntity melhor = null;
        double dist = Double.MAX_VALUE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(de, ate).inflate(folga + 1))) {
            if (!e.isAlive() || e.isSpectator() || !filtro.test(e)) continue;
            AABB caixa = e.getBoundingBox().inflate(folga);
            double d;
            if (caixa.contains(de)) d = 0;
            else {
                Vec3 ponto = caixa.clip(de, ate).orElse(null);
                if (ponto == null) continue;
                d = ponto.distanceToSqr(de);
            }
            if (d < dist) { dist = d; melhor = e; }
        }
        return melhor;
    }

    private static BlockHitResult mirarBloco(Player p, double alcance) {
        Vec3 olho = p.getEyePosition();
        return p.level.clip(new ClipContext(olho, olho.add(p.getLookAngle().scale(alcance)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
    }

    @Nullable
    private static Mob mirarMob(Player p, double alcance) {
        BlockHitResult b = mirarBloco(p, alcance);
        LivingEntity e = noCaminho(p.level, p.getEyePosition(), b.getLocation(), 0.35, x -> x instanceof Mob);
        if (e == null) e = noCaminho(p.level, p.getEyePosition(), b.getLocation(), 0.9, x -> x instanceof Mob && p.hasLineOfSight(x)); // mira folgada pro celular
        return (Mob) e;
    }

    public static boolean podePegar(Level level, BlockPos pos, @Nullable Player p) {
        BlockState s = level.getBlockState(pos);
        if (s.isAir() || s.getMaterial().isLiquid() || s.hasBlockEntity() || s.getDestroySpeed(level, pos) < 0) return false;
        return p == null || (p.mayBuild() && level.mayInteract(p, pos));
    }

    private static boolean aviso(ServerPlayer p, String chave) {
        p.displayClientMessage(new TranslatableComponent("msg.luvadocolapso." + chave).withStyle(ChatFormatting.GRAY), true);
        return false;
    }

    private static void som(ServerPlayer p, SoundEvent s, float volume, float tom) {
        p.level.playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, volume, tom);
    }

    private static DustParticleOptions po(Poder p, float tam) {
        return new DustParticleOptions(new Vector3f(p.r(), p.g(), p.b()), tam);
    }

    public static void anel(ServerLevel l, Vec3 c, double raio, Poder p, int n) {
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            l.sendParticles(po(p, 1.3f), c.x + Math.cos(a) * raio, c.y, c.z + Math.sin(a) * raio, 1, 0, 0.05, 0, 0);
        }
    }

    private static void linha(ServerLevel l, Vec3 a, Vec3 b, Poder p, int n) {
        for (int i = 0; i <= n; i++) {
            Vec3 m = a.add(b.subtract(a).scale(i / (double) n));
            l.sendParticles(po(p, 1f), m.x, m.y, m.z, 1, 0.03, 0.03, 0.03, 0);
        }
    }

    // ------------------------------------------------------------------ puxao e meteoro

    private static boolean arremessarSeSegurando(ServerPlayer p) {
        Entity e = SEGURANDO.remove(p.getUUID());
        if (e == null || e.isRemoved()) return false;
        Vec3 v = p.getLookAngle().scale(e instanceof PedacoEntity x && x.ehMeteoro() ? 1.7 : 2.0).add(0, 0.12, 0);
        if (e instanceof PedacoEntity b) b.lancar(v);
        else if (e instanceof LivingEntity l) {
            l.setDeltaMovement(v);
            l.hurtMarked = true;
            ARREMESSOS.add(new Arremesso(l, p));
        }
        som(p, SoundEvents.FIRECHARGE_USE, 0.8f, 0.7f);
        return true;
    }

    private static boolean puxao(ServerPlayer p) {
        if (arremessarSeSegurando(p)) return true;
        Mob m = mirarMob(p, 18);
        if (m != null) {
            if (!m.canChangeDimensions()) return aviso(p, "muito_forte");
            m.stopRiding();
            m.getPersistentData().remove(CONGELADO);
            SEGURANDO.put(p.getUUID(), m);
            linha(p.getLevel(), p.getEyePosition().add(0, -0.4, 0), m.getBoundingBox().getCenter(), Poder.PUXAO, 14);
            som(p, SoundEvents.BEACON_ACTIVATE, 0.6f, 1.8f);
            return false; // so recarrega depois de arremessar
        }
        BlockHitResult b = mirarBloco(p, 18);
        if (b.getType() == HitResult.Type.MISS) return aviso(p, "nada_na_mira");
        BlockPos pos = b.getBlockPos();
        if (!podePegar(p.level, pos, p)) return aviso(p, "nao_da");
        BlockState s = p.level.getBlockState(pos);
        p.level.setBlock(pos, p.level.getFluidState(pos).createLegacyBlock(), 3);
        PedacoEntity e = new PedacoEntity(p.level, Vec3.atBottomCenterOf(pos), List.of(new PedacoEntity.Parte(BlockPos.ZERO, s)), p, false);
        e.segurar(e.position()); // ja nasce preso, senao cai antes
        p.level.addFreshEntity(e);
        SEGURANDO.put(p.getUUID(), e);
        linha(p.getLevel(), p.getEyePosition().add(0, -0.4, 0), Vec3.atCenterOf(pos), Poder.PUXAO, 14);
        som(p, SoundEvents.BEACON_ACTIVATE, 0.6f, 1.8f);
        return false;
    }

    private static boolean meteoro(ServerPlayer p) {
        if (arremessarSeSegurando(p)) return true;
        BlockHitResult b = mirarBloco(p, 24);
        if (b.getType() == HitResult.Type.MISS) return aviso(p, "mire_no_chao");
        BlockPos c = b.getBlockPos();
        List<PedacoEntity.Parte> partes = new ArrayList<>();
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-2, -2, -2), c.offset(2, 1, 2))) {
            BlockPos rel = q.subtract(c);
            if (rel.distSqr(BlockPos.ZERO) > 4.3 || !podePegar(p.level, q, p)) continue;
            partes.add(new PedacoEntity.Parte(rel, p.level.getBlockState(q)));
        }
        if (partes.size() < 4) return aviso(p, "nao_da");
        // de cima pra baixo, pra flores e grama nao cairem como item
        partes.sort((x, y) -> y.pos().getY() - x.pos().getY());
        for (PedacoEntity.Parte parte : partes) {
            BlockPos q = c.offset(parte.pos());
            p.level.setBlock(q, p.level.getFluidState(q).createLegacyBlock(), 3);
        }
        PedacoEntity e = new PedacoEntity(p.level, Vec3.atBottomCenterOf(c), partes, p, true);
        e.segurar(e.position()); // ja nasce preso, senao cai antes
        p.level.addFreshEntity(e);
        SEGURANDO.put(p.getUUID(), e);
        p.getLevel().sendParticles(ParticleTypes.EXPLOSION, c.getX() + .5, c.getY() + 1, c.getZ() + .5, 4, 1, 0.3, 1, 0);
        som(p, SoundEvents.DEEPSLATE_BREAK, 2f, 0.4f);
        som(p, SoundEvents.BEACON_ACTIVATE, 0.8f, 0.6f);
        return false;
    }

    private static void atualizarSegurado(ServerPlayer p) {
        Entity e = SEGURANDO.get(p.getUUID());
        if (e == null) return;
        ItemStack luva = LuvaItem.naMao(p);
        Poder atual = luva.isEmpty() ? null : LuvaItem.poder(luva);
        boolean largou = e.isRemoved() || !e.isAlive() || e.level != p.level || e.distanceToSqr(p) > 40 * 40
                || !p.isAlive() || (atual != Poder.PUXAO && atual != Poder.METEORO);
        if (largou) {
            SEGURANDO.remove(p.getUUID());
            if (e instanceof PedacoEntity b && !b.isRemoved()) b.lancar(Vec3.ZERO);
            return;
        }
        boolean grande = e instanceof PedacoEntity b && b.ehMeteoro();
        double dist = grande ? 6.5 : 3.2 + e.getBbWidth();
        Vec3 alvo = p.getEyePosition().add(p.getLookAngle().scale(dist)).add(0, grande ? 1.2 : -e.getBbHeight() / 2, 0);
        if (e instanceof PedacoEntity b) b.segurar(alvo);
        else {
            Vec3 v = alvo.subtract(e.position()).scale(0.4);
            if (v.length() > 2.5) v = v.normalize().scale(2.5);
            e.setDeltaMovement(v);
            e.fallDistance = 0;
            e.hurtMarked = true;
        }
        if (p.tickCount % 2 == 0) {
            Poder cor = grande ? Poder.METEORO : Poder.PUXAO;
            double a = p.tickCount * 0.35, r = e.getBbWidth() * 0.8 + (grande ? 1.8 : 0.3);
            Vec3 c = e.position().add(0, e.getBbHeight() / 2, 0);
            p.getLevel().sendParticles(po(cor, 1f), c.x + Math.cos(a) * r, c.y + Math.sin(a * 0.7) * 0.5, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
            p.getLevel().sendParticles(po(cor, 1f), c.x - Math.cos(a) * r, c.y - Math.sin(a * 0.7) * 0.5, c.z - Math.sin(a) * r, 1, 0, 0, 0, 0);
        }
    }

    // ------------------------------------------------------------------ buraco negro

    private static boolean buraco(ServerPlayer p) {
        BlockHitResult b = mirarBloco(p, 22);
        Vec3 olho = p.getEyePosition();
        double d = Math.max(3, b.getLocation().distanceTo(olho) - 2);
        Vec3 pos = olho.add(p.getLookAngle().scale(d));
        p.level.addFreshEntity(new BuracoNegroEntity(p.level, pos, p));
        som(p, SoundEvents.PORTAL_TRIGGER, 0.7f, 0.6f);
        return true;
    }

    // ------------------------------------------------------------------ congelar

    private static boolean congelar(ServerPlayer p) {
        ServerLevel l = p.getLevel();
        List<Mob> mobs = l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(14), m -> m.isAlive() && m.distanceToSqr(p) < 14 * 14);
        if (mobs.isEmpty()) return aviso(p, "ninguem_perto");
        for (Mob m : mobs) {
            int tempo = m.canChangeDimensions() ? 160 : 60; // chefoes resistem mais
            m.getPersistentData().putLong(CONGELADO, l.getGameTime() + tempo);
            m.setDeltaMovement(Vec3.ZERO);
            m.hurtMarked = true;
            l.sendParticles(ParticleTypes.SNOWFLAKE, m.getX(), m.getY() + m.getBbHeight() / 2, m.getZ(), 16, m.getBbWidth() / 2, m.getBbHeight() / 3, m.getBbWidth() / 2, 0.02);
        }
        for (int r = 2; r <= 14; r += 3) anel(l, p.position().add(0, 0.3, 0), r, Poder.CONGELAR, r * 5);
        som(p, SoundEvents.GLASS_BREAK, 1f, 0.5f);
        som(p, SoundEvents.BELL_RESONATE, 1f, 0.6f);
        return true;
    }

    /** @return true se o mob ainda esta parado no tempo */
    public static boolean estaCongelado(LivingEntity e) {
        if (e.level.isClientSide || !e.getPersistentData().contains(CONGELADO)) return false;
        long falta = e.getPersistentData().getLong(CONGELADO) - e.level.getGameTime();
        if (falta <= 0 || falta > 200 || e.getHealth() <= 0) {
            e.getPersistentData().remove(CONGELADO);
            return false;
        }
        e.setDeltaMovement(Vec3.ZERO);
        if (e.invulnerableTime > 0) e.invulnerableTime--; // continua podendo apanhar
        if (e.hurtTime > 0) e.hurtTime--;
        if (falta % 10 == 0) ((ServerLevel) e.level).sendParticles(ParticleTypes.SNOWFLAKE,
                e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 3, e.getBbWidth() / 2, e.getBbHeight() / 3, e.getBbWidth() / 2, 0);
        return true;
    }

    // ------------------------------------------------------------------ voltar

    private static void fotografar(ServerPlayer p) {
        if (p.tickCount % 5 != 0 || !p.isAlive()) return;
        Deque<Foto> d = PASSADO.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
        d.addLast(new Foto(p.level.dimension(), p.position(), p.getYRot(), p.getXRot(), p.getHealth(), p.getFoodData().getFoodLevel()));
        while (d.size() > 41) d.removeFirst(); // 10 segundos
    }

    private static boolean voltar(ServerPlayer p) {
        Deque<Foto> d = PASSADO.get(p.getUUID());
        if (d == null || d.size() < 8) return aviso(p, "sem_passado");
        Foto f = d.peekFirst();
        ServerLevel destino = p.server.getLevel(f.dim());
        if (destino == null) return aviso(p, "sem_passado");
        for (Foto x : d) {
            if (x.dim() == p.level.dimension())
                p.getLevel().sendParticles(po(Poder.VOLTAR, 1.4f), x.pos().x, x.pos().y + 1, x.pos().z, 4, 0.15, 0.5, 0.15, 0);
        }
        p.stopRiding();
        p.teleportTo(destino, f.pos().x, f.pos().y, f.pos().z, f.yaw(), f.pitch());
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
        p.clearFire();
        p.setHealth(Math.max(p.getHealth(), f.vida()));
        p.getFoodData().setFoodLevel(Math.max(p.getFoodData().getFoodLevel(), f.fome()));
        d.clear();
        anel(p.getLevel(), p.position().add(0, 1, 0), 1.3, Poder.VOLTAR, 36);
        som(p, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1f, 0.6f);
        return true;
    }

    // ------------------------------------------------------------------ salto

    private static boolean salto(ServerPlayer p) {
        BlockHitResult b = mirarBloco(p, 48);
        Vec3 olho = p.getEyePosition(), dir = p.getLookAngle();
        Vec3 fim = b.getLocation();
        List<Vec3> opcoes = new ArrayList<>();
        if (b.getType() != HitResult.Type.MISS) {
            BlockPos lado = b.getBlockPos().relative(b.getDirection());
            for (int i = 0; i < 3; i++) opcoes.add(Vec3.atBottomCenterOf(b.getBlockPos().above(1 + i)));
            opcoes.add(Vec3.atBottomCenterOf(lado));
            opcoes.add(Vec3.atBottomCenterOf(lado.below()));
        }
        double max = fim.distanceTo(olho);
        for (double r = 0.5; r < max - 1; r += 0.5) opcoes.add(olho.add(dir.scale(max - r)).add(0, -p.getEyeHeight(), 0));
        for (Vec3 o : opcoes) {
            if (o.y < p.level.getMinBuildHeight()) continue;
            if (!p.level.noCollision(p, p.getBoundingBox().move(o.subtract(p.position())))) continue;
            Vec3 antes = p.position().add(0, 1, 0);
            linha(p.getLevel(), antes, o.add(0, 1, 0), Poder.SALTO, 30);
            som(p, SoundEvents.ENDERMAN_TELEPORT, 1f, 1.4f);
            p.stopRiding();
            p.teleportTo(o.x, o.y, o.z);
            p.fallDistance = 0;
            anel(p.getLevel(), o.add(0, 0.2, 0), 1, Poder.SALTO, 24);
            som(p, SoundEvents.ENDERMAN_TELEPORT, 1f, 1.4f);
            return true;
        }
        return aviso(p, "sem_espaco");
    }

    // ------------------------------------------------------------------ encolher e crescer

    private static boolean tamanho(ServerPlayer p) {
        Mob m = mirarMob(p, 20);
        if (m == null) return aviso(p, "mire_em_mob");
        if (!m.canChangeDimensions()) return aviso(p, "muito_forte");
        float e = Escala.de(m);
        float nova = e == 1f ? Escala.MINI : e < 1f ? Escala.GIGANTE : 1f;
        Escala.mudar(m, nova);
        linha(p.getLevel(), p.getEyePosition().add(0, -0.4, 0), m.getBoundingBox().getCenter(), Poder.TAMANHO, 14);
        p.getLevel().sendParticles(ParticleTypes.POOF, m.getX(), m.getY() + m.getBbHeight() / 2, m.getZ(), 20, m.getBbWidth() / 2, m.getBbHeight() / 3, m.getBbWidth() / 2, 0.03);
        som(p, SoundEvents.PUFFER_FISH_BLOW_UP, 1f, nova < 1 ? 1.9f : nova > 1 ? 0.5f : 1f);
        return true;
    }

    // ------------------------------------------------------------------ colapso

    private static boolean colapso(ServerPlayer p) {
        ONDAS.add(new Onda(p.getLevel(), p.blockPosition().below(), p));
        som(p, SoundEvents.WITHER_SPAWN, 0.7f, 0.5f);
        som(p, SoundEvents.GENERIC_EXPLODE, 2f, 0.5f);
        for (int r = 1; r <= 3; r++) anel(p.getLevel(), p.position().add(0, 0.15, 0), r, Poder.COLAPSO, r * 14);
        return true;
    }

    private static final int RAIO_COLAPSO = 14, MAX_LANCADOS = 60;

    /** Avanca um anel da onda a cada 2 ticks. @return true quando acabou */
    private static boolean avancar(Onda o) {
        if (o.tick++ % 2 != 0) return false;
        ServerLevel l = o.level;
        int r = o.raio++;
        int passos = r * 7;
        for (int i = 0; i < passos; i++) {
            double a = Math.PI * 2 * i / passos;
            BlockPos coluna = o.centro.offset((int) Math.round(Math.cos(a) * r), 0, (int) Math.round(Math.sin(a) * r));
            BlockPos chao = null;
            for (int y = 4; y >= -5; y--) {
                BlockPos q = coluna.above(y);
                if (!l.getBlockState(q).getCollisionShape(l, q).isEmpty()) { chao = q; break; }
            }
            if (chao == null) continue;
            BlockState s = l.getBlockState(chao);
            if (i % 2 == 0) l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), chao.getX() + .5, chao.getY() + 1.1, chao.getZ() + .5, 4, 0.3, 0.2, 0.3, 0.15);
            if (i % 4 == 0) l.sendParticles(po(Poder.COLAPSO, 2f), chao.getX() + .5, chao.getY() + 1.2, chao.getZ() + .5, 1, 0.2, 0.1, 0.2, 0);
            // alguns blocos sao arrancados e jogados pro alto; depois caem de volta
            if (r > 2 && o.lancados < MAX_LANCADOS && l.random.nextInt(6) == 0
                    && l.getBlockState(chao.above()).isAir() && podePegar(l, chao, o.dono)) {
                o.lancados++;
                l.setBlock(chao, l.getFluidState(chao).createLegacyBlock(), 3);
                PedacoEntity e = new PedacoEntity(l, Vec3.atBottomCenterOf(chao.above()), List.of(new PedacoEntity.Parte(BlockPos.ZERO, s)), o.dono, false);
                e.lancar(new Vec3(Math.cos(a) * 0.12, 0.65 + l.random.nextDouble() * 0.5, Math.sin(a) * 0.12));
                l.addFreshEntity(e);
            }
        }
        Vec3 c = Vec3.atCenterOf(o.centro);
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, new AABB(o.centro).inflate(r + 1, 6, r + 1))) {
            double d = Math.hypot(e.getX() - c.x, e.getZ() - c.z);
            if (e == o.dono || d > r + 1 || o.atingidos.contains(e.getUUID())) continue;
            o.atingidos.add(e.getUUID());
            e.hurt(DamageSource.playerAttack(o.dono), 26f - r);
            if (e.canChangeDimensions()) {
                Vec3 fora = new Vec3(e.getX() - c.x, 0, e.getZ() - c.z).normalize().scale(0.6);
                e.setDeltaMovement(fora.x, 1.25, fora.z);
                e.hurtMarked = true;
            }
        }
        if (r % 3 == 0) l.playSound(null, o.centro, SoundEvents.DEEPSLATE_BREAK, SoundSource.PLAYERS, 3f, 0.5f);
        return o.raio > RAIO_COLAPSO;
    }

    // ------------------------------------------------------------------ relogio

    public static void tickJogador(ServerPlayer p) {
        fotografar(p);
        atualizarSegurado(p);
    }

    public static void tickServidor() {
        ONDAS.removeIf(Poderes::avancar);
        // mobs arremessados: batem no chao, na parede ou em outro mob
        List<Arremesso> fim = new ArrayList<>();
        for (Iterator<Arremesso> it = ARREMESSOS.iterator(); it.hasNext(); ) {
            Arremesso a = it.next();
            a.idade++;
            LivingEntity e = a.alvo;
            if (e.isRemoved() || !e.isAlive() || a.idade > 80) { it.remove(); continue; }
            e.fallDistance = 0;
            if (a.idade < 2) continue;
            LivingEntity outro = noCaminho(e.level, e.position(), e.position().add(e.getDeltaMovement()).add(0, 0.1, 0),
                    0.4 + e.getBbWidth() / 2, x -> x != e && x != a.dono);
            boolean bateu = e.horizontalCollision || (a.idade > 4 && e.isOnGround()) || outro != null;
            if (!bateu) continue;
            it.remove();
            fim.add(a);
            if (outro != null) {
                outro.hurt(DamageSource.playerAttack(a.dono), 9f);
                outro.push(e.getDeltaMovement().x * 0.6, 0.4, e.getDeltaMovement().z * 0.6);
                outro.hurtMarked = true;
            }
        }
        for (Arremesso a : fim) {
            LivingEntity e = a.alvo;
            e.hurt(DamageSource.playerAttack(a.dono), 9f);
            ((ServerLevel) e.level).sendParticles(ParticleTypes.CRIT, e.getX(), e.getY() + 0.5, e.getZ(), 16, 0.4, 0.4, 0.4, 0.2);
            e.level.playSound(null, e.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1f, 0.7f);
        }
    }
}
