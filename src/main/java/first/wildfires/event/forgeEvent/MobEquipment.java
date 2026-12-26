package first.wildfires.event.forgeEvent;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.logging.LogUtils;
import dev.latvian.mods.kubejs.core.PlayerKJS;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.item.*;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import static net.minecraft.world.entity.EquipmentSlot.*;

@Mod.EventBusSubscriber(modid = "wildfires")
public final class MobEquipment {
    private static final String TICKET = "WildfirePendingSpawnEquipmentV2";
    private static final String MELEE = "WildfireMeleePillager";
    private static final String PILLAGER = "minecraft:pillager";
    private static final String LEGION = "takesapillage:legioner";
    private static final String AIR = "minecraft:air";
    private static final String[] STAGES = {"", "copper_stage", "copper_alloy_stage", "wrought_iron_stage"};
    private static final String[] NAMES = {"无阶段", "铜", "铜合金", "锻铁"};
    private static final String[][] METALS = {{}, {"copper"}, {"bismuth_bronze","bronze","black_bronze"}, {"wrought_iron"}};
    private static final String[] CAPS = {"", "copper", "bronze", "wrought_iron"};
    private static final EquipmentSlot[] SLOTS = {HEAD, CHEST, LEGS, FEET};
    private static final String[] PARTS = {"helmet", "chestplate", "greaves", "boots"};
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();
    private static int manual = -1;
    private static MinecraftServer cachedServer;
    private static int cachedTick, cachedStage;
    private record Hands(String main, String off, int weight) {}
    // Stable order and weights from the former KubeJS table, indexed by stage.
    private static final Map<String,List<List<Hands>>> WEAPONS = Map.of(
        "minecraft:pillager", List.of(List.of(
                new Hands("tfc:stone/axe/igneous_intrusive", "minecraft:air", 4),
                new Hands("tfc:stone/hammer/metamorphic", "minecraft:air", 2),
                new Hands("tfc:stone/javelin/sedimentary", "minecraft:air", 2)),
            List.of(
                new Hands("tfc:metal/javelin/copper", "minecraft:air", 4),
                new Hands("tfc:metal/axe/copper", "minecraft:air", 2),
                new Hands("tfc:metal/sword/copper", "minecraft:air", 2),
                new Hands("kubejs:copper_glaive", "minecraft:air", 2),
                new Hands("kubejs:copper_longsword", "minecraft:air", 2)),
            List.of(
                new Hands("tfc:metal/javelin/bismuth_bronze", "minecraft:air", 4),
                new Hands("tfc:metal/axe/bismuth_bronze", "minecraft:air", 2),
                new Hands("tfc:metal/sword/bismuth_bronze", "minecraft:air", 2),
                new Hands("kubejs:bismuth_bronze_glaive", "minecraft:air", 2),
                new Hands("kubejs:bismuth_bronze_longsword", "minecraft:air", 2),
                new Hands("tfc:metal/javelin/bronze", "minecraft:air", 4),
                new Hands("tfc:metal/axe/bronze", "minecraft:air", 2),
                new Hands("tfc:metal/sword/bronze", "minecraft:air", 2),
                new Hands("kubejs:bronze_glaive", "minecraft:air", 2),
                new Hands("kubejs:bronze_longsword", "minecraft:air", 2),
                new Hands("tfc:metal/javelin/black_bronze", "minecraft:air", 4),
                new Hands("tfc:metal/axe/black_bronze", "minecraft:air", 2),
                new Hands("tfc:metal/sword/black_bronze", "minecraft:air", 2),
                new Hands("kubejs:black_bronze_glaive", "minecraft:air", 2),
                new Hands("kubejs:black_bronze_longsword", "minecraft:air", 2)),
            List.of(
                new Hands("tfc:metal/javelin/wrought_iron", "minecraft:air", 4),
                new Hands("tfc:metal/axe/wrought_iron", "minecraft:air", 2),
                new Hands("tfc:metal/sword/wrought_iron", "minecraft:air", 2),
                new Hands("kubejs:wrought_iron_glaive", "minecraft:air", 2),
                new Hands("kubejs:wrought_iron_longsword", "minecraft:air", 2),
                new Hands("minecraft:crossbow", "minecraft:arrow", 20))),
        "minecraft:vindicator", List.of(List.of(
                new Hands("tfc:stone/axe/igneous_intrusive", "minecraft:air", 4),
                new Hands("tfc:stone/hammer/metamorphic", "minecraft:air", 2),
                new Hands("tfc:stone/javelin/sedimentary", "minecraft:air", 2)),
            List.of(
                new Hands("tfc:metal/axe/copper", "minecraft:air", 8),
                new Hands("tfc:metal/mace/copper", "minecraft:air", 8),
                new Hands("tfc:metal/sword/copper", "tfc:metal/shield/copper", 2),
                new Hands("tfc:metal/axe/copper", "tfc:metal/axe/copper", 1),
                new Hands("kubejs:copper_flanged_mace", "minecraft:air", 2),
                new Hands("kubejs:copper_battleaxe", "minecraft:air", 2),
                new Hands("kubejs:copper_halberd", "minecraft:air", 2),
                new Hands("kubejs:copper_greatsword", "minecraft:air", 2)),
            List.of(
                new Hands("tfc:metal/axe/bismuth_bronze", "minecraft:air", 8),
                new Hands("tfc:metal/mace/bismuth_bronze", "minecraft:air", 8),
                new Hands("tfc:metal/sword/bismuth_bronze", "tfc:metal/shield/bismuth_bronze", 2),
                new Hands("tfc:metal/axe/bismuth_bronze", "tfc:metal/axe/bismuth_bronze", 1),
                new Hands("kubejs:bismuth_bronze_flanged_mace", "minecraft:air", 2),
                new Hands("kubejs:bismuth_bronze_battleaxe", "minecraft:air", 2),
                new Hands("kubejs:bismuth_bronze_halberd", "minecraft:air", 2),
                new Hands("kubejs:bismuth_bronze_greatsword", "minecraft:air", 2),
                new Hands("tfc:metal/axe/bronze", "minecraft:air", 8),
                new Hands("tfc:metal/mace/bronze", "minecraft:air", 8),
                new Hands("tfc:metal/sword/bronze", "tfc:metal/shield/bronze", 2),
                new Hands("tfc:metal/axe/bronze", "tfc:metal/axe/bronze", 1),
                new Hands("kubejs:bronze_flanged_mace", "minecraft:air", 2),
                new Hands("kubejs:bronze_battleaxe", "minecraft:air", 2),
                new Hands("kubejs:bronze_halberd", "minecraft:air", 2),
                new Hands("kubejs:bronze_greatsword", "minecraft:air", 2),
                new Hands("tfc:metal/axe/black_bronze", "minecraft:air", 8),
                new Hands("tfc:metal/mace/black_bronze", "minecraft:air", 8),
                new Hands("tfc:metal/sword/black_bronze", "tfc:metal/shield/black_bronze", 2),
                new Hands("tfc:metal/axe/black_bronze", "tfc:metal/axe/black_bronze", 1),
                new Hands("kubejs:black_bronze_flanged_mace", "minecraft:air", 2),
                new Hands("kubejs:black_bronze_battleaxe", "minecraft:air", 2),
                new Hands("kubejs:black_bronze_halberd", "minecraft:air", 2),
                new Hands("kubejs:black_bronze_greatsword", "minecraft:air", 2)),
            List.of(
                new Hands("tfc:metal/axe/wrought_iron", "minecraft:air", 8),
                new Hands("tfc:metal/mace/wrought_iron", "minecraft:air", 8),
                new Hands("tfc:metal/sword/wrought_iron", "tfc:metal/shield/wrought_iron", 2),
                new Hands("tfc:metal/axe/wrought_iron", "tfc:metal/axe/wrought_iron", 1),
                new Hands("kubejs:wrought_iron_flanged_mace", "minecraft:air", 2),
                new Hands("kubejs:wrought_iron_battleaxe", "minecraft:air", 2),
                new Hands("kubejs:wrought_iron_halberd", "minecraft:air", 2),
                new Hands("kubejs:wrought_iron_greatsword", "minecraft:air", 2))),
        "takesapillage:legioner", List.of(List.of(
                new Hands("tfc:stone/axe/igneous_intrusive", "minecraft:air", 4),
                new Hands("tfc:stone/hammer/metamorphic", "minecraft:air", 2),
                new Hands("tfc:stone/javelin/sedimentary", "minecraft:air", 2)),
            List.of(
                new Hands("tfc:metal/sword/copper", "tfc:metal/shield/copper", 5),
                new Hands("tfc:metal/sword/copper", "minecraft:air", 2),
                new Hands("tfc:metal/javelin/copper", "tfc:metal/shield/copper", 2),
                new Hands("kubejs:copper_pike", "minecraft:air", 3),
                new Hands("kubejs:copper_greatsword", "minecraft:air", 3),
                new Hands("kubejs:copper_saber", "kubejs:copper_saber", 3)),
            List.of(
                new Hands("tfc:metal/sword/bismuth_bronze", "tfc:metal/shield/bismuth_bronze", 5),
                new Hands("tfc:metal/sword/bismuth_bronze", "minecraft:air", 2),
                new Hands("tfc:metal/javelin/bismuth_bronze", "tfc:metal/shield/bismuth_bronze", 2),
                new Hands("kubejs:bismuth_bronze_pike", "minecraft:air", 3),
                new Hands("kubejs:bismuth_bronze_greatsword", "minecraft:air", 3),
                new Hands("kubejs:bismuth_bronze_saber", "kubejs:bismuth_bronze_saber", 3),
                new Hands("tfc:metal/sword/bronze", "tfc:metal/shield/bronze", 5),
                new Hands("tfc:metal/sword/bronze", "minecraft:air", 2),
                new Hands("tfc:metal/javelin/bronze", "tfc:metal/shield/bronze", 2),
                new Hands("kubejs:bronze_pike", "minecraft:air", 3),
                new Hands("kubejs:bronze_greatsword", "minecraft:air", 3),
                new Hands("kubejs:bronze_saber", "kubejs:bronze_saber", 3),
                new Hands("tfc:metal/sword/black_bronze", "tfc:metal/shield/black_bronze", 5),
                new Hands("tfc:metal/sword/black_bronze", "minecraft:air", 2),
                new Hands("tfc:metal/javelin/black_bronze", "tfc:metal/shield/black_bronze", 2),
                new Hands("kubejs:black_bronze_pike", "minecraft:air", 3),
                new Hands("kubejs:black_bronze_greatsword", "minecraft:air", 3),
                new Hands("kubejs:black_bronze_saber", "kubejs:black_bronze_saber", 3)),
            List.of(
                new Hands("tfc:metal/sword/wrought_iron", "tfc:metal/shield/wrought_iron", 5),
                new Hands("tfc:metal/sword/wrought_iron", "minecraft:air", 2),
                new Hands("tfc:metal/javelin/wrought_iron", "tfc:metal/shield/wrought_iron", 2),
                new Hands("kubejs:wrought_iron_pike", "minecraft:air", 3),
                new Hands("kubejs:wrought_iron_greatsword", "minecraft:air", 3),
                new Hands("kubejs:wrought_iron_saber", "kubejs:wrought_iron_saber", 3))));
    private static final Map<String,int[]> ARMOR = Map.of(
        PILLAGER, new int[]{20,8,2}, "minecraft:vindicator", new int[]{20,8,3}, LEGION, new int[]{20,25,5});

    private static int automatic(MinecraftServer server) {
        int best = 0;
        for (var player : server.getPlayerList().getPlayers()) {
            var stages = ((PlayerKJS) player).kjs$getStages();
            for (int i = 3; i > best; i--) {
                if (stages.has(STAGES[i])) { best = i; break; }
            }
            if (best == 3) break;
        }
        return best;
    }

    private static int stage(MinecraftServer server) {
        if (manual >= 0) return manual;
        int tick = server.getTickCount();
        if (cachedServer != server || tick != cachedTick) {
            cachedStage = automatic(server);
            cachedServer = server;
            cachedTick = tick;
        }
        return cachedStage;
    }

    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) {
        manual = -1;
        cachedServer = null;
        WARNED.clear();
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("mobstage").executes(ctx -> {
            int auto = automatic(ctx.getSource().getServer());
            ctx.getSource().sendSystemMessage(Component.literal("怪物装备阶段：" + NAMES[manual < 0 ? auto : manual]
                    + "，在线玩家最高阶段：" + NAMES[auto] + (manual < 0 ? "（自动）" : "（手动）")));
            return 1;
        }).then(Commands.literal("auto").requires(src -> src.hasPermission(2)).executes(ctx -> {
            manual = -1;
            ctx.getSource().sendSystemMessage(Component.literal("怪物装备阶段已恢复自动判定"));
            return 1;
        })).then(Commands.argument("stage", IntegerArgumentType.integer(0,3))
                .requires(src -> src.hasPermission(2)).executes(ctx -> {
            manual = IntegerArgumentType.getInteger(ctx, "stage");
            ctx.getSource().sendSystemMessage(Component.literal("怪物装备阶段已设为：" + NAMES[manual]));
            return 1;
        })));
    }

    private static boolean weapons(String reason) {
        return switch (reason) {
            case "NATURAL", "CHUNK_GENERATION", "PATROL", "EVENT" -> true;
            default -> false;
        };
    }

    private static boolean managed(String reason) {
        return weapons(reason) || switch (reason) {
            case "SPAWNER", "SPAWN_EGG", "STRUCTURE", "DISPENSER" -> true;
            default -> false;
        };
    }

    private static boolean raider(Mob mob, String id) {
        return !id.equals("minecraft:witch") && !id.equals("minecraft:ravager")
                && (mob instanceof AbstractIllager || mob.getType().is(EntityTypeTags.RAIDERS));
    }

    private static void report(String id, String reason, String phase, Throwable failure) {
        if (WARNED.size() < 512 && WARNED.add(id + "/" + phase))
            LogUtils.getLogger().warn("Wildfires equipment skipped: entity={}, spawn={}, operation={}", id, reason, phase, failure);
    }

    @SubscribeEvent
    public static void mark(MobSpawnEvent.FinalizeSpawn event) {
        Mob mob = event.getEntity();
        String reason = event.getSpawnType().name();
        if (!managed(reason)) return;
        String id = mob.getClass().getName();
        try {
            id = String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(mob.getType()));
            if (!reason.equals("EVENT") || raider(mob,id)) mob.getPersistentData().putString(TICKET, reason);
        } catch (RuntimeException | LinkageError failure) {
            report(id, reason, "mark", failure);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void join(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Mob mob)) return;
        String id = mob.getClass().getName(), reason = "reload", phase = "ticket";
        try {
            var data = mob.getPersistentData();
            reason = data.getString(TICKET);
            if (reason.isEmpty() && !(mob instanceof Pillager)) return;
            data.remove(TICKET); // Consume before any external item or stage calls, including ProtoChunk arrivals.
            id = String.valueOf(ForgeRegistries.ENTITY_TYPES.getKey(mob.getType()));
            if (managed(reason)) {
                phase = "classify";
                if (raider(mob,id)) {
                    phase = "raider";
                    equipRaider(mob,id,reason,stage(level.getServer()));
                } else if (!reason.equals("EVENT") && (mob instanceof Enemy || !mob.getType().getCategory().isFriendly())) {
                    phase = "armor";
                    cap(mob,level.getServer(),id,reason);
                }
            }
            phase = "melee";
            if (mob instanceof Pillager pillager && PILLAGER.equals(id) && data.getBoolean(MELEE)
                    && !pillager.isHolding(Items.CROSSBOW)
                    && pillager.goalSelector.getAvailableGoals().stream().noneMatch(goal -> goal.getGoal() instanceof MeleeAttackGoal))
                pillager.goalSelector.addGoal(3,new PillagerMelee(pillager));
        } catch (RuntimeException | LinkageError failure) {
            report(id,reason,phase,failure);
        }
    }

    private static final class PillagerMelee extends MeleeAttackGoal {
        PillagerMelee(Pillager pillager) { super(pillager, 1.0, false); }
        @Override public boolean canUse() { return !mob.isHolding(Items.CROSSBOW) && super.canUse(); }
        @Override public boolean canContinueToUse() { return !mob.isHolding(Items.CROSSBOW) && super.canContinueToUse(); }
    }

    private static Hands pick(List<Hands> pool) {
        int sum = 0;
        for (Hands h : pool) sum += h.weight;
        int roll = ThreadLocalRandom.current().nextInt(sum);
        for (Hands h : pool) if ((roll -= h.weight) < 0) return h;
        throw new IllegalStateException("Invalid weapon weights");
    }

    private static ItemStack item(String id) {
        if (AIR.equals(id)) return ItemStack.EMPTY;
        Item value = ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(id));
        if (value == null || value == Items.AIR) throw new IllegalArgumentException("Missing gear " + id);
        return new ItemStack(value);
    }

    private static ItemStack worn(String id, boolean armor) {
        ItemStack stack = item(id);
        int max = stack.getMaxDamage();
        if (max > 2) {
            double fraction = armor ? ThreadLocalRandom.current().nextDouble(.10,.70)
                    : ThreadLocalRandom.current().nextDouble(.45,.90);
            stack.setDamageValue(max - Math.max(1,(int)(max * fraction)));
        }
        return stack;
    }

    private static void equipRaider(Mob mob, String id, String reason, int stage) {
        // Resolve and validate the whole loadout before mutating slots.
        var plan = new EnumMap<EquipmentSlot,ItemStack>(EquipmentSlot.class);
        if (weapons(reason) && WEAPONS.containsKey(id)) {
            Hands h = pick(WEAPONS.get(id).get(stage));
            plan.put(MAINHAND,worn(h.main,false));
            plan.put(OFFHAND,worn(h.off,false));
        }
        int[] weights = ARMOR.getOrDefault(id,ARMOR.get(PILLAGER));
        var random = ThreadLocalRandom.current();
        int style = stage == 0 ? 0 : random.nextInt(weights[0]+weights[1]+weights[2]);
        boolean full = style >= weights[0]+weights[1];
        String metal = stage == 0 ? "" : METALS[stage][random.nextInt(METALS[stage].length)];
        for (int i=0; i<SLOTS.length; i++) {
            ItemStack old = mob.getItemBySlot(SLOTS[i]);
            if (!old.isEmpty() && !(old.getItem() instanceof ArmorItem)) continue;
            String gear = AIR;
            if (full || (i<2 && style >= weights[0])) {
                gear = "tfc:metal/" + PARTS[i] + "/" + metal;
                if (!full && LEGION.equals(id) && stage == 3)
                    gear = i == 0 ? "wildfires:wrought_iron_guard_square_helmet" : "wildfires:wrought_iron_guard_bucket_chestplate";
            }
            if (!AIR.equals(gear) || !old.isEmpty()) plan.put(SLOTS[i],worn(gear,true));
        }
        // Validate every original slot before writing, including modded hand slots.
        var originals = new EnumMap<EquipmentSlot,ItemStack>(EquipmentSlot.class);
        for (var slot : plan.keySet()) originals.put(slot, mob.getItemBySlot(slot).copy());
        var changed = new ArrayList<EquipmentSlot>();
        try {
            for (var entry : plan.entrySet()) {
                changed.add(entry.getKey());
                mob.setItemSlot(entry.getKey(),entry.getValue());
            }
        } catch (RuntimeException | LinkageError failure) {
            Collections.reverse(changed);
            for (var slot : changed) {
                try {
                    mob.setItemSlot(slot,originals.get(slot));
                } catch (RuntimeException | LinkageError rollback) {
                    if (rollback != failure) failure.addSuppressed(rollback);
                }
            }
            throw failure;
        }
        for (var entry : plan.entrySet()) {
            if (entry.getKey() == MAINHAND && PILLAGER.equals(id))
                mob.getPersistentData().putBoolean(MELEE,!entry.getValue().is(Items.CROSSBOW));
            if (!entry.getValue().isEmpty()) {
                try {
                    mob.setDropChance(entry.getKey(),.01f);
                } catch (RuntimeException | LinkageError failure) {
                    report(id,reason,"drop/" + entry.getKey(),failure);
                }
            }
        }
    }

    private static int tier(String id) {
        String material;
        if (id.startsWith("minecraft:")) material = id.substring(10).split("_",2)[0];
        else if (id.matches("tfc:metal/(helmet|chestplate|greaves|boots)/[^/]+")) material = id.substring(id.lastIndexOf('/')+1);
        else return -1;
        return switch (material) {
            case "leather" -> 0;
            case "golden","copper" -> 1;
            case "chainmail","bronze","bismuth_bronze","black_bronze" -> 2;
            case "iron","wrought_iron" -> 3;
            case "diamond","netherite","steel","black_steel","blue_steel","red_steel" -> 4;
            default -> -1;
        };
    }

    private static boolean stronger(ArmorItem a, ArmorItem b) {
        return a.getDefense() > b.getDefense() || a.getToughness() > b.getToughness()
                || a.getMaterial().getKnockbackResistance() > b.getMaterial().getKnockbackResistance();
    }

    private static void copyDetails(ItemStack from, ItemStack to) {
        var tag = from.getTag();
        if (tag == null) return;
        var enchants = tag.getList("Enchantments",10);
        var compatible = new ListTag();
        for (int i=0; i<enchants.size(); i++) {
            var entry = enchants.getCompound(i);
            var key = ResourceLocation.tryParse(entry.getString("id"));
            if (key == null) continue;
            var enchant = ForgeRegistries.ENCHANTMENTS.getValue(key);
            if (enchant != null && enchant.canEnchant(to)) compatible.add(entry.copy());
        }
        if (!compatible.isEmpty()) to.getOrCreateTag().put("Enchantments",compatible);
        var display = tag.getCompound("display");
        if (display.contains("Name",8)) to.getOrCreateTagElement("display").putString("Name",display.getString("Name"));
    }

    private static void cap(Mob mob, MinecraftServer server, String id, String reason) {
        int stage = -1;
        for (int i=0; i<SLOTS.length; i++) {
            EquipmentSlot slot = SLOTS[i];
            String gear = "unknown";
            try {
                ItemStack current = mob.getItemBySlot(slot);
                if (!(current.getItem() instanceof ArmorItem armor)) continue;
                gear = String.valueOf(ForgeRegistries.ITEMS.getKey(armor));
                if (stage < 0) stage = stage(server);
                String limit = stage == 0 ? "minecraft:leather_" + (i == 2 ? "leggings" : PARTS[i])
                        : "tfc:metal/" + PARTS[i] + "/" + CAPS[stage];
                ItemStack replacement = item(limit);
                if (!(replacement.getItem() instanceof ArmorItem ceiling)) continue;
                int tier = tier(gear);
                if (tier < 0 ? !stronger(armor,ceiling) : tier <= stage) continue;
                if (stage == 0 || stronger(ceiling,armor)) {
                    mob.setItemSlot(slot,ItemStack.EMPTY);
                } else {
                    int max = replacement.getMaxDamage();
                    if (max > 0 && current.getMaxDamage() > 0)
                        replacement.setDamageValue(Math.min(max-1,(int)((double)current.getDamageValue()/current.getMaxDamage()*max)));
                    copyDetails(current,replacement);
                    mob.setItemSlot(slot,replacement);
                }
            } catch (RuntimeException | LinkageError failure) {
                report(id,reason,slot + "/" + gear,failure);
            }
        }
    }
}
