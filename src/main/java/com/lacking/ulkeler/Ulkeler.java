package com.lacking.ulkeler;

import com.lacking.ulkeler.client.ClientPayloads;
import com.lacking.ulkeler.entity.SoldierEntity;
import com.lacking.ulkeler.net.ActionPayload;
import com.lacking.ulkeler.net.OpenScreenPayload;
import com.lacking.ulkeler.world.UlkelerCommands;
import com.lacking.ulkeler.world.UlkelerState;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.slf4j.Logger;

@Mod(Ulkeler.MODID)
public class Ulkeler {
    public static final String MODID = "ulkeler";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Ulkeler(IEventBus modBus, ModContainer container) {
        ModBlocks.BLOCKS.register(modBus);
        ModEntities.ENTITIES.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModTabs.TABS.register(modBus);
        modBus.addListener(this::onAttributes);
        modBus.addListener(this::onPayloads);
        container.registerConfig(ModConfig.Type.COMMON, UlkelerConfig.SPEC);

        NeoForge.EVENT_BUS.addListener(this::onServerStarted);
        NeoForge.EVENT_BUS.addListener(this::onServerStopped);
        NeoForge.EVENT_BUS.addListener(this::onServerTick);
        NeoForge.EVENT_BUS.addListener(this::onCommands);
        NeoForge.EVENT_BUS.addListener(this::onLivingDeath);
        NeoForge.EVENT_BUS.addListener(this::onIncomingDamage);
    }

    private void onAttributes(EntityAttributeCreationEvent e) {
        e.put(ModEntities.SOLDIER.get(), SoldierEntity.createAttributes().build());
    }

    private void onPayloads(RegisterPayloadHandlersEvent e) {
        PayloadRegistrar reg = e.registrar("1");
        reg.playToClient(OpenScreenPayload.TYPE, OpenScreenPayload.CODEC, ClientPayloads::handle);
        reg.playToServer(ActionPayload.TYPE, ActionPayload.CODEC, (payload, ctx) ->
                ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) {
                        com.lacking.ulkeler.world.PlayerActions.handle(sp, payload);
                    }
                }));
    }

    private void onServerStarted(ServerStartedEvent e) {
        UlkelerState.load(e.getServer());
    }

    private void onServerStopped(ServerStoppedEvent e) {
        UlkelerState.unload();
    }

    private void onServerTick(ServerTickEvent.Post e) {
        UlkelerState.tick(e.getServer());
    }

    private void onLivingDeath(net.neoforged.neoforge.event.entity.living.LivingDeathEvent e) {
        if (e.getEntity() instanceof net.minecraft.world.entity.monster.Enemy
                && !(e.getEntity() instanceof SoldierEntity)) {
            com.lacking.ulkeler.world.PlayerHooks.onMonsterDeath(e.getSource());
        }
    }

    /** Asker hasarini dengele: asker mermisi/saldirisi carpan ile azaltilir, boss'lara ekstra. */
    private void onIncomingDamage(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent e) {
        net.minecraft.world.entity.Entity src = e.getSource().getEntity();
        if (!(src instanceof SoldierEntity)) return;
        float mult = UlkelerConfig.SOLDIER_DAMAGE.get().floatValue();
        net.minecraft.world.entity.LivingEntity v = e.getEntity();
        if (v.getMaxHealth() >= 150f || v instanceof net.minecraft.world.entity.boss.wither.WitherBoss
                || v instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon) {
            mult *= UlkelerConfig.BOSS_DAMAGE.get().floatValue();
        }
        e.setAmount(e.getAmount() * mult);
    }

    private void onCommands(RegisterCommandsEvent e) {
        UlkelerCommands.register(e.getDispatcher());
    }
}
