package com.lacking.ulkeler.entity;

import com.lacking.ulkeler.UlkelerConfig;
import com.lacking.ulkeler.tacz.TaczBridge;
import com.lacking.ulkeler.world.UlkelerState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * Savas davranisi. Duran hedef olmak yerine: ilerle -> ates et -> yana kay -> siper al -> tekrar.
 * Rol: saldirgan askerler hedefi yandan kusatir ve 11 blok yaklasir; destek askerleri 24 blokta kalir.
 * Nisan: TACZ'a asker govdesinin yonu degil, hedefin gogsune hesaplanan aci verilir.
 */
public class CombatGoal extends Goal {
    private enum State { ADVANCE, FIRE, STRAFE, COVER, HIDE, RETREAT }

    private final SoldierEntity mob;
    private State state = State.ADVANCE;
    private int stateTicks = 0;
    private int burstLen = 25;
    private int strafeLen = 30;
    private int hideLen = 40;
    private int strafeSign = 1;
    private int alertCd = 0;
    private int coverCd = 0;
    private int fallbackCd = 0;
    private int shotCd = 0;
    private int burstShots = 0;
    private int retreatCd = 0;
    private int retargetCd = 0;
    private float lastHealth;
    private BlockPos cover;

    public CombatGoal(SoldierEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private boolean assault() {
        if (mob.isLeader() || mob.getRank().tier >= 4) return false;
        return Math.floorMod(mob.getUUID().hashCode(), 3) != 0;
    }

    private int flankSign() {
        return (mob.getUUID().hashCode() & 1) == 0 ? 1 : -1;
    }

    @Override
    public boolean canUse() {
        LivingEntity t = mob.getTarget();
        return t != null && t.isAlive();
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        lastHealth = mob.getHealth();
        alertCd = 0;
        coverCd = 0;
        setState(State.ADVANCE);
        TaczBridge.draw(mob);
        TaczBridge.aim(mob, true);
    }

    @Override
    public void stop() {
        TaczBridge.aim(mob, false);
        mob.getNavigation().stop();
        mob.setZza(0f);
        mob.setXxa(0f);
    }

    private void setState(State s) {
        state = s;
        stateTicks = 0;
        RandomSource r = mob.getRandom();
        if (s == State.FIRE) burstLen = 20 + r.nextInt(25);
        if (s == State.STRAFE) {
            strafeLen = 25 + r.nextInt(20);
            strafeSign = r.nextBoolean() ? 1 : -1;
        }
        if (s == State.HIDE) hideLen = 30 + r.nextInt(30);
    }

    @Override
    public void tick() {
        LivingEntity t = mob.getTarget();
        if (t == null || !t.isAlive()) return;

        double dist = mob.distanceTo(t);
        boolean sees = mob.getSensing().hasLineOfSight(t);
        stateTicks++;
        if (coverCd > 0) coverCd--;
        if (fallbackCd > 0) fallbackCd--;
        if (shotCd > 0) shotCd--;

        if (alertCd-- <= 0) {
            alert(t, 40);
            alertCd = 60;
        }
        if (retreatCd > 0) retreatCd--;
        if (retargetCd-- <= 0) {
            retargetCd = 40;
            retarget(t);
            t = mob.getTarget();
            if (t == null || !t.isAlive()) return;
            dist = mob.distanceTo(t);
            sees = mob.getSensing().hasLineOfSight(t);
        }

        // agir yaralandiysa evine (ussune) cekil ve yardim cagir
        float retreatBelow = mob.isLeader() ? 0.5f : 0.3f;
        if (state != State.RETREAT && retreatCd == 0 && mob.hasRestriction()
                && mob.getHealth() < mob.getMaxHealth() * retreatBelow) {
            retreatCd = 700;
            alert(t, 64);
            setState(State.RETREAT);
        }

        // hasar aldiysa siper dusun
        boolean hurt = mob.getHealth() < lastHealth - 0.5f;
        lastHealth = mob.getHealth();
        if (hurt && state != State.COVER && state != State.HIDE && state != State.RETREAT && coverCd == 0
                && mob.getRandom().nextFloat() < 0.6f && tryCover(t)) {
            return;
        }

        double desired = assault() ? 11.0 : 24.0;
        switch (state) {
            case ADVANCE -> tickAdvance(t, dist, sees, desired);
            case FIRE -> tickFire(t, dist, sees, desired);
            case STRAFE -> tickStrafe(t, dist, sees, desired);
            case COVER -> tickCover(t, dist, sees);
            case HIDE -> tickHide(t, sees);
            case RETREAT -> tickRetreat(t, sees);
        }
    }

    // ------------------------------------------------------------ durumlar

    private void tickAdvance(LivingEntity t, double dist, boolean sees, double desired) {
        if (sees && dist <= desired + 6) {
            setState(State.FIRE);
            return;
        }
        if (stateTicks % 10 == 1) {
            Vec3 dest = assault() ? flankPoint(t, desired) : t.position();
            mob.getNavigation().moveTo(dest.x, dest.y, dest.z, 1.2);
        }
        // yuruyerek bastirma atesi (dusuk isabet)
        if (sees && dist <= 36 && stateTicks % 6 == 0) {
            faceTarget(t);
            fire(t, 2.5f);
        }
        if (stateTicks > 100) setState(State.ADVANCE); // yolu yeniden hesapla
    }

    private void tickFire(LivingEntity t, double dist, boolean sees, double desired) {
        if (!sees) {
            setState(State.ADVANCE);
            return;
        }
        mob.getNavigation().stop();
        mob.setZza(0f);
        mob.setXxa(0f);
        faceTarget(t);
        fire(t, 1.0f);

        if (dist > desired + 14) {
            setState(State.ADVANCE);
        } else if (stateTicks > burstLen) {
            if (coverCd == 0 && mob.getRandom().nextFloat() < 0.4f && tryCover(t)) return;
            setState(State.STRAFE);
        }
    }

    private void tickStrafe(LivingEntity t, double dist, boolean sees, double desired) {
        if (!sees) {
            setState(State.ADVANCE);
            return;
        }
        faceTarget(t);
        float forward = dist > desired + 4 ? 0.7f : (dist < desired - 4 ? -0.7f : 0f);
        mob.getMoveControl().strafe(forward, strafeSign * 0.9f);
        if (stateTicks % 18 == 0 && mob.getRandom().nextFloat() < 0.5f) strafeSign = -strafeSign;
        if (stateTicks % 5 == 0) fire(t, 2.5f);
        if (stateTicks > strafeLen) setState(State.FIRE);
    }

    private void tickCover(LivingEntity t, double dist, boolean sees) {
        if (cover == null) {
            setState(State.HIDE);
            return;
        }
        if (stateTicks % 10 == 1) {
            mob.getNavigation().moveTo(cover.getX() + 0.5, cover.getY(), cover.getZ() + 0.5, 1.35);
        }
        boolean arrived = mob.distanceToSqr(cover.getX() + 0.5, cover.getY(), cover.getZ() + 0.5) < 2.5;
        if (arrived || stateTicks > 60) {
            mob.getNavigation().stop();
            setState(State.HIDE);
        }
    }

    private void tickHide(LivingEntity t, boolean sees) {
        mob.getNavigation().stop();
        mob.setZza(0f);
        mob.setXxa(0f);
        mob.getLookControl().setLookAt(t, 30f, 30f);
        if (stateTicks % 20 == 0) mob.heal(1f);
        // siperden ara ara bir iki atis
        if (sees && stateTicks % 10 == 0) {
            faceTarget(t);
            fire(t, 1.5f);
        }
        if (stateTicks > hideLen) {
            setState(assault() ? State.ADVANCE : State.FIRE);
        }
    }

    private void tickRetreat(LivingEntity t, boolean sees) {
        BlockPos home = mob.hasRestriction() ? mob.getRestrictCenter() : null;
        if (home == null) {
            setState(State.HIDE);
            return;
        }
        if (stateTicks % 10 == 1) {
            mob.getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 1.5);
        }
        if (stateTicks % 20 == 0) mob.heal(1f);
        if (sees && stateTicks % 12 == 0) {
            faceTarget(t);
            fire(t, 3.0f); // geri cekilirken savrulan ates
        }
        boolean arrived = mob.distanceToSqr(home.getX() + 0.5, home.getY(), home.getZ() + 0.5) < 9;
        if (arrived || stateTicks > 160) {
            mob.getNavigation().stop();
            setState(State.HIDE);
        }
    }

    /** Daha yakin bir dusman gorduyse hedef degistir. */
    private void retarget(LivingEntity cur) {
        double bd = mob.distanceToSqr(cur) * 0.5;
        LivingEntity best = null;
        for (LivingEntity e : mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(20),
                x -> x != mob && x.isAlive() && x != cur && mob.isEnemy(x) && mob.getSensing().hasLineOfSight(x))) {
            double d = mob.distanceToSqr(e);
            if (d < bd) {
                bd = d;
                best = e;
            }
        }
        if (best != null) mob.setTarget(best);
    }

    // ------------------------------------------------------------ yardimcilar

    private boolean tryCover(LivingEntity t) {
        BlockPos c = findCover(t);
        coverCd = 100;
        if (c == null) return false;
        cover = c;
        setState(State.COVER);
        return true;
    }

    /** Hedefin goz hizasindan gorunmeyen, yakin, ayakta durulabilir bir nokta bul. */
    private BlockPos findCover(LivingEntity t) {
        Level level = mob.level();
        Vec3 teye = t.getEyePosition();
        BlockPos base = mob.blockPosition();
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        RandomSource r = mob.getRandom();
        for (int i = 0; i < 16; i++) {
            BlockPos p = base.offset(r.nextInt(17) - 8, r.nextInt(5) - 2, r.nextInt(17) - 8);
            if (!level.hasChunkAt(p)) continue;
            BlockPos below = p.below();
            BlockState bs = level.getBlockState(below);
            if (!bs.isFaceSturdy(level, below, Direction.UP)) continue;
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) continue;
            if (!level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) continue;
            if (!level.getFluidState(p).isEmpty()) continue;
            Vec3 head = new Vec3(p.getX() + 0.5, p.getY() + 1.5, p.getZ() + 0.5);
            BlockHitResult hit = level.clip(new ClipContext(teye, head, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, t));
            if (hit.getType() == HitResult.Type.MISS) continue; // gorunuyor, siper degil
            if (p.distToCenterSqr(t.getX(), t.getY(), t.getZ()) < 25) continue; // hedefe cok yakin
            double d = p.distSqr(base);
            if (d < bestD) {
                bestD = d;
                best = p;
            }
        }
        return best;
    }

    /** Hedefin yanindan dolanmak icin nokta. */
    private Vec3 flankPoint(LivingEntity t, double desired) {
        Vec3 tp = t.position();
        Vec3 mp = mob.position();
        double ang = Math.atan2(mp.z - tp.z, mp.x - tp.x) + flankSign() * 0.8;
        double rad = Math.max(desired + 2, 10);
        int x = (int) Math.floor(tp.x + Math.cos(ang) * rad);
        int z = (int) Math.floor(tp.z + Math.sin(ang) * rad);
        Level level = mob.level();
        if (!level.hasChunkAt(new BlockPos(x, 64, z))) return tp;
        BlockPos p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
        return Vec3.atBottomCenterOf(p);
    }

    /** Ayni taraftaki ve dost (muttefik) yakin askerlere hedefi bildir; bos duranlar savasa katilir. */
    private void alert(LivingEntity t, double radius) {
        String faction = mob.getCountryId();
        for (SoldierEntity s : mob.level().getEntitiesOfClass(SoldierEntity.class, mob.getBoundingBox().inflate(radius),
                e -> e != mob && e.isAlive() && e.getTarget() == null
                        && (e.getCountryId().equals(faction) || UlkelerState.friendly(e.getCountryId(), faction))
                        && e.isEnemy(t))) {
            s.provoke(t);
        }
    }

    /** Gorsel olarak (ve yana kaymanin referansi icin) govdeyi hedefe cevir. */
    private void faceTarget(LivingEntity t) {
        Vec3 from = mob.getEyePosition();
        Vec3 to = t.getBoundingBox().getCenter();
        double dx = to.x - from.x, dy = to.y - from.y, dz = to.z - from.z;
        double h = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Math.atan2(dz, dx) * 57.29577951308232) - 90f;
        float pitch = (float) (-(Math.atan2(dy, h) * 57.29577951308232));
        mob.setYRot(yaw);
        mob.setYHeadRot(yaw);
        mob.yBodyRot = yaw;
        mob.setXRot(pitch);
    }

    private void fire(LivingEntity t, float spreadMult) {
        if (shotCd > 0) return;
        float spread = Math.max(1.4f, 3.4f - mob.getRank().tier * 0.35f) * spreadMult
                * (1f + (float) mob.distanceTo(t) / 28f);
        String res = TaczBridge.shootAt(mob, t, spread);
        if (res == null) {
            // TACZ koprusu calismiyor: mod yine de islesin diye basit hasar
            if (fallbackCd == 0) {
                fallbackCd = 20;
                t.hurt(mob.damageSources().mobAttack(mob), 2.0f);
            }
            return;
        }
        if (res.equals("SUCCESS")) {
            mob.setShots(mob.getShots() + 1);
            int gap = UlkelerConfig.FIRE_GAP.get();
            shotCd = gap + mob.getRandom().nextInt(gap + 1);
            // kisa seri atis sonrasi nisan alma / sarjor degistirme boslugu
            if (++burstShots >= 3 + mob.getRandom().nextInt(3)) {
                burstShots = 0;
                shotCd = 35 + mob.getRandom().nextInt(35);
            }
        } else if (res.contains("AMMO") || res.contains("BOLT") || res.contains("NOT_DRAW") || res.contains("NOT_GUN")) {
            // sarjor bitti: yeni silah ver ("sarjor degistir") ve kisa bir an sakla
            TaczBridge.equip(mob, mob.getGunId());
            setState(State.HIDE);
            hideLen = 30;
        }
        // COOL_DOWN / IS_DRAWING / IS_RELOADING: bekle, hicbir sey yapma
    }
}
