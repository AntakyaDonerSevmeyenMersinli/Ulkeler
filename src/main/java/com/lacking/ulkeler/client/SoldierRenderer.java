package com.lacking.ulkeler.client;

import com.lacking.ulkeler.Ulkeler;
import com.lacking.ulkeler.entity.SoldierEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/** Ulkeye gore uniforma: asker, lider ve orgut uyeleri farkli doku kullanir (yuz/sac cesidi UUID'den). */
public class SoldierRenderer extends HumanoidMobRenderer<SoldierEntity, HumanoidModel<SoldierEntity>> {
    private static final ResourceLocation STEVE =
            ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");
    private static final Map<String, ResourceLocation> CACHE = new HashMap<>();

    public SoldierRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f);
    }

    @Override
    public ResourceLocation getTextureLocation(SoldierEntity e) {
        String f = e.getCountryId();
        if (f.isEmpty()) return STEVE;
        int v = Math.floorMod(e.getUUID().hashCode(), 3);
        String key;
        if (f.startsWith("org:")) key = "rebel_" + v;
        else if (e.isLeader()) key = "leader_" + f;
        else key = "soldier_" + f + "_" + v;
        return CACHE.computeIfAbsent(key,
                k -> ResourceLocation.fromNamespaceAndPath(Ulkeler.MODID, "textures/entity/" + k + ".png"));
    }
}
