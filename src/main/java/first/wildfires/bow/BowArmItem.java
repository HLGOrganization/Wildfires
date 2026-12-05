package first.wildfires.bow;

import first.wildfires.Wildfires;
import com.mojang.logging.LogUtils;
import net.dries007.tfc.common.blockentities.BarrelBlockEntity;
import net.dries007.tfc.common.capabilities.heat.HeatHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fml.util.thread.EffectiveSide;
import net.minecraftforge.items.IItemHandlerModifiable;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 弓臂（全程一个物品，用 NBT 阶段区分）。
 *
 * <p>整条链见 {@link BowArmStages}。
 *
 * <h2>本阶段（第 1 期）已实现</h2>
 *
 * <ul>
 *   <li>合成出来是 {@link BowArmStages.Stage#RAW}</li>
 *   <li><b>浸水</b>：三种方式都行 ——
 *     <ol>
 *       <li>手持右键点水（水源方块或水桶？这里只认水方块）</li>
 *       <li>把弓臂物品丢进水里（掉落物泡在水里）</li>
 *       <li>丢进装满水的大桶（TFC 的大桶 / 炼药锅一类）</li>
 *     </ol>
 *   </li>
 * </ul>
 *
 * <h2>浸水为什么重要</h2>
 *
 * <p>老大定的：泡过水木头软化才能压弯；没泡水也能压，但小游戏条变成
 * <b>红 85% / 黄 10% / 绿 5%</b>（标准是 70/20/10），几乎不可能压好。
 *
 * <h2>★ 客户端必须返回 PASS</h2>
 *
 * <p>2026-11-05 在 {@code ElectricStoveUpgradeItem} 上踩过：客户端返回 SUCCESS 时，
 * Minecraft 认为这次交互客户端处理完了，<b>不会再把右键发给服务端</b>，
 * 结果服务端逻辑从来没跑过。这里一律让客户端返回 PASS。
 */
public class BowArmItem extends Item {

    private static final org.slf4j.Logger LOGGER = LogUtils.getLogger();

    public BowArmItem(Properties properties) {
        super(properties);
    }

    // ────────────────────────────────────────────────────────────────
    //  NBT 读写
    // ────────────────────────────────────────────────────────────────

    public static BowArmStages.Stage getStage(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(BowArmStages.KEY_STAGE)) {
            return BowArmStages.Stage.RAW;
        }
        try {
            return BowArmStages.Stage.valueOf(tag.getString(BowArmStages.KEY_STAGE));
        } catch (IllegalArgumentException e) {
            return BowArmStages.Stage.RAW;
        }
    }

    public static void setStage(ItemStack stack, BowArmStages.Stage stage) {
        stack.getOrCreateTag().putString(BowArmStages.KEY_STAGE, stage.name());
    }

    /** 读压弯等级 0~9（2026-11-18 新体系）。没压弯过就是 0。 */
    public static int getBendLevel(ItemStack stack) {
        var tag = stack.getTag();
        if (tag == null) {
            return 0;
        }
        if (tag.contains(BowArmStages.KEY_BEND_LEVEL)) {
            return BowStats.clampLevel(tag.getInt(BowArmStages.KEY_BEND_LEVEL));
        }
        return 0;
    }

    /** 这个弓臂烤焦过没有。 */
    public static boolean isOverburned(ItemStack stack) {
        var tag = stack.getTag();
        return tag != null && tag.getBoolean(BowArmStages.KEY_OVERBURNED);
    }

    /** 这个弓臂浸过油没有。 */
    public static boolean isOiled(ItemStack stack) {
        var tag = stack.getTag();
        return getStage(stack) == BowArmStages.Stage.OILED
            || (tag != null && tag.getBoolean(BowArmStages.KEY_OILED));
    }

    public static boolean isSoaked(ItemStack stack) {
        var tag = stack.getTag();
        return getStage(stack) == BowArmStages.Stage.SOAKED
            || (tag != null && tag.getBoolean(BowArmStages.KEY_SOAKED));
    }

    public static boolean isBurning(ItemStack stack) {
        var tag = stack.getTag();
        return tag != null && tag.getBoolean(BowArmStages.KEY_BURNING);
    }

    public static boolean isBent(ItemStack stack) {
        return getStage(stack) == BowArmStages.Stage.BENT || getBends(stack) >= BowArmStages.REQUIRED_BENDS
            || getBendLevel(stack) > 0;
    }

    public static boolean canBend(ItemStack stack) {
        return getStage(stack) != BowArmStages.Stage.DRIED && !isBent(stack) && !isBurning(stack);
    }

    public static boolean canOil(ItemStack stack) {
        return getStage(stack) != BowArmStages.Stage.DRIED && !isOiled(stack) && !isBurning(stack);
    }

    public static boolean oil(ItemStack stack) {
        if (!canOil(stack)) {
            return false;
        }
        var tag = stack.getOrCreateTag();
        if (isSoaked(stack)) {
            tag.putBoolean(BowArmStages.KEY_SOAKED, true);
        }
        tag.putBoolean(BowArmStages.KEY_OILED, true);
        setStage(stack, BowArmStages.Stage.OILED);
        return true;
    }


    // ────────────────────────────────────────────────────────────────
    //  温度（2026-11-17 改：用 TFC 的系统，不再自己造）
    // ────────────────────────────────────────────────────────────────

    /**
     * 读弓臂温度 —— <b>直接走 TFC</b>。
     *
     * <h2>★ 为什么改成用 TFC</h2>
     *
     * <p>本鲸第一版自己写了个 {@code BowTemp} 字段，理由是想控制「20 度/秒下降、700 度烤焦」
     * 这几个数。老大 2026-11-17 指出：<b>直接用群峦的温度就行，热容 0.7</b>。
     *
     * <p>好处是立刻能吃到 TFC «整套» 已有机制：
     * <ul>
     *   <li>篝火/木炭炉/锻造炉对物品的加热速率</li>
     *   <li>物品离火后的自然冷却</li>
     *   <li>Jade / 高级提示框里显示的温度条</li>
     *   <li>热容决定升降温快慢（0.7 比木棍的 2.5 升得更快）</li>
     * </ul>
     *
     * <p>注册方式是数据文件 {@code data/woodencog/tfc/item_heats/bow_arm.json}，
     * 不是代码 —— TFC 用 {@code HeatCapability.MANAGER} 在数据包加载时读它。
     */
    public static double getTemperature(ItemStack stack) {
        return net.dries007.tfc.common.capabilities.heat.HeatCapability.getTemperature(stack);
    }

    /** 写弓臂温度（同样走 TFC）。 */
    public static void setTemperature(ItemStack stack, double celsius) {
        net.dries007.tfc.common.capabilities.heat.HeatCapability.setTemperature(
            stack, (float) Math.max(0.0D, celsius));
    }

    /** 这个弓臂能不能被 TFC 加热（数据文件加载成功才有）。 */
    public static boolean hasHeat(ItemStack stack) {
        return net.dries007.tfc.common.capabilities.heat.HeatCapability.has(stack);
    }

    public static int getBends(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 : tag.getInt(BowArmStages.KEY_BENDS);
    }


    // ────────────────────────────────────────────────────────────────
    //  浸水
    // ────────────────────────────────────────────────────────────────

    /**
     * 把弓臂变成「已浸水」。
     *
     * @return 是否真的发生了变化（已经是浸水之后的不再变）
     */
    private static boolean canSoak(ItemStack stack) {
        return canBend(stack) && !isSoaked(stack);
    }

    public static boolean soak(ItemStack stack) {
        if (!canSoak(stack)) {
            return false;
        }
        stack.getOrCreateTag().putBoolean(BowArmStages.KEY_SOAKED, true);
        if (!isOiled(stack)) {
            setStage(stack, BowArmStages.Stage.SOAKED);
        }
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide()) {
            var hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
            if (hit.getType() == HitResult.Type.BLOCK) {
                BlockPos pos = hit.getBlockPos();
                if (dip(player, stack, pos, level.getFluidState(pos).getType()).consumesAction()) {
                    return InteractionResultHolder.consume(stack);
                }
            }
        }
        return InteractionResultHolder.pass(stack);
    }

    /** 服务端处理被客户端拦截的弓臂右键：先尝试浸液，否则开始压弯。 */
    public static void handleBendRightClick(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof BowArmItem bowArm)) {
            return;
        }
        HitResult hit = getPlayerPOVHitResult(player.level(), player, ClipContext.Fluid.ANY);
        if (hit instanceof BlockHitResult blockHit) {
            bowArm.handleUseOn(new UseOnContext(player, InteractionHand.MAIN_HAND, blockHit), true);
            return;
        }
        bowArm.startBending(player, stack);
    }

    private static InteractionResult dip(Player player, ItemStack stack, BlockPos pos, Fluid fluid) {
        if (isSoakWater(fluid) && soak(stack)) {
            player.level().playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 0.8F, 1.0F);
            return InteractionResult.SUCCESS;
        }
        if (isOilFluid(fluid) && oil(stack)) {
            player.level().playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 1.0F, 1.0F);
            player.displayClientMessage(Component.translatable("wildfires.bow_arm.oiled").withStyle(ChatFormatting.GOLD), true);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    /**
     * 手持右键点水/油 → 处理浸液；右键方块 → 尝试开始压弯。
     *
     * <p>★ 客户端返回 PASS：必须让服务端收到这次交互。
     */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        return handleUseOn(context, player != null && player.isShiftKeyDown());
    }

    private InteractionResult handleUseOn(UseOnContext context, boolean bendAuthorized) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();

        if (!(player instanceof net.minecraft.server.level.ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }

        var fluid = level.getFluidState(pos).getType();
        var barrelFluid = barrelFluid(level, pos);
        if (isSoakWater(fluid) || isOilFluid(fluid)) {
            return dip(player, stack, pos, fluid);
        }
        if (isSoakWater(barrelFluid) || isOilFluid(barrelFluid)) {
            return dip(player, stack, pos, barrelFluid);
        }
        var fluidHit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
        if (fluidHit.getType() == HitResult.Type.BLOCK && !pos.equals(fluidHit.getBlockPos())) {
            var aimedPos = fluidHit.getBlockPos();
            var aimedFluid = level.getFluidState(aimedPos).getType();
            if (isSoakWater(aimedFluid) || isOilFluid(aimedFluid)) {
                return dip(player, stack, aimedPos, aimedFluid);
            }
        }

        InteractionHand oilHand = context.getHand() == InteractionHand.MAIN_HAND
            ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack heldOil = player.getItemInHand(oilHand);
        if (isOil(heldOil) && oil(stack)) {
            if (!player.getAbilities().instabuild) {
                ItemStack remainder = heldOil.getCraftingRemainingItem();
                heldOil.shrink(1);
                if (heldOil.isEmpty()) {
                    player.setItemInHand(oilHand, remainder);
                } else if (!remainder.isEmpty() && !player.getInventory().add(remainder)) {
                    player.drop(remainder, false);
                }
            }
            level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 1.0F, 1.0F);
            player.displayClientMessage(
                Component.translatable("wildfires.bow_arm.oiled").withStyle(ChatFormatting.GOLD), true);
            return InteractionResult.SUCCESS;
        }

        if (!bendAuthorized) {
            return InteractionResult.PASS;
        }
        return startBending(player, stack);
    }

    private InteractionResult startBending(Player player, ItemStack stack) {
        if (isBurning(stack)) {
            return InteractionResult.PASS;
        }
        if (getStage(stack) == BowArmStages.Stage.DRIED) {
            player.displayClientMessage(
                Component.translatable("wildfires.bow_arm.ready")
                    .withStyle(ChatFormatting.GREEN), true);
            return InteractionResult.SUCCESS;
        }

        if (!canBend(stack)) {
            return InteractionResult.PASS;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        boolean started = BowBendServer.start(serverPlayer, stack);
        return started ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }

    private static boolean isOil(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        var id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null) {
            return false;
        }
        String path = id.getPath();
        return path.contains("olive_oil") || path.contains("seed_oil") || path.contains("tallow");
    }

    private static Fluid barrelFluid(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel ? barrelFluid(barrel) : Fluids.EMPTY;
    }

    private static Fluid barrelFluid(BarrelBlockEntity barrel) {
        var tank = barrel.getCapability(ForgeCapabilities.FLUID_HANDLER).orElse(null);
        return tank != null && tank.getTanks() > 0 ? tank.getFluidInTank(0).getFluid() : Fluids.EMPTY;
    }

    public static void soakBarrelContents(BlockState state, BarrelBlockEntity barrel) {
        if (!state.is(SOAKING_BARRELS)) {
            return;
        }
        var handler = barrel.getCapability(ForgeCapabilities.ITEM_HANDLER).orElse(null);
        int slot = BarrelBlockEntity.SLOT_ITEM;
        if (!(handler instanceof IItemHandlerModifiable items) || slot >= items.getSlots()) {
            return;
        }
        ItemStack arm = items.getStackInSlot(slot);
        if (!isBowArm(arm)) {
            return;
        }

        Fluid fluid = barrelFluid(barrel);
        if (isSoakWater(fluid) && canSoak(arm)) {
            ItemStack soaked = arm.copy();
            soak(soaked);
            items.setStackInSlot(slot, soaked);
            barrel.markForSync();
        } else if (isOilFluid(fluid) && canOil(arm)) {
            ItemStack oiled = arm.copy();
            oil(oiled);
            items.setStackInSlot(slot, oiled);
            barrel.markForSync();
        }
    }

    /**
     * 掉落物泡在水里自动浸水。
     *
     * <p>★ 这个方法由 {@code BowArmEvents} 在 {@code ItemEntity} 每 tick 时调用，
     * 不是 {@link Item} 自带的方法 —— 原版没有「丢进水里」的钩子。
     *
     * <h2>★★ 2026-11-17 修「扔进水里 / 大桶里都泡不上」</h2>
     *
     * <p>原来的判断是：
     * <pre>
     *   entity.isInWater() || level.getBlockState(entity.blockPosition()).getFluidState().is(WATER)
     * </pre>
     *
     * <p>两个都不够：
     * <ol>
     *   <li><b>掉落物会浮在水面</b>，{@code blockPosition()} 取到的是<b>水面之上那一格</b>（空气），
     *       所以 {@code getBlockState(那一格)} 不是水。</li>
     *   <li>{@code isInWater()} 对物品实体在浅水里经常是 false
     *       （它依赖眼睛/碰撞箱的水判定，而物品的判定点很低）。</li>
     *   <li>「装水的大桶」是<b>含水方块</b>（{@code SimpleWaterloggedBlock}）或者本身是液体容器，
     *       掉落物可能只是躺在<b>桶上方</b>，也不在 {@code blockPosition()} 里。</li>
     * </ol>
     *
     * <p>新判断：<b>物品碰撞箱周围 ±1 格内的任何一格</b>只要有水就算泡到了。
     * 这样浮在水面、躺在桶边上、卡在半格水里都能识别。
     */
    public static void tickInWater(ItemEntity entity) {
        ItemStack stack = entity.getItem();
        if (!(stack.getItem() instanceof BowArmItem)) {
            return;
        }
        if (!canSoak(stack)) {
            return;
        }
        Level level = entity.level();
        if (level.isClientSide) {
            return;
        }
        if (!isTouchingWater(entity)) {
            return;
        }
        ItemStack soaked = stack.copy();
        if (!soak(soaked)) {
            return;
        }
        entity.setItem(soaked);
        if (!level.isClientSide) {
            // ★ 调试日志：泡水成功时打一条，方便排查「扔进水里没反应」。
            //   没这条日志 = 水位判定没通过；有日志但物品没变 = NBT 写回有问题。
            LOGGER.debug("[bow] 弓臂泡到水了，stage={}，位置={}",
                getStage(entity.getItem()), entity.blockPosition());
        }
    }

    /**
     * 浸油：和浸水<b>完全一样的方式</b> —— 把弓臂丢进油里就行。
     *
     * <h2>2026-11-18 老大要求</h2>
     *
     * <p>原话：「浸油可以和浸水一样放入装有油的大桶里面，或者丢入油中，
     * {@code #create:oil} 这个是油的标签」。
     *
     * <p>所以判定方式和 {@link #tickInWater} 一致：
     * <b>物品周围 3×3×3 范围内有一格是油</b>就算浸到了。
     * 这样「丢进装油的大桶」和「丢进油里」两种情况都能覆盖 ——
     * 大桶里的油要么是流体方块，要么是含油方块，两种都会被 {@code getFluidState} 读到。
     *
     */
    public static void tickInOil(ItemEntity entity) {
        ItemStack stack = entity.getItem();
        if (!(stack.getItem() instanceof BowArmItem)) {
            return;
        }
        if (!canOil(stack)) {
            return;
        }
        Level level = entity.level();
        if (level.isClientSide) {
            return;
        }
        if (!isTouchingOil(entity)) {
            return;
        }
        ItemStack oiled = stack.copy();
        if (!oil(oiled)) {
            return;
        }
        entity.setItem(oiled);
        LOGGER.debug("[bow] 弓臂浸到油了，位置={}", entity.blockPosition());
    }

    /**
     * 物品实体有没有碰到油。
     *
     * <p>和 {@link #isTouchingWater} 同一套判定，只是把「水」换成「油」。
     * 油通过流体标签 {@code #create:oil} 识别（老大给的标签）。
     */
    public static boolean isTouchingOil(ItemEntity entity) {
        Level level = entity.level();
        BlockPos center = entity.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(
                center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            if (isOilFluid(level.getFluidState(p).getType()) || isOilFluid(barrelFluid(level, p))) {
                return true;
            }
        }
        return false;
    }

    private static final TagKey<Block> SOAKING_BARRELS =
        TagKey.create(Registries.BLOCK, Wildfires.rl("bow_arm_soaking_barrels"));
    private static final TagKey<Fluid> SOAKING_WATER =
        TagKey.create(Registries.FLUID, Wildfires.rl("bow_arm_soaking_water"));
    private static final TagKey<Fluid> SOAKING_OIL =
        TagKey.create(Registries.FLUID, Wildfires.rl("bow_arm_soaking_oil"));

    private static boolean isSoakWater(Fluid fluid) {
        return fluid.is(SOAKING_WATER);
    }

    public static boolean isOilFluid(Fluid fluid) {
        return fluid.is(SOAKING_OIL);
    }

    /**
     * 物品实体有没有碰到水。
     *
     * <p>检查范围：自己那一格 + 上下左右前后各 1 格，共 3×3×3 内的所有格子。
     * 只要有一格是水（包括含水的桶）就算。
     */
    public static boolean isTouchingWater(ItemEntity entity) {
        if (entity.isInWater()) {
            return true;
        }
        Level level = entity.level();
        BlockPos center = entity.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(
                center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            if (isSoakWater(level.getFluidState(p).getType())
                || isSoakWater(barrelFluid(level, p))) {
                return true;
            }
        }
        return false;
    }

    /**
     * 烤坏判定：温度太高就陆续打上「烤过头」「烧毁」标记。
     *
     * <h2>2026-11-17 老大给的三档贴图</h2>
     *
     * <ul>
     *   <li>烧过头的弓臂（3 号）—— 还没压弯就烤坏了</li>
     *   <li>烧过头的完成的弓臂（6 号）—— 压弯之后烤坏了</li>
     *   <li>烧毁的弓臂（7 号）—— 再烤就彻底废了</li>
     * </ul>
     *
     * <p>★ 这三个是<b>状态</b>，不是独立物品 —— 所以要在物品上打标记，
     * 模型谓词读标记决定显示哪张图（见 {@link BowArmModels#stageIndexOf}）。
     * 之前这两个标记只读不写，导致 3 号和 6 号图永远出不来。
     *
     * <h2>阈值</h2>
     *
     * <p>直接复用 {@code bow_arm_overburned} 配方里的 700 度：
     * TFC 的加热配方会把这个物品换成别的物品，而这里只是<b>打标记</b>，
     * 两者可能打架，所以标记只在本物品<tfc:heating>配置不生效时才起作用。
     * 实际做法见下：只在没有专属转换配方匹配时打标记。
     */
    public static void tickHeatDamage(ItemEntity entity) {
        ItemStack stack = entity.getItem();
        if (!entity.level().isClientSide() && tickHeatDamageHeld(stack)) {
            entity.setItem(stack.copy());
        }
    }

    /**
     * 手持版本的烤坏判定（物品栈直接改）。
     *
     * @return true = 这次调用改了物品栈（调用方需要处理同步）
     */
    /**
     * 烤坏判定：温度到 700 度就打上「烧过头」的永久印记。
     *
     * <h2>★ 2026-11-17 老大定的规则</h2>
     *
     * <p>原话：「<b>我们只要有一次烧过头就变成烧过头的弓臂</b>」。
     *
     * <p>所以这个标记是<b>一次性、永不清除</b>的：
     * <ul>
     *   <li>打上之后，贴图永久显示对应阶段的「烧过头」版本</li>
     *   <li>没压弯就烧过头 → {@code bow_arm_burning}（烧过头的弓臂）</li>
     *   <li>压弯之后烧过头 → {@code bow_arm_overburned}（烧过头的压弯的弓臂）</li>
     *   <li>哪种图由 {@link BowArmModels#stageIndexOf} 按「压没压弯」决定，不在这里判</li>
     * </ul>
     *
     * <p>冷却到可压弯温度以下后再加热才算下一次过热。
     *
     * @return true = 这次调用改了物品栈
     */
    public static boolean tickHeatDamageHeld(ItemStack stack) {
        return applyHeatState(stack, getTemperature(stack));
    }

    private static boolean applyHeatState(ItemStack stack, double temp) {
        if (isBurning(stack)) {
            return false;
        }
        var tag = stack.getTag();
        boolean latched = tag != null && tag.getBoolean(BowArmStages.KEY_OVERHEAT_LATCHED);
        if (latched && temp < BowArmHeat.OVERHEAT_RESET_TEMPERATURE) {
            tag.remove(BowArmStages.KEY_OVERHEAT_LATCHED);
            return true;
        }
        if (latched || temp < BowArmHeat.BURN_TEMPERATURE) {
            return false;
        }
        stack.getOrCreateTag().putBoolean(BowArmStages.KEY_OVERHEAT_LATCHED, true);
        if (isOverburned(stack)) {
            BowArmStages.markBurning(stack);
        } else {
            BowArmStages.markOverburned(stack);
        }
        return true;
    }

    /** Keeps TFC's normal heat capacity and saved heat tag, and observes actual heating in any device. */
    public static final class ArmHeatHandler extends HeatHandler {
        private final ItemStack stack;

        public ArmHeatHandler(ItemStack stack, HeatHandler base) {
            super(base.getHeatCapacity(), base.getWorkingTemperature(), base.getWeldingTemperature());
            this.stack = stack;
        }

        @Override
        public void setTemperature(float temperature) {
            if (EffectiveSide.get().isServer()) {
                double previous = getTemperature();
                applyHeatState(stack, previous);
                applyHeatState(stack, temperature);
            }
            super.setTemperature(temperature);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        if (getStage(stack) == BowArmStages.Stage.DRIED && !isBurning(stack)) {
            tooltip.add(Component.translatable("wildfires.bow_arm.stage.dried").withStyle(ChatFormatting.GRAY));
        }
    }

    /** 这个物品栈是不是弓臂。 */
    public static boolean isBowArm(ItemStack stack) {
        return stack.getItem() instanceof BowArmItem;
    }
}
