package com.zonolox.luvadocolapso;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.ArrayList;
import java.util.List;

/** Um bloco, ou um pedaco inteiro de chao, voando pelo ar. */
public class PedacoEntity extends Entity {
    private static final EntityDataAccessor<CompoundTag> BLOCOS =
            SynchedEntityData.defineId(PedacoEntity.class, EntityDataSerializers.COMPOUND_TAG);

    public record Parte(BlockPos pos, BlockState estado) {}

    private List<Parte> partes;
    private boolean segurado;      // preso na frente do jogador
    private boolean meteoro;       // explode ao bater
    private Entity dono;
    private int vida;
    private int passos;
    private double alvoX, alvoY, alvoZ;

    public PedacoEntity(EntityType<?> tipo, Level level) {
        super(tipo, level);
        this.noPhysics = true;
        this.blocksBuilding = false;
    }

    public PedacoEntity(Level level, Vec3 pos, List<Parte> lista, Entity dono, boolean meteoro) {
        this(LuvaMod.PEDACO.get(), level);
        this.dono = dono;
        this.meteoro = meteoro;
        ListTag l = new ListTag();
        for (Parte p : lista) {
            CompoundTag t = NbtUtils.writeBlockState(p.estado());
            t.putByte("x", (byte) p.pos().getX());
            t.putByte("y", (byte) p.pos().getY());
            t.putByte("z", (byte) p.pos().getZ());
            l.add(t);
        }
        CompoundTag raiz = new CompoundTag();
        raiz.put("b", l);
        this.entityData.set(BLOCOS, raiz);
        this.setPos(pos.x, pos.y, pos.z);
    }

    public List<Parte> partes() {
        if (partes == null) {
            partes = new ArrayList<>();
            ListTag l = this.entityData.get(BLOCOS).getList("b", Tag.TAG_COMPOUND);
            for (int i = 0; i < l.size(); i++) {
                CompoundTag t = l.getCompound(i);
                partes.add(new Parte(new BlockPos(t.getByte("x"), t.getByte("y"), t.getByte("z")), NbtUtils.readBlockState(t)));
            }
        }
        return partes;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> chave) {
        super.onSyncedDataUpdated(chave);
        if (BLOCOS.equals(chave)) partes = null;
    }

    public boolean ehMeteoro() { return meteoro; }

    public void segurar(Vec3 alvo) {
        segurado = true;
        vida = 0;
        Vec3 p = position().add(alvo.subtract(position()).scale(0.35));
        setDeltaMovement(Vec3.ZERO);
        setPos(p.x, p.y, p.z);
    }

    public void lancar(Vec3 velocidade) {
        segurado = false;
        vida = 0;
        setDeltaMovement(velocidade);
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide) {
            if (passos > 0) {
                setPos(getX() + (alvoX - getX()) / passos, getY() + (alvoY - getY()) / passos, getZ() + (alvoZ - getZ()) / passos);
                passos--;
            }
            if (partes().size() > 1 && random.nextInt(2) == 0) {
                BlockState e = partes().get(random.nextInt(partes().size())).estado();
                level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, e),
                        getRandomX(1.6), getY() - 0.8, getRandomZ(1.6), 0, 0, 0);
            }
            return;
        }
        if (++vida > 400 || getY() < level.getMinBuildHeight() - 32) {
            segurado = false;
            pousar(blockPosition());
            return;
        }
        if (segurado) {
            // se o jogador sumiu, a Poderes para de atualizar e "vida" cresce
            if (vida > 5) segurado = false;
            return;
        }
        Vec3 v = getDeltaMovement().add(0, -0.045, 0);
        Vec3 de = position().add(0, 0.45, 0), ate = de.add(v);
        BlockHitResult bloco = level.clip(new ClipContext(de, ate, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        boolean bateu = bloco.getType() != HitResult.Type.MISS;
        if (bateu) ate = bloco.getLocation();
        LivingEntity vitima = Poderes.noCaminho(level, de, ate, meteoro ? 1.2 : 0.5, e -> e != dono);
        setDeltaMovement(v);
        if (vitima != null) {
            impacto(vitima.position().add(0, 0.5, 0), vitima.blockPosition(), v);
        } else if (bateu) {
            Vec3 h = bloco.getLocation();
            impacto(h, bloco.getBlockPos().relative(bloco.getDirection()), v);
        } else {
            setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
            if (meteoro && level instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.FLAME, getX(), getY() + 0.5, getZ(), 6, 0.7, 0.7, 0.7, 0.02);
                sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.5, getZ(), 3, 0.6, 0.6, 0.6, 0.01);
            }
        }
    }

    private void impacto(Vec3 ponto, BlockPos onde, Vec3 v) {
        float forca = (float) v.length();
        float dano = meteoro ? 22f : Mth.clamp(4f + forca * 7f, 4f, 16f);
        double raio = meteoro ? 4 : 1.3;
        DamageSource fonte = DamageSource.thrown(this, dono);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().move(ponto.subtract(position())).inflate(raio))) {
            if (e == dono) continue;
            e.hurt(fonte, dano);
            Vec3 empurra = e.position().subtract(ponto).normalize().scale(meteoro ? 0.9 : 0.4).add(v.x * 0.3, 0.35, v.z * 0.3);
            e.push(empurra.x, empurra.y, empurra.z);
            e.hurtMarked = true;
        }
        if (meteoro) {
            level.explode(this, ponto.x, ponto.y, ponto.z, 3.2f, Explosion.BlockInteraction.DESTROY);
        } else if (level instanceof ServerLevel sl && !partes().isEmpty()) {
            BlockState b = partes().get(0).estado();
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, b), ponto.x, ponto.y, ponto.z, 18, 0.4, 0.4, 0.4, 0.1);
            level.playSound(null, onde, b.getSoundType().getBreakSound(), SoundSource.BLOCKS, 1f, 0.8f);
        }
        pousar(onde);
    }

    /** Os blocos voltam pro mundo; o que nao couber vira item. */
    private void pousar(BlockPos onde) {
        if (isRemoved()) return;
        discard();
        for (Parte p : partes()) {
            if (meteoro && random.nextInt(3) == 0) continue; // parte do meteoro se desfaz
            BlockPos alvo = onde.offset(p.pos());
            boolean posto = false;
            for (int i = 0; i < 3 && !posto; i++, alvo = alvo.above()) {
                if (level.isOutsideBuildHeight(alvo)) break;
                if (level.getBlockState(alvo).getMaterial().isReplaceable() && p.estado().canSurvive(level, alvo)) {
                    posto = level.setBlock(alvo, p.estado(), 3);
                }
            }
            if (!posto && !meteoro) Block.dropResources(p.estado(), level, onde);
        }
        if (meteoro) level.playSound(null, onde, SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 2f, 0.5f);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int n, boolean teleporte) {
        alvoX = x; alvoY = y; alvoZ = z;
        passos = 3;
    }

    @Override
    protected void defineSynchedData() { this.entityData.define(BLOCOS, new CompoundTag()); }

    @Override
    protected void readAdditionalSaveData(CompoundTag t) {
        this.entityData.set(BLOCOS, t.getCompound("Blocos"));
        meteoro = t.getBoolean("Meteoro");
        partes = null;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {
        t.put("Blocos", this.entityData.get(BLOCOS));
        t.putBoolean("Meteoro", meteoro);
    }

    @Override
    public boolean isAttackable() { return false; }

    @Override
    public Packet<?> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
}
