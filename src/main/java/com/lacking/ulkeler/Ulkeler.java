package com.lacking.ulkeler;

import com.lacking.ulkeler.entity.SoldierEntity;
import com.lacking.ulkeler.world.UlkelerCommands;
import com.lacking.ulkeler.world.UlkelerState;
import com.mojang.logging.LogUtils;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@Mod(Ulkeler.MODID)
public class Ulkeler {
    public static final String MODID = "ulkeler";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Ulkeler(IEventBus modBus, ModContainer container) {
        ModEntities.ENTITIES.register(modBus);
        ModItems.ITEMS.register(modBus);
        modBus.addListener(this::onAttributes);
        modBus.addListener(this::onCreativeTab);
        container.registerConfig(ModConfig.Type.COMMON, UlkelerConfig.SPEC);

        NeoForge.EVENT_BUS.addListener(this::onServerStarted);
        NeoForge.EVENT_BUS.addListener(this::onServerStopped);
        NeoForge.EVENT_BUS.addListener(this::onServerTick);
        NeoForge.EVENT_BUS.addListener(this::onCommands);
    }

    private void onAttributes(EntityAttributeCreationEvent e) {
        e.put(ModEntities.SOLDIER.get(), SoldierEntity.createAttributes().build());
    }

    private void onCreativeTab(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            e.accept(ModItems.NEWSPAPER.get());
        }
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

    private void onCommands(RegisterCommandsEvent e) {
        UlkelerCommands.register(e.getDispatcher());
    }
}
