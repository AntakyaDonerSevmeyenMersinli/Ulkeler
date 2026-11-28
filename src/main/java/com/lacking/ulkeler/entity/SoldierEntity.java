package com.lacking.ulkeler.entity;

import com.lacking.ulkeler.UlkelerConfig;
import com.lacking.ulkeler.model.Rank;
import com.lacking.ulkeler.tacz.TaczBridge;
import com.lacking.ulkeler.world.UlkelerState;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Bir ulkeye bagli, TACZ silahli asker. */
public class SoldierEntity extends PathfinderMob {
    private String countryId = "";
    private int rankOrdinal = 0;
    private String gunId = "";
    private String soldierName = "";
    private int shots = 0;

    public SoldierEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.ARMOR, 4.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new GunAttackGoal(this));
        this.goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 0.9));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false, this::isEnemy));
    }

    /** Dusman: savastaki ulkenin askeri ya da canavar. Oyuncu sadece ayar aciksa. */
    public boolean isEnemy(LivingEntity e) {
        if (e instanceof SoldierEntity s) {
            return UlkelerState.atWar(countryId, s.countryId);
        }
        if (e instanceof Enemy) return true;
        if (e instanceof Player) return UlkelerConfig.ATTACK_PLAYERS.get();
        return false;
    }

    /** Spawn sonrasi cagrilir: ulke, rutbe, silah ve isim verir. */
    public void init(String countryId, String countryName, Rank rank, String name, BlockPos home, int homeRadius) {
        this.countryId = countryId;
        this.rankOrdinal = rank.ordinal();
        this.soldierName = name;
        this.gunId = UlkelerConfig.GUN_TIER[rank.tier].get();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(rank.health);
        setHealth(rank.health);
        if (home != null) restrictTo(home, homeRadius);
        refreshName(countryName);
        TaczBridge.equip(this, gunId);
    }

    private void refreshName(String countryName) {
        setCustomName(Component.literal("[" + getRank().displayName + "] " + soldierName + " · " + countryName));
        setCustomNameVisible(true);
    }

    public String getCountryId() {
        return countryId;
    }

    public Rank getRank() {
        return Rank.byOrdinal(rankOrdinal);
    }

    public String getGunId() {
        return gunId;
    }

    public int getShots() {
        return shots;
    }

    public void setShots(int s) {
        this.shots = s;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return true;
    }

    @Override
    public boolean isPersistenceRequired() {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Ulke", countryId);
        tag.putInt("Rutbe", rankOrdinal);
        tag.putString("Silah", gunId);
        tag.putString("Isim", soldierName);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        countryId = tag.getString("Ulke");
        rankOrdinal = tag.getInt("Rutbe");
        gunId = tag.getString("Silah");
        soldierName = tag.getString("Isim");
        if (!gunId.isEmpty() && getMainHandItem().isEmpty()) {
            TaczBridge.equip(this, gunId);
        }
    }
}
