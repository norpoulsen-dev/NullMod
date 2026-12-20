package dev.nullmod;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class NullManager {

    public enum Rank { MEMBER, GENERAL, COMMANDER }

    private static final int MAX_MEMBERS = 150;
    private static final int MAX_GENERALS = 15;
    private static final int MAX_COMMANDERS = 3;

    private static final String OWNER_PREFIX = "nullmod_owner_";
    private static final String RANK_PREFIX = "nullmod_rank_";
    private static final String CHARS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final String LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";

    private static final Random RANDOM = new Random();
    private static final Map<UUID, List<Integer>> PENDING = new ConcurrentHashMap<>();

    private NullManager() {}

    // ---------- network -> server tick ----------

    public static void queue(UUID player, int action) {
        PENDING.computeIfAbsent(player, k -> Collections.synchronizedList(new ArrayList<>())).add(action);
    }

    public static void tick(MinecraftServer server) {
        boolean aiTick = server.getTicks() % 10 == 0;
        for (ServerWorld world : server.getWorlds()) {
            for (ServerPlayerEntity player : new ArrayList<>(world.getPlayers())) {
                List<Integer> actions = PENDING.remove(player.getUuid());
                if (actions != null) {
                    List<Integer> copy;
                    synchronized (actions) { copy = new ArrayList<>(actions); }
                    for (int a : copy) handle(world, player, a);
                }
                if (aiTick) updateArmy(world, player);
            }
        }
    }

    private static void handle(ServerWorld world, ServerPlayerEntity player, int action) {
        switch (action) {
            case NullActionPayload.GET_TOTEM -> {
                player.giveItemStack(new ItemStack(ModItems.TOTEM_OF_NULL));
                msg(player, "You received a Totem of Null.");
            }
            case NullActionPayload.MEMBER_1 -> spawn(world, player, Rank.MEMBER, 1);
            case NullActionPayload.MEMBER_10 -> spawn(world, player, Rank.MEMBER, 10);
            case NullActionPayload.GENERAL -> spawn(world, player, Rank.GENERAL, 1);
            case NullActionPayload.COMMANDER -> spawn(world, player, Rank.COMMANDER, 1);
            case NullActionPayload.CLEAR -> {
                int n = 0;
                for (ZombieEntity z : owned(world, player)) { z.discard(); n++; }
                msg(player, "Removed " + n + " null players.");
            }
            default -> { }
        }
    }

    private static void msg(ServerPlayerEntity p, String s) {
        p.sendMessage(Text.literal(s), false);
    }

    // ---------- helpers ----------

    public static boolean hasTotem(PlayerEntity p) {
        for (int i = 0; i < p.getInventory().size(); i++) {
            if (p.getInventory().getStack(i).isOf(ModItems.TOTEM_OF_NULL)) return true;
        }
        return false;
    }

    private static String ownerTag(UUID id) { return OWNER_PREFIX + id; }

    public static boolean isNull(Entity e) {
        for (String t : e.getCommandTags()) if (t.startsWith(OWNER_PREFIX)) return true;
        return false;
    }

    public static boolean isOwnedBy(Entity e, PlayerEntity owner) {
        return e.getCommandTags().contains(ownerTag(owner.getUuid()));
    }

    private static Rank rankOf(Entity e) {
        for (String t : e.getCommandTags()) {
            if (t.startsWith(RANK_PREFIX)) {
                try { return Rank.valueOf(t.substring(RANK_PREFIX.length())); }
                catch (IllegalArgumentException ignored) { }
            }
        }
        return null;
    }

    private static List<ZombieEntity> owned(ServerWorld world, PlayerEntity owner) {
        String tag = ownerTag(owner.getUuid());
        return world.getEntitiesByClass(ZombieEntity.class,
                owner.getBoundingBox().expand(160),
                z -> z.isAlive() && z.getCommandTags().contains(tag));
    }

    private static int limit(Rank r) {
        return switch (r) {
            case MEMBER -> MAX_MEMBERS;
            case GENERAL -> MAX_GENERALS;
            case COMMANDER -> MAX_COMMANDERS;
        };
    }

    private static String randomString(int len) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < len; i++) sb.append(CHARS.charAt(RANDOM.nextInt(CHARS.length())));
        return sb.toString();
    }

    private static String generateName(Rank rank) {
        return switch (rank) {
            case MEMBER -> randomString(8);
            case GENERAL -> "_" + randomString(6) + "_";
            case COMMANDER -> "____" + LETTERS.charAt(RANDOM.nextInt(LETTERS.length())) + "____";
        };
    }

    // ---------- spawning ----------

    private static void spawn(ServerWorld world, ServerPlayerEntity player, Rank rank, int amount) {
        int have = 0;
        for (ZombieEntity z : owned(world, player)) if (rankOf(z) == rank) have++;
        int toSpawn = Math.max(0, Math.min(limit(rank) - have, amount));
        if (toSpawn == 0) {
            msg(player, "Limit reached for " + rank.name().toLowerCase() + " (max " + limit(rank) + ").");
            return;
        }
        for (int i = 0; i < toSpawn; i++) spawnOne(world, player, rank);
        msg(player, "Spawned " + toSpawn + " " + rank.name().toLowerCase() + "(s).");
    }

    private static ItemStack cursed(ServerWorld world, Item item, RegistryKey<Enchantment> extra) {
        ItemStack stack = new ItemStack(item);
        Registry<Enchantment> reg = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
        RegistryEntry<Enchantment> curse = reg.getOrThrow(Enchantments.VANISHING_CURSE);
        stack.addEnchantment(curse, 1);
        if (extra != null) stack.addEnchantment(reg.getOrThrow(extra), 5);
        return stack;
    }

    private static void spawnOne(ServerWorld world, ServerPlayerEntity owner, Rank rank) {
        ZombieEntity z = EntityType.ZOMBIE.create(world, SpawnReason.COMMAND);
        if (z == null) return;

        double angle = RANDOM.nextDouble() * Math.PI * 2;
        double dist = 2 + RANDOM.nextDouble() * 4;
        z.setPosition(owner.getX() + Math.cos(angle) * dist, owner.getY(), owner.getZ() + Math.sin(angle) * dist);

        z.setBaby(false);
        z.setPersistent();
        z.setCustomName(Text.literal(generateName(rank)));
        z.setCustomNameVisible(true);
        z.addCommandTag(ownerTag(owner.getUuid()));
        z.addCommandTag(RANK_PREFIX + rank.name());

        z.equipStack(EquipmentSlot.CHEST, cursed(world, Items.ELYTRA, null));

        double hp;
        switch (rank) {
            case MEMBER -> {
                hp = 20;
                z.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                z.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                z.equipStack(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
                z.equipStack(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
            }
            case GENERAL -> {
                hp = 60;
                z.equipStack(EquipmentSlot.MAINHAND, RANDOM.nextBoolean()
                        ? cursed(world, Items.MACE, Enchantments.DENSITY)
                        : cursed(world, Items.NETHERITE_SWORD, Enchantments.SHARPNESS));
                z.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
                z.equipStack(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
                z.equipStack(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
            }
            default -> {
                hp = 100;
                z.equipStack(EquipmentSlot.MAINHAND, cursed(world, Items.MACE, Enchantments.DENSITY));
                z.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
                z.equipStack(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
                z.equipStack(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
            }
        }
        EntityAttributeInstance attr = z.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (attr != null) attr.setBaseValue(hp);
        z.setHealth((float) hp);

        world.spawnEntity(z);
    }

    // ---------- AI ----------

    private static LivingEntity findTarget(ServerPlayerEntity p) {
        LivingEntity hit = p.getAttacking();
        if (hit != null && hit.isAlive() && p.age - p.getLastAttackTime() < 100
                && !isNull(hit) && hit != p) {
            return hit;
        }
        LivingEntity attacker = p.getAttacker();
        if (attacker != null && attacker.isAlive() && p.age - p.getLastAttackedTime() < 100
                && !isNull(attacker) && attacker != p) {
            return attacker;
        }
        return null;
    }

    private static void updateArmy(ServerWorld world, ServerPlayerEntity player) {
        List<ZombieEntity> army = owned(world, player);
        if (army.isEmpty()) return;

        boolean totem = hasTotem(player);
        LivingEntity target = totem ? findTarget(player) : null;

        for (ZombieEntity z : army) {
            if (!totem) {
                z.setTarget(player); // no totem: they turn on you
                continue;
            }
            if (target != null) {
                z.setTarget(target);
                continue;
            }
            LivingEntity current = z.getTarget();
            if (current != null && (current == player || isNull(current))) z.setTarget(null);

            double d = z.squaredDistanceTo(player);
            if (d > 40 * 40) {
                z.requestTeleport(player.getX() + RANDOM.nextInt(5) - 2, player.getY(),
                        player.getZ() + RANDOM.nextInt(5) - 2);
            } else if (d > 8 * 8 && z.getTarget() == null) {
                z.getNavigation().startMovingTo(player, 1.2);
            }
        }
    }
}
