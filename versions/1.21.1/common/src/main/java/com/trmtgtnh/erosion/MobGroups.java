package com.trmtgtnh.erosion;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;

import com.trmtgtnh.util.MobWear;

/**
 * Which of 0.9.228's three groups a mob is in, by this version's own names for them: hostile is every monster -
 * {@code Enemy}, the dragon and the wither both - and every boss whatever it extends, by the loaders' boss tags
 * ({@link #isBoss}); villager is {@code AbstractVillager}, which at this version holds the villager and the
 * wandering trader and nothing else; and passive is every other {@code Mob} - animals, iron and snow golems,
 * water and ambient mobs. A living thing that is not a mob at all, an armour stand, is in none, and only the list
 * can count it. Asked of the class, so a test can ask it of a class without making a world to put the mob in; the
 * Golem of Ways is the engine's to leave out, before its lead or any group is asked.
 */
public final class MobGroups {

    private MobGroups() {}

    /** The group a mob of this class is in, or null for none; the class alone cannot say boss ({@link #isBoss}). */
    public static MobWear.Group groupOf(Class<?> type) {
        return groupOf(type, false);
    }

    /** The group a mob of this class is in, hostile where it is a boss whatever it extends; null for none. */
    public static MobWear.Group groupOf(Class<?> type, boolean boss) {
        if (type == null) return null;
        // A boss is hostile whatever it extends, as 1.7.10's IBossDisplayData makes it - a mob, as there.
        if (boss && Mob.class.isAssignableFrom(type)) return MobWear.Group.HOSTILE;
        // Hostile first: a monster is a monster whatever else it is, so a modded villager that attacks counts as one.
        if (Enemy.class.isAssignableFrom(type)) return MobWear.Group.HOSTILE;
        if (AbstractVillager.class.isAssignableFrom(type)) return MobWear.Group.VILLAGER;
        if (Mob.class.isAssignableFrom(type)) return MobWear.Group.PASSIVE;
        return null;
    }

    /** The group this entity is in, or null for one in none: hostile where its type is a boss ({@link #isBoss}). */
    public static MobWear.Group groupOf(Entity entity) {
        return entity == null ? null : groupOf(entity.getClass(), isBoss(entity.getType()));
    }

    /**
     * Whether a mob of this type is a boss, as 1.7.10's {@code IBossDisplayData} and 1.12.2's
     * {@code isNonBoss} mark one. This game has no boss mark of its own - no vanilla entity type tag names a boss, and
     * {@code canChangeDimensions}, 1.12.2's {@code isNonBoss} under the official names, now takes two levels and
     * no boss answers it, the wither and the dragon keeping out of portals by {@code canUsePortal}, which every
     * sleeping mob and thrown projectile answers too - so it is the loaders' boss tags, which hold the wither and
     * the dragon, where a mod puts its own: NeoForge 21.1's and Forge 52's {@code c:bosses} (NeoForge's naming
     * {@code #forge:bosses} too), Forge 52's {@code forge:bosses} and Fabric's convention tags' {@code c:bosses}.
     * Both are asked on every loader, a tag no data fills being empty.
     * Read off the type's own registry holder, which a server's data binds; a tag not bound yet answers no boss.
     */
    public static boolean isBoss(EntityType<?> type) {
        if (type == null) return false;
        try {
            Holder.Reference<EntityType<?>> holder = type.builtInRegistryHolder();
            return holder.is(Bosses.CONVENTION) || holder.is(Bosses.FORGE);
        } catch (RuntimeException unbound) {
            return false;
        }
    }

    /** The loaders' boss tags, made when first asked, so a test may ask a mob's class before the game is booted. */
    private static final class Bosses {
        static final TagKey<EntityType<?>> CONVENTION =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("c", "bosses"));
        static final TagKey<EntityType<?>> FORGE =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("forge", "bosses"));
    }

    /**
     * Every mob the game has registered, by registry name, sorted without regard to case - what the settings screen's
     * Add mob list offers and what a mobs-list name must answer to. A mob is any kind outside the miscellaneous
     * category, any kind with a spawn egg, and, where a world is given, any other kind that is made as a mob there: the
     * villager and the golems sit in the miscellaneous category beside arrows and boats, and a mod's mob may have no
     * egg. Made only to be asked, never added to the world; a kind that throws as it is made is no mob.
     */
    public static java.util.List<String> registered(net.minecraft.world.level.Level world) {
        java.util.List<String> out = new java.util.ArrayList<String>();
        for (net.minecraft.world.entity.EntityType<?> type : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE) {
            ResourceLocation key = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (key != null && isMob(type, world)) out.add(key.toString());
        }
        java.util.Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    /** Whether a kind is a mob, as {@link #registered} counts one. */
    public static boolean isMob(net.minecraft.world.entity.EntityType<?> type, net.minecraft.world.level.Level world) {
        if (type.getCategory() != net.minecraft.world.entity.MobCategory.MISC) return true;
        if (net.minecraft.world.item.SpawnEggItem.byId(type) != null) return true;
        if (world == null) return false;
        try {
            return type.create(world) instanceof Mob;
        } catch (Throwable hostile) {
            return false;
        }
    }

    /**
     * The name the mobs list knows this entity by: its registry name, exactly the name the list was looked up by before
     * 0.9.228. Null for an entity the registry does not hold, which the list then cannot name and nothing invents a name
     * for - inventing one would quietly hand an unregistered mob somebody else's number.
     */
    public static String nameOf(Entity entity) {
        if (entity == null) return null;
        ResourceLocation named = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        return named == null ? null : named.toString();
    }
}
