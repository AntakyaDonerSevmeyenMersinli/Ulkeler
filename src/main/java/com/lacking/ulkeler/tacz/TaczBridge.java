package com.lacking.ulkeler.tacz;

import com.lacking.ulkeler.Ulkeler;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * TACZ ile tek temas noktasi. TACZ'in 1.21.1 kaynak koduna erisemedigim icin API'ye
 * derleme zamaninda baglanmiyoruz; her sey yansima (reflection) ile cagriliyor.
 *
 * TACZ API'si tahminimden farkliysa mod CORMEZ: bir kez, hangi metodun bulunamadigini
 * ve TACZ sinifindaki gercek metod imzalarini loga yazar, asker yedek (fallback) hasar moduna gecer.
 * O logu bana gonderirsen bu dosyayi ona gore duzeltirim.
 */
public final class TaczBridge {
    private static final String ITEM_BUILDER = "com.tacz.guns.api.item.builder.GunItemBuilder";
    private static final String OPERATOR = "com.tacz.guns.api.entity.IGunOperator";

    private static boolean broken = false;
    private static final Set<String> loggedResults = new HashSet<>();
    private static final Map<String, Method> cache = new HashMap<>();
    private static Method fromLivingEntity;

    private TaczBridge() {}

    public static boolean isBroken() {
        return broken;
    }

    // ------------------------------------------------------------------ silah ver

    /** Askerin eline TACZ silahi verir. Basarisizsa false. */
    public static boolean equip(Mob mob, String gunId) {
        if (broken) return false;
        try {
            ItemStack stack = buildGun(gunId);
            if (stack == null || stack.isEmpty()) {
                warnOnce("Silah uretilemedi: " + gunId + " (id yanlis olabilir ya da gun pack yuklu degil)");
                return false;
            }
            mob.setItemSlot(EquipmentSlot.MAINHAND, stack);
            mob.setDropChance(EquipmentSlot.MAINHAND, 0f);
            Object op = operator(mob);
            if (op != null) {
                Supplier<ItemStack> sup = () -> stack;
                call(op, "draw", sup);
            }
            return true;
        } catch (java.lang.reflect.InvocationTargetException t) {
            // TACZ metodu bulundu ama icinde hata verdi: buyuk ihtimalle gecersiz silah id'si
            warnOnce("Silah verilirken TACZ hata verdi (" + gunId + "): " + t.getCause());
            return false;
        } catch (Throwable t) {
            fail("equip", t);
            return false;
        }
    }

    private static final Set<String> warned = new HashSet<>();

    private static void warnOnce(String msg) {
        if (warned.add(msg)) Ulkeler.LOGGER.warn("[Ulkeler] {}", msg);
    }

    private static ItemStack buildGun(String gunId) throws Exception {
        Class<?> b = Class.forName(ITEM_BUILDER);
        Object builder = b.getMethod("create").invoke(null);
        call(builder, "setId", ResourceLocation.parse(gunId));
        call(builder, "setAmmoCount", 30);
        call(builder, "setAmmoInBarrel", true);
        trySetFireMode(builder);
        Object res = call(builder, "build");
        return (ItemStack) res;
    }

    /** Ates modu ayarlanmazsa bazi silahlar ates etmeyebilir; AUTO veya SEMI dene. */
    private static void trySetFireMode(Object builder) {
        try {
            Method m = findMethod(builder.getClass(), "setFireMode", 1);
            if (m == null) return;
            Class<?> enumType = m.getParameterTypes()[0];
            if (!enumType.isEnum()) return;
            Object chosen = null;
            for (String name : new String[]{"AUTO", "SEMI"}) {
                for (Object c : enumType.getEnumConstants()) {
                    if (c.toString().equals(name)) {
                        chosen = c;
                        break;
                    }
                }
                if (chosen != null) break;
            }
            if (chosen != null) m.invoke(builder, chosen);
        } catch (Throwable ignored) {
            // zorunlu degil
        }
    }

    // ------------------------------------------------------------------ ates et

    /** @return "SUCCESS" ise ates edildi; yedek moda gecildiyse null. */
    public static String shoot(Mob mob, float yawJitter, float pitchJitter) {
        if (broken) return null;
        try {
            Object op = operator(mob);
            if (op == null) return null;
            final float pitch = mob.getXRot() + pitchJitter;
            final float yaw = mob.getYRot() + yawJitter;
            Supplier<Float> ps = () -> pitch;
            Supplier<Float> ys = () -> yaw;
            Object result = call(op, "shoot", ps, ys);
            String r = String.valueOf(result);
            if (loggedResults.add(r)) {
                Ulkeler.LOGGER.info("[Ulkeler] TACZ shoot() sonucu goruldu: {}", r);
            }
            return r;
        } catch (Throwable t) {
            fail("shoot", t);
            return null;
        }
    }

    private static Object operator(LivingEntity e) throws Exception {
        if (fromLivingEntity == null) {
            Class<?> c = Class.forName(OPERATOR);
            try {
                fromLivingEntity = c.getMethod("fromLivingEntity", LivingEntity.class);
            } catch (NoSuchMethodException ex) {
                for (Method m : c.getMethods()) {
                    if (Modifier.isStatic(m.getModifiers()) && m.getParameterCount() == 1
                            && m.getParameterTypes()[0].isAssignableFrom(LivingEntity.class)
                            && c.isAssignableFrom(m.getReturnType())) {
                        fromLivingEntity = m;
                        break;
                    }
                }
            }
            if (fromLivingEntity == null) {
                fail("IGunOperator'da LivingEntity alan statik metod bulunamadi", null);
                return null;
            }
        }
        return fromLivingEntity.invoke(null, e);
    }

    // ------------------------------------------------------------------ yansima yardimcilari

    private static Object call(Object target, String name, Object... args) throws Exception {
        String key = target.getClass().getName() + "#" + name + "/" + args.length;
        Method m = cache.get(key);
        if (m == null) {
            m = findMethod(target.getClass(), name, args.length, args);
            if (m == null) {
                throw new NoSuchMethodException(name + " (" + args.length + " arguman) bulunamadi. "
                        + describeMethods(target.getClass(), name));
            }
            cache.put(key, m);
        }
        return m.invoke(target, args);
    }

    private static Method findMethod(Class<?> c, String name, int argc, Object... args) {
        for (Method m : c.getMethods()) {
            if (!m.getName().equals(name) || m.getParameterCount() != argc) continue;
            if (args.length == 0 && argc > 0) return m;
            if (compatible(m.getParameterTypes(), args)) return m;
        }
        return null;
    }

    private static boolean compatible(Class<?>[] types, Object[] args) {
        for (int i = 0; i < types.length; i++) {
            Class<?> t = wrap(types[i]);
            if (args[i] != null && !t.isInstance(args[i])) return false;
        }
        return true;
    }

    private static Class<?> wrap(Class<?> t) {
        if (!t.isPrimitive()) return t;
        if (t == int.class) return Integer.class;
        if (t == boolean.class) return Boolean.class;
        if (t == float.class) return Float.class;
        if (t == double.class) return Double.class;
        if (t == long.class) return Long.class;
        return t;
    }

    private static String describeMethods(Class<?> c, String name) {
        StringBuilder sb = new StringBuilder("Sinifta '" + name + "' adli metodlar: ");
        boolean any = false;
        for (Method m : c.getMethods()) {
            if (m.getName().equals(name)) {
                any = true;
                sb.append(m.toGenericString()).append(" ; ");
            }
        }
        return any ? sb.toString() : sb + "(hic yok)";
    }

    private static void fail(String what, Throwable t) {
        if (!broken) {
            broken = true;
            Ulkeler.LOGGER.error("[Ulkeler] TACZ koprusu CALISMIYOR, askerler yedek hasar moduna gecti. Sebep: {}", what, t);
            Ulkeler.LOGGER.error("[Ulkeler] Bu log satirlarini gelistiriciye gonder; TaczBridge.java buna gore duzeltilecek.");
        }
    }
}
