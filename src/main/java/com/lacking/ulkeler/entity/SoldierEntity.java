package com.lacking.ulkeler.entity;

import com.lacking.ulkeler.UlkelerConfig;
import com.lacking.ulkeler.model.Country;
import com.lacking.ulkeler.model.Organization;
import com.lacking.ulkeler.model.Rank;
import com.lacking.ulkeler.model.WorldModel;
import com.lacking.ulkeler.tacz.TaczBridge;
import com.lacking.ulkeler.world.UlkelerState;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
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
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;

/** Bir ulkeye ya da orguta bagli, TACZ silahli asker. Lider de aynı varlik, leader bayragi ile. */
public class SoldierEntity extends PathfinderMob {
    /** Ulke id'si ya da "org:N". Istemciye senkronize (gorunum icin). */
    private static final EntityDataAccessor<String> DATA_FACTION =
            SynchedEntityData.defineId(SoldierEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> DATA_LEADER =
            SynchedEntityData.defineId(SoldierEntity.class, EntityDataSerializers.BOOLEAN);

    private int rankOrdinal = 0;
    private String gunId = "";
    private String soldierName = "";
    private String factionName = "";
    private String titleOverride = "";
    private int nameColor = 0xFFFFFF;
    private int shots = 0;

    public SoldierEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.MOVEMENT_SPEED, 0.29)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.ARMOR, 4.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_FACTION, "");
        builder.define(DATA_LEADER, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new CombatGoal(this));
        this.goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 0.9));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, false, false, this::isEnemy));
    }

    /** Dusman: savastaki ulkenin askeri, orgut/hedef ulke, ya da canavar. Oyuncu sadece ayar aciksa. */
    public boolean isEnemy(LivingEntity e) {
        if (e instanceof SoldierEntity s) {
            return UlkelerState.hostile(getCountryId(), s.getCountryId());
        }
        if (e instanceof Enemy) return true;
        if (e instanceof Player p) return UlkelerConfig.ATTACK_PLAYERS.get() && !p.isCreative() && !p.isSpectator();
        return false;
    }

    // ------------------------------------------------------------ kurulum

    /**
     * Spawn sonrasi cagrilir.
     *
     * @param faction      ulke id'si ya da "org:N"
     * @param titleOverride bos degilse rutbe yerine bu unvan yazilir (lider icin)
     */
    public void init(String faction, String factionName, int nameColor, Rank rank, String name,
                     String titleOverride, BlockPos home, int homeRadius, boolean leader) {
        this.entityData.set(DATA_FACTION, faction);
        this.entityData.set(DATA_LEADER, leader);
        this.factionName = factionName;
        this.nameColor = nameColor;
        this.rankOrdinal = rank.ordinal();
        this.soldierName = name;
        this.titleOverride = titleOverride == null ? "" : titleOverride;
        int tier = leader ? 3 : rank.tier;
        this.gunId = UlkelerConfig.GUN_TIER[tier].get();
        float hp = leader ? 60f : rank.health;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
        setHealth(hp);
        if (home != null) restrictTo(home, homeRadius);
        refreshName();
        TaczBridge.equip(this, gunId);
    }

    private void refreshName() {
        String title = titleOverride.isEmpty() ? getRank().displayName : titleOverride;
        setCustomName(Component.literal("[" + title + "] " + soldierName + " · " + factionName)
                .withStyle(s -> s.withColor(nameColor)));
        setCustomNameVisible(true);
    }

    /** Yumurtadan ya da komutsuz dogan askere en yakin baskentin ulkesini ata. */
    private void lateInit() {
        WorldModel m = UlkelerState.model();
        if (m == null) return;
        Country best = null;
        double bd = Double.MAX_VALUE;
        for (Country c : m.countries.values()) {
            double d = (c.capX - getX()) * (c.capX - getX()) + (c.capZ - getZ()) * (c.capZ - getZ());
            if (d < bd) {
                bd = d;
                best = c;
            }
        }
        if (best == null) return;
        int color = DyeColor.byName(best.colorName, DyeColor.WHITE).getTextColor();
        init(best.id, best.name, color, Rank.ER, WorldModel.randomName(new java.util.Random(getUUID().getLeastSignificantBits())),
                "", null, 0, false);
    }

    // ------------------------------------------------------------ okuma

    public String getCountryId() {
        return this.entityData.get(DATA_FACTION);
    }

    public boolean isLeader() {
        return this.entityData.get(DATA_LEADER);
    }

    public Rank getRank() {
        return Rank.byOrdinal(rankOrdinal);
    }

    public String getGunId() {
        return gunId;
    }

    public String getSoldierName() {
        return soldierName;
    }

    public String factionDisplay() {
        return factionName;
    }

    public int getShots() {
        return shots;
    }

    public void setShots(int s) {
        this.shots = s;
    }

    // ------------------------------------------------------------ davranis

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (getCountryId().isEmpty()) {
            if (tickCount > 5) lateInit();
        } else if (tickCount % 100 == 0) {
            WorldModel m = UlkelerState.model();
            // orgut dagildiysa uyeleri de kaybolsun
            if (m != null && getCountryId().startsWith("org:")) {
                Organization o = m.orgByFaction(getCountryId());
                if (o == null) discard();
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Entity attacker = source.getEntity();
        // dost ateşi: ayni taraf birbirine zarar vermesin
        if (attacker instanceof SoldierEntity s && s != this
                && UlkelerState.friendly(getCountryId(), s.getCountryId())) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!level().isClientSide && isLeader()) {
            WorldModel m = UlkelerState.model();
            if (m != null) {
                Entity k = source.getEntity();
                String by = k == null ? "bilinmeyen" : (k instanceof SoldierEntity ss ? ss.factionDisplay() : k.getName().getString());
                m.leaderKilled(getCountryId(), by);
                UlkelerState.markDirty();
            }
        }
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
        tag.putString("Ulke", getCountryId());
        tag.putBoolean("Lider", isLeader());
        tag.putInt("Rutbe", rankOrdinal);
        tag.putString("Silah", gunId);
        tag.putString("Isim", soldierName);
        tag.putString("Taraf", factionName);
        tag.putString("Unvan", titleOverride);
        tag.putInt("Renk", nameColor);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(DATA_FACTION, tag.getString("Ulke"));
        this.entityData.set(DATA_LEADER, tag.getBoolean("Lider"));
        rankOrdinal = tag.getInt("Rutbe");
        gunId = tag.getString("Silah");
        soldierName = tag.getString("Isim");
        factionName = tag.getString("Taraf");
        titleOverride = tag.getString("Unvan");
        nameColor = tag.contains("Renk") ? tag.getInt("Renk") : 0xFFFFFF;
        if (!gunId.isEmpty() && getMainHandItem().isEmpty()) {
            TaczBridge.equip(this, gunId);
        }
    }
}
