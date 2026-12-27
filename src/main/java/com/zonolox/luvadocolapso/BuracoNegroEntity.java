package com.zonolox.luvadocolapso;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.ArrayList;
import java.util.List;

/** Suga tudo por 5 segundos e explode. */
public class BuracoNegroEntity extends Entity {
    public static final int DURACAO = 100;
    private static final double RAIO = 11;
    private static final int MAX_BLOCOS = 40;

    private Player dono;
    private final List<BlockState> engolidos = new ArrayList<>();

    public BuracoNegroEntity(EntityType<?> tipo, Level level) {
        super(tipo, level);
        this.noPhysics = true;
    }

    public BuracoNegroEntity(Level level, Vec3 pos, Player dono) {
        this(LuvaMod.BURACO.get(), level);
        this.dono = dono;
        setPos(pos.x, pos.y, pos.z);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 centro = position().add(0, 0.75, 0);
        if (level.isClientSide) {
            for (int i = 0; i < 2; i++) {
                double a = random.nextDouble() * Math.PI * 2, d = 3 + random.nextDouble() * 4;
                // a particula PORTAL viaja sozinha ate o ponto de origem
                level.addParticle(ParticleTypes.PORTAL, centro.x, centro.y, centro.z,
                        Math.cos(a) * d, random.nextDouble() * 3 - 1.5, Math.sin(a) * d);
            }
            return;
        }
        ServerLevel sl = (ServerLevel) level;
        for (Entity e : level.getEntities(this, getBoundingBox().inflate(RAIO),
                x -> x != dono && (x instanceof LivingEntity || x instanceof ItemEntity))) {
            if (e instanceof Player p && (p.isCreative() || p.isSpectator())) continue;
            if (e instanceof LivingEntity && !e.canChangeDimensions()) continue; // chefoes resistem
            Vec3 dir = centro.subtract(e.position().add(0, e.getBbHeight() / 2, 0));
            double d = Math.max(0.6, dir.length());
            if (d > RAIO) continue;
            Vec3 puxa = dir.normalize().scale(Math.min(0.35, 0.9 / d));
            // giro em volta do centro, pra parecer um redemoinho
            Vec3 giro = new Vec3(-dir.z, 0, dir.x).normalize().scale(0.09);
            e.setDeltaMovement(e.getDeltaMovement().scale(0.86).add(puxa).add(giro));
            e.fallDistance = 0;
            e.hurtMarked = true;
            if (d < 1.8 && tickCount % 10 == 0 && e instanceof LivingEntity) e.hurt(fonte(), 3f);
        }
        if (tickCount % 2 == 0 && engolidos.size() < MAX_BLOCOS) engolirBloco(sl, centro);
        if (tickCount % 20 == 1) level.playSound(null, blockPosition(), SoundEvents.PORTAL_AMBIENT, SoundSource.PLAYERS, 1.5f, 0.5f);
        if (tickCount >= DURACAO) explodir(centro);
    }

    private DamageSource fonte() { return dono == null ? DamageSource.MAGIC : DamageSource.indirectMagic(this, dono); }

    private void engolirBloco(ServerLevel sl, Vec3 centro) {
        for (int t = 0; t < 12; t++) {
            BlockPos p = blockPosition().offset(random.nextInt(9) - 4, random.nextInt(9) - 4, random.nextInt(9) - 4);
            if (p.distSqr(blockPosition()) > 20 || !Poderes.podePegar(level, p, dono)) continue;
            BlockState s = level.getBlockState(p);
            engolidos.add(s);
            level.setBlock(p, level.getFluidState(p).createLegacyBlock(), 3);
            Vec3 de = Vec3.atCenterOf(p);
            for (int i = 0; i <= 4; i++) {
                Vec3 m = de.add(centro.subtract(de).scale(i / 4.0));
                sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), m.x, m.y, m.z, 3, 0.15, 0.15, 0.15, 0);
            }
            return;
        }
    }

    private void explodir(Vec3 c) {
        if (isRemoved()) return;
        discard();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(6))) {
            if (e == dono) continue;
            e.hurt(fonte(), 14f);
            Vec3 v = e.position().subtract(c).normalize().scale(1.3).add(0, 0.6, 0);
            e.push(v.x, v.y, v.z);
            e.hurtMarked = true;
        }
        level.explode(this, c.x, c.y, c.z, 3f, Explosion.BlockInteraction.NONE);
        ((ServerLevel) level).sendParticles(ParticleTypes.REVERSE_PORTAL, c.x, c.y, c.z, 120, 0.3, 0.3, 0.3, 0.6);
        soltarBlocos();
    }

    private void soltarBlocos() {
        for (BlockState s : engolidos) Block.dropResources(s, level, blockPosition());
        engolidos.clear();
    }

    @Override protected void defineSynchedData() {}

    // se o mundo fechar no meio, ele so termina de explodir quando voltar
    @Override protected void readAdditionalSaveData(CompoundTag t) {
        tickCount = t.getInt("Idade");
        for (int id : t.getIntArray("Engolidos")) engolidos.add(Block.stateById(id));
    }

    @Override protected void addAdditionalSaveData(CompoundTag t) {
        t.putInt("Idade", tickCount);
        t.putIntArray("Engolidos", engolidos.stream().mapToInt(Block::getId).toArray());
    }

    @Override public boolean isAttackable() { return false; }
    @Override public Packet<?> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
}
