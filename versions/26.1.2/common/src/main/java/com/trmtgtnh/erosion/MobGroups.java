package com.trmtgtnh.erosion;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;

import com.trmtgtnh.util.MobWear;

/**
 * Which group a mob is in, and the name the mobs list knows it by (0.9.228): this edition's half of
 * {@link MobWear}, whose rules are plain Java and the same in every edition. Apart from {@link ErosionEngine} so a
 * test can ask it by class, without the engine or a world - the 1.7.10 edition's {@code MobGroups}, with this game's
 * names for the groups.
 */
public final class MobGroups {

    private MobGroups() {}

    /**
     * A mob's group, by its class and, where its type is a boss, hostile whatever it extends ({@link #isBoss}); null for a mover that is no mob - a player, an armour stand.
     */
    public static MobWear.Group groupOf(Entity entity) {
        return entity == null ? null : groupOf(entity.getClass(), isBoss(entity.getType()));
    }

    /**
     * Which group a mob of this class is in, as this game names them:
     * <strong>hostile</strong> - anything the game marks as a monster ({@code Enemy}: zombies, creepers, slimes,
     * ghasts, shulkers, and both bosses, the dragon and the wither, which this game marks as monsters too; a mod's
     * boss that is none is hostile as well, but only its type can say it is a boss - {@link #groupOf(Entity)},
     * {@link #isBoss}); <strong>villager</strong> - a villager or a
     * wandering trader ({@code AbstractVillager}, which holds those two and no other); <strong>passive</strong> -
     * every other mob ({@code Mob}): animals, iron and snow golems, squid, bats, and every modded creature that is
     * none of the above. The hostile test comes first, so a modded villager the game counts as a monster wears as one,
     * as in 1.7.10. Null for a class that is no mob. Asked of the class, which loads it and makes nothing.
     */
    public static MobWear.Group groupOf(Class<?> type) {
        return groupOf(type, false);
    }

    /** {@link #groupOf(Class)}, and hostile for a boss whatever it extends - a mob, as in 1.7.10. */
    public static MobWear.Group groupOf(Class<?> type, boolean boss) {
        if (type == null || !Mob.class.isAssignableFrom(type)) return null;
        if (boss || Enemy.class.isAssignableFrom(type)) return MobWear.Group.HOSTILE;
        if (AbstractVillager.class.isAssignableFrom(type)) return MobWear.Group.VILLAGER;
        return MobWear.Group.PASSIVE;
    }

    /**
     * Whether a mob of this type is a boss, as 1.7.10's {@code IBossDisplayData} and 1.12.2's
     * {@code isNonBoss} mark one. This game has no boss mark of its own - no vanilla entity type tag names a boss, and
     * 1.12.2's {@code isNonBoss}, {@code canChangeDimensions} under the official names, is gone, the wither and the
     * dragon keeping out of portals by {@code canUsePortal}, which every sleeping mob, the creaking and every thrown
     * projectile answers too - so it is the loaders' boss tag: NeoForge, Forge and Fabric's convention tags each ship
     * {@code c:bosses}, the wither and the dragon, where a mod puts its own. Read off the type's own registry holder,
     * which a server's data binds; a tag not bound yet answers no boss (from 1.21.2 asking an unbound holder throws).
     */
    public static boolean isBoss(EntityType<?> type) {
        if (type == null) return false;
        try {
            Holder.Reference<EntityType<?>> holder = type.builtInRegistryHolder();
            return holder.is(Bosses.CONVENTION);
        } catch (RuntimeException unbound) {
            return false;
        }
    }

    /** The loaders' boss tag, made when first asked, so a test may ask a mob's class before the game is booted. */
    private static final class Bosses {
        static final TagKey<EntityType<?>> CONVENTION =
            TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("c", "bosses"));
    }

    /**
     * The name the mobs list knows a mob by: its registry name, as it always was here. The registry answers this; an
     * entity no longer carries its own name. Null is passed through rather than turned into a default, which is what
     * both older editions do with an entity that is not registered - the lookup already knows what to do with it, and
     * inventing a name here would quietly give an unregistered mob somebody else's multiplier.
     */
    public static String nameOf(Entity entity) {
        if (entity == null) return null;
        Identifier named = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        return named == null ? null : named.toString();
    }
}
