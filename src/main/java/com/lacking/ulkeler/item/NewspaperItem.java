package com.lacking.ulkeler.item;

import com.lacking.ulkeler.model.Country;
import com.lacking.ulkeler.model.WorldModel;
import com.lacking.ulkeler.world.UlkelerState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/**
 * Gazete. Sag tikla: ulkenin durumunu ve son haberleri okursun.
 * Bir ulkeye ayarliysa o ulkenin gazetesidir; degilse sana en yakin baskentin gazetesi.
 */
public class NewspaperItem extends Item {
    public static final String TAG = "ulke";

    public NewspaperItem(Properties properties) {
        super(properties);
    }

    public static ItemStack forCountry(Item item, Country c) {
        return forCountry(item, c.id, c.name);
    }

    public static ItemStack forCountry(Item item, String id, String name) {
        ItemStack st = new ItemStack(item);
        CustomData.update(DataComponents.CUSTOM_DATA, st, tag -> tag.putString(TAG, id));
        st.set(DataComponents.CUSTOM_NAME, Component.literal(name + " Gazetesi").withStyle(ChatFormatting.YELLOW));
        return st;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide()) {
            WorldModel m = UlkelerState.model();
            if (m == null) {
                player.sendSystemMessage(Component.literal("Gazete henüz basılmadı."));
            } else {
                String id = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString(TAG);
                if (id.isEmpty() || m.get(id) == null) {
                    id = nearest(m, player.getX(), player.getZ());
                }
                read(player, m, id);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    private static String nearest(WorldModel m, double x, double z) {
        String best = null;
        double bd = Double.MAX_VALUE;
        for (Country c : m.countries.values()) {
            double d = (c.capX - x) * (c.capX - x) + (c.capZ - z) * (c.capZ - z);
            if (d < bd) {
                bd = d;
                best = c.id;
            }
        }
        return best;
    }

    public static void read(Player p, WorldModel m, String id) {
        Country c = m.get(id);
        p.sendSystemMessage(Component.literal("══════ " + c.name + " Gazetesi ══════").withStyle(ChatFormatting.GOLD));
        for (String s : m.describe(id)) p.sendSystemMessage(Component.literal(s).withStyle(ChatFormatting.WHITE));
        p.sendSystemMessage(Component.literal("— Diplomasi —").withStyle(ChatFormatting.AQUA));
        for (String s : m.relationsSummary(id)) p.sendSystemMessage(Component.literal(s).withStyle(ChatFormatting.GRAY));
        p.sendSystemMessage(Component.literal("— Son haberler —").withStyle(ChatFormatting.AQUA));
        var news = m.newsFor(id, 8);
        if (news.isEmpty()) p.sendSystemMessage(Component.literal("Haber yok.").withStyle(ChatFormatting.GRAY));
        for (String s : news) p.sendSystemMessage(Component.literal(s).withStyle(ChatFormatting.YELLOW));
    }
}
