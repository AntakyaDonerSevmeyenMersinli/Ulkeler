package com.lacking.ulkeler.entity;

import com.lacking.ulkeler.tacz.TaczBridge;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/** Hedefe yaklas, menzile girince TACZ silahiyla ates et. */
public class GunAttackGoal extends Goal {
    private static final double SHOOT_RANGE = 36.0;
    private static final double KEEP_DISTANCE = 14.0;
    private static final int MAG_SHOTS = 30;

    private final SoldierEntity mob;
    private int cooldown = 0;
    private int seeTime = 0;

    public GunAttackGoal(SoldierEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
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
    public void stop() {
        seeTime = 0;
        mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        LivingEntity target = mob.getTarget();
        if (target == null) return;
        double dist = mob.distanceTo(target);
        boolean sees = mob.getSensing().hasLineOfSight(target);
        seeTime = sees ? seeTime + 1 : 0;

        mob.getLookControl().setLookAt(target, 30f, 30f);

        if (sees && dist <= KEEP_DISTANCE) {
            mob.getNavigation().stop();
        } else if (!sees || dist > SHOOT_RANGE * 0.7) {
            mob.getNavigation().moveTo(target, 1.0);
        }

        if (cooldown > 0) cooldown--;
        if (cooldown > 0 || !sees || dist > SHOOT_RANGE) return;

        // rutbe yukseldikce nisan iyilesir
        float spread = 3.5f - mob.getRank().tier * 0.6f;
        float yawJ = (mob.getRandom().nextFloat() - 0.5f) * 2f * spread;
        float pitchJ = (mob.getRandom().nextFloat() - 0.5f) * 2f * spread;

        String result = TaczBridge.shoot(mob, yawJ, pitchJ);
        if (result == null) {
            fallbackShot(target);
            return;
        }
        if (result.equals("SUCCESS")) {
            mob.setShots(mob.getShots() + 1);
            cooldown = 2;
            if (mob.getShots() % MAG_SHOTS == 0) {
                // sarjor bitti: silahi yenile (kisa bir "sarjor degistirme" beklemesiyle)
                TaczBridge.equip(mob, mob.getGunId());
                cooldown = 40;
            }
        } else {
            // COOL_DOWN, NOT_DRAW, NO_AMMO vs. -> kisa bekle; ammo/draw sorunu icin tekrar silah ver
            cooldown = 3;
            if (result.contains("AMMO") || result.contains("DRAW")) {
                TaczBridge.equip(mob, mob.getGunId());
                cooldown = 20;
            }
        }
    }

    /** TACZ koprusu bozuksa mod yine de calissin diye basit hasar. */
    private void fallbackShot(LivingEntity target) {
        cooldown = 20;
        DamageSource src = mob.damageSources().mobAttack(mob);
        target.hurt(src, 3.0f);
    }
}
