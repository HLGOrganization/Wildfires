package first.wildfires.register;

import com.simibubi.create.content.kinetics.simpleRelays.BracketedKineticBlockModel;
import com.simibubi.create.content.kinetics.simpleRelays.CogwheelBlockItem;
import com.simibubi.create.foundation.data.AssetLookup;
import com.simibubi.create.foundation.data.CreateRegistrate;
import com.simibubi.create.foundation.data.SharedProperties;
import com.simibubi.create.api.stress.BlockStressValues;
import com.tterrag.registrate.util.entry.BlockEntry;
import first.wildfires.Wildfires;
import first.wildfires.block.*;
import first.wildfires.kinetic.loom.LoomBlockItem;
import first.wildfires.kinetic.loom.LoomAuxiliaryBlock;
import first.wildfires.kinetic.loom.LoomControlBlock;
import first.wildfires.kinetic.loom.LoomStructureBlock;
import net.dries007.tfc.common.blockentities.CharcoalForgeBlockEntity;
import net.dries007.tfc.common.blockentities.CrucibleBlockEntity;
import net.dries007.tfc.common.blockentities.TFCBlockEntities;
import net.dries007.tfc.common.blocks.ExtendedProperties;
import net.dries007.tfc.common.blocks.devices.CharcoalForgeBlock;
import net.dries007.tfc.common.blocks.devices.CrucibleBlock;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.function.DoubleSupplier;

import static com.simibubi.create.foundation.data.ModelGen.customItemModel;
import static com.simibubi.create.foundation.data.TagGen.axeOrPickaxe;
import static com.simibubi.create.foundation.data.TagGen.pickaxeOnly;
import static net.minecraft.world.level.block.Block.box;

public class BlockRegister {

    private static final CreateRegistrate Registrate = Wildfires.Registrate;

    public static final BlockEntry<LoomControlBlock> LoomControlBlock =
            Registrate.block("loom_control_block", LoomControlBlock::new)
                    .initialProperties(SharedProperties::wooden)
                    .properties(p -> p.mapColor(MapColor.METAL))
                    .transform(pickaxeOnly())
                    .blockstate((c, p) -> p.simpleBlock(c.getEntry(), AssetLookup.partialBaseModel(c, p)))
                    .item(LoomBlockItem::new)
                    .build()
                    .register();

    public static final BlockEntry<LoomStructureBlock> LoomStructureBlock =
            Registrate.block("loom_structure_block", LoomStructureBlock::new)
                    .initialProperties(SharedProperties::wooden)
                    .properties(p -> p.mapColor(MapColor.COLOR_BLACK).noOcclusion())
                    .transform(pickaxeOnly())
                    .register();

    public static final BlockEntry<LoomAuxiliaryBlock> LoomAuxiliaryBlock =
            Registrate.block("loom_auxiliary_block", LoomAuxiliaryBlock::new)
                    .initialProperties(SharedProperties::wooden)
                    .properties(p -> p.mapColor(MapColor.COLOR_BLACK).noOcclusion())
                    .transform(pickaxeOnly())
                    .register();

    /*  { in: "granite", out: "granite" },
      { in: "diorite", out: "diorite" },
      { in: "gabbro", out: "tuff" },
      { in: "rhyolite", out: "dripstone" },
      { in: "basalt", out: "deepslate" },
      { in: "dacite", out: "limestone" }*/
    // Granite（花岗岩）磨石 - 绑定 GraniteMillingWheel 模型
    public static final BlockEntry<CustomMillstoneBlock> StoneMillgranite = Registrate
            .block("granite_millstone",
                    properties -> new CustomMillstoneBlock(PartialModelRegister.GraniteMillingWheel, properties))
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.METAL))
            .transform(pickaxeOnly())
            .onRegister(block -> BlockStressValues.IMPACTS.register(block, () -> 4.0D))
            .blockstate((c, p) -> p.simpleBlock(c.getEntry(), AssetLookup.partialBaseModel(c, p)))
            .item()
            .transform(customItemModel())
            .register();

    // Diorite（闪长岩）磨石 - 绑定 DioriteMillingWheel 模型
    public static final BlockEntry<CustomMillstoneBlock> StoneMilldiorite = Registrate
            .block("diorite_millstone",
                    properties -> new CustomMillstoneBlock(PartialModelRegister.DioriteMillingWheel, properties))
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.METAL))
            .transform(pickaxeOnly())
            .onRegister(block -> BlockStressValues.IMPACTS.register(block, () -> 4.0D))
            .blockstate((c, p) -> p.simpleBlock(c.getEntry(), AssetLookup.partialBaseModel(c, p)))
            .item()
            .transform(customItemModel())
            .register();

    // Gabbro（辉长岩）磨石 - 绑定 GabbroMillingWheel 模型
    public static final BlockEntry<CustomMillstoneBlock> StoneMillgabbro = Registrate
            .block("gabbro_millstone",
                    properties -> new CustomMillstoneBlock(PartialModelRegister.GabbroMillingWheel, properties))
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.METAL))
            .transform(pickaxeOnly())
            .onRegister(block -> BlockStressValues.IMPACTS.register(block, () -> 4.0D))
            .blockstate((c, p) -> p.simpleBlock(c.getEntry(), AssetLookup.partialBaseModel(c, p)))
            .item()
            .transform(customItemModel())
            .register();

    // Rhyolite（流纹岩）磨石 - 绑定 RhyoliteMillingWheel 模型
    public static final BlockEntry<CustomMillstoneBlock> StoneMillrhyolite = Registrate
            .block("rhyolite_millstone",
                    properties -> new CustomMillstoneBlock(PartialModelRegister.RhyoliteMillingWheel, properties))
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.METAL))
            .transform(pickaxeOnly())
            .onRegister(block -> BlockStressValues.IMPACTS.register(block, () -> 4.0D))
            .blockstate((c, p) -> p.simpleBlock(c.getEntry(), AssetLookup.partialBaseModel(c, p)))
            .item()
            .transform(customItemModel())
            .register();

    // Basalt（玄武岩）磨石 - 绑定 BasaltMillingWheel 模型
    public static final BlockEntry<CustomMillstoneBlock> StoneMillbasalt = Registrate
            .block("basalt_millstone",
                    properties -> new CustomMillstoneBlock(PartialModelRegister.BasaltMillingWheel, properties))
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.METAL))
            .transform(pickaxeOnly())
            .onRegister(block -> BlockStressValues.IMPACTS.register(block, () -> 4.0D))
            .blockstate((c, p) -> p.simpleBlock(c.getEntry(), AssetLookup.partialBaseModel(c, p)))
            .item()
            .transform(customItemModel())
            .register();

    // Dacite（英安岩）磨石 - 绑定 DaciteMillingWheel 模型
    public static final BlockEntry<CustomMillstoneBlock> StoneMilldacite = Registrate
            .block("dacite_millstone",
                    properties -> new CustomMillstoneBlock(PartialModelRegister.DaciteMillingWheel, properties))
            .initialProperties(SharedProperties::stone)
            .properties(p -> p.mapColor(MapColor.METAL))
            .transform(pickaxeOnly())
            .onRegister(block -> BlockStressValues.IMPACTS.register(block, () -> 4.0D))
            .blockstate((c, p) -> p.simpleBlock(c.getEntry(), AssetLookup.partialBaseModel(c, p)))
            .item()
            .transform(customItemModel())
            .register();
    // 基础 granite 版本（保留原有正确的 GraniteCrushingWheel 引用）
    public static final BlockEntry<CustomCrushingWheelBlock> StoneCrushingWheelGranite = Registrate
            .block("granite_crushing_wheel",
                    properties -> new CustomCrushingWheelBlock(PartialModelRegister.GraniteCrushingWheel, properties))
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.noOcclusion().mapColor(MapColor.COLOR_BLACK).sound(SoundType.NETHERITE_BLOCK))
            .transform(pickaxeOnly())
            .onRegister(block -> BlockStressValues.IMPACTS.register(block, () -> 8.0D))
            .onRegister(CreateRegistrate.blockModel(() -> BracketedKineticBlockModel::new))
            .item()
            .transform(customItemModel())
            .register();

    // 补充 diorite 对应的破碎轮（修正为 DioriteCrushingWheel）
    public static final BlockEntry<CustomCrushingWheelBlock> StoneCrushingWheelDiorite = Registrate
            .block("diorite_crushing_wheel",
                    properties -> new CustomCrushingWheelBlock(PartialModelRegister.DioriteCrushingWheel, properties))
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.noOcclusion().mapColor(MapColor.COLOR_BLACK).sound(SoundType.NETHERITE_BLOCK))
            .transform(pickaxeOnly())
            .onRegister(block -> BlockStressValues.IMPACTS.register(block, () -> 8.0D))
            .onRegister(CreateRegistrate.blockModel(() -> BracketedKineticBlockModel::new))
            .item()
            .transform(customItemModel())
            .register();

    // 补充 gabbro 对应的破碎轮（修正为 GabbroCrushingWheel）
    public static final BlockEntry<CustomCrushingWheelBlock> StoneCrushingWheelGabbro = Registrate
            .block("gabbro_crushing_wheel",
                    properties -> new CustomCrushingWheelBlock(PartialModelRegister.GabbroCrushingWheel, properties))
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.noOcclusion().mapColor(MapColor.COLOR_BLACK).sound(SoundType.NETHERITE_BLOCK))
            .transform(pickaxeOnly())
            .onRegister(block -> BlockStressValues.IMPACTS.register(block, () -> 8.0D))
            .onRegister(CreateRegistrate.blockModel(() -> BracketedKineticBlockModel::new))
            .item()
            .transform(customItemModel())
            .register();

    // 补充 rhyolite 对应的破碎轮（修正为 RhyoliteCrushingWheel）
    public static final BlockEntry<CustomCrushingWheelBlock> StoneCrushingWheelRhyolite = Registrate
            .block("rhyolite_crushing_wheel",
                    properties -> new CustomCrushingWheelBlock(PartialModelRegister.RhyoliteCrushingWheel, properties))
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.noOcclusion().mapColor(MapColor.COLOR_BLACK).sound(SoundType.NETHERITE_BLOCK))
            .transform(pickaxeOnly())
            .onRegister(block -> BlockStressValues.IMPACTS.register(block, () -> 8.0D))
            .onRegister(CreateRegistrate.blockModel(() -> BracketedKineticBlockModel::new))
            .item()
            .transform(customItemModel())
            .register();

    // 补充 basalt 对应的破碎轮（修正为 BasaltCrushingWheel）
    public static final BlockEntry<CustomCrushingWheelBlock> StoneCrushingWheelBasalt = Registrate
            .block("basalt_crushing_wheel",
                    properties -> new CustomCrushingWheelBlock(PartialModelRegister.BasaltCrushingWheel, properties))
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.noOcclusion().mapColor(MapColor.COLOR_BLACK).sound(SoundType.NETHERITE_BLOCK))
            .transform(pickaxeOnly())
            .onRegister(block -> BlockStressValues.IMPACTS.register(block, () -> 8.0D))
            .onRegister(CreateRegistrate.blockModel(() -> BracketedKineticBlockModel::new))
            .item()
            .transform(customItemModel())
            .register();

    // 补充 dacite 对应的破碎轮（修正为 DaciteCrushingWheel）
    public static final BlockEntry<CustomCrushingWheelBlock> StoneCrushingWheelDacite = Registrate
            .block("dacite_crushing_wheel",
                    properties -> new CustomCrushingWheelBlock(PartialModelRegister.DaciteCrushingWheel, properties))
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.noOcclusion().mapColor(MapColor.COLOR_BLACK).sound(SoundType.NETHERITE_BLOCK))
            .transform(pickaxeOnly())
            .onRegister(block -> BlockStressValues.IMPACTS.register(block, () -> 8.0D))
            .onRegister(CreateRegistrate.blockModel(() -> BracketedKineticBlockModel::new))
            .item()
            .transform(customItemModel())
            .register();

    public static final BlockEntry<CustomCogWheelBlock> StoneCogWheel = Registrate
            .block("stone_cogwheel",
                    properties -> new CustomCogWheelBlock(PartialModelRegister.StoneCogWheel, false, properties))
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.noOcclusion().mapColor(MapColor.COLOR_BLACK).sound(SoundType.NETHERITE_BLOCK))
            .transform(axeOrPickaxe())
            .onRegister(CreateRegistrate.blockModel(() -> BracketedKineticBlockModel::new))
            .item(CogwheelBlockItem::new)
            .transform(customItemModel())
            .register();

    public static final BlockEntry<CustomCogWheelBlock> StoneLargeCogWheel = Registrate
            .block("stone_large_cogwheel",
                    properties -> new CustomCogWheelBlock(PartialModelRegister.StoneLargeCogWheel, true, properties))
            .initialProperties(SharedProperties::softMetal)
            .properties(p -> p.noOcclusion().mapColor(MapColor.COLOR_BLACK).sound(SoundType.NETHERITE_BLOCK))
            .transform(axeOrPickaxe())
            .onRegister(CreateRegistrate.blockModel(() -> BracketedKineticBlockModel::new))
            .item(CogwheelBlockItem::new)
            .transform(customItemModel())
            .register();

    public static final DeferredRegister<Block> Register = DeferredRegister.create(Registries.BLOCK, Wildfires.MODID);

    public static final RegistryObject<UnrestrictedCharcoalForgeBlock> UnrestrictedCharcoalForge =
            Register.register("unrestricted_charcoal_forge", () -> new UnrestrictedCharcoalForgeBlock(
                    ExtendedProperties.of()
                            .sound(SoundType.STONE)
                            .strength(3.5F)
                            .requiresCorrectToolForDrops()
                            .noOcclusion()
                            .lightLevel(state -> state.getValue(CharcoalForgeBlock.HEAT))
                            .blockEntity(TFCBlockEntities.CHARCOAL_FORGE)
                            .serverTicks(UnrestrictedCharcoalForgeBlock::serverTick)
            ));

    public static final RegistryObject<CrucibleBlock> Crucible = Register.register("crucible", () -> new CrucibleBlock(
            ExtendedProperties.of(MapColor.METAL)
                    .strength(3.0F)
                    .sound(SoundType.METAL)
                    .blockEntity(TFCBlockEntities.CRUCIBLE)
                    .serverTicks(CrucibleBlockEntity::serverTick)
    ));

    public static final RegistryObject<DecorativeCrucibleBlock> DecorativeCrucible = Register.register(
            "decorative_crucible",
            () -> new DecorativeCrucibleBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.0F)
                    .sound(SoundType.METAL))
    );

    public static final RegistryObject<SlabBlock> GrassSlab = Register.register("grass_slab",
            () -> new SlabBlock(BlockBehaviour.Properties.copy(Blocks.GRASS_BLOCK)));

    public static final RegistryObject<WildMushroomBlock> WildBrownMushroom = Register.register(
            "wild_brown_mushroom", () -> new WildMushroomBlock(BlockBehaviour.Properties.copy(Blocks.BROWN_MUSHROOM)));

    public static final RegistryObject<WildMushroomBlock> WildRedMushroom = Register.register(
            "wild_red_mushroom", () -> new WildMushroomBlock(BlockBehaviour.Properties.copy(Blocks.RED_MUSHROOM)));

    public static final RegistryObject<WildMushroomBlock> WildFluorescystShroom = Register.register(
            "wild_fluorescyst_shroom", () -> new WildMushroomBlock(
                    BlockBehaviour.Properties.copy(Blocks.BROWN_MUSHROOM).lightLevel(state -> 5)));

    // 筋腱：贴地摆放，湿的过 20 分钟风干；两者遇水都会被冲走，失去下方支撑就掉落
    public static final RegistryObject<FreshSinewBlock> Sinew = Register.register("sinew",
            () -> new FreshSinewBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(0.5F)
                    .sound(SoundType.WOOL)
                    .noCollission()));

    public static final RegistryObject<SinewBlock> DriedSinew = Register.register("dried_sinew",
            () -> new SinewBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_YELLOW)
                    .strength(0.5F)
                    .sound(SoundType.WOOL)
                    .noCollission()));

    // ==========================================================================
    // Textile 作物（棉花 / 亚麻）—— 从 textile-2.2.3 搬过来，2026-10-22
    // --------------------------------------------------------------------------
    // 每种作物 3 个方块：可种植 / 枯死 / 野生，共 6 个。
    // 只有"可种植"用本模组的 TextileCropBlock（继承 TFC CropBlock，补 age 属性和生长刷新）；
    // 枯死和野生直接复用 TFC 的 DeadCropBlock / WildCropBlock，不需要另写类。
    //
    // ID 沿用原模组的 blockstate/model 路径（textile/crop/cotton 等），
    // 所以 kubejs/assets 里那批 blockstates/models 不用改，能直接对上。
    //
    // ★ 方块 ID 必须是 textile:xxx（不是 wildfires:xxx），因为：
    //   ① kubejs/assets/textile/blockstates/crop/cotton.json 里的模型路径是按 textile 命名空间写的
    //   ② 原整合包里已有大量数据文件引用 textile:crop/cotton
    //   ③ 原模组删掉后这些 ID 空出来，正好由我们接管
    //   ⇒ 所以这里另开一个 textile 命名空间的 DeferredRegister，不能复用上面的 Register（那是 wildfires）。
    // ==========================================================================
    public static final DeferredRegister<Block> TextileRegister =
            DeferredRegister.create(Registries.BLOCK, "textile");

    /**
     * textile 命名空间的物品注册器。
     *
     * <p>★ 2026-10-23 实测必需：原模组给 2 个野生方块注册了 {@code BlockItem}
     * （{@code textile:wild_crop/cotton}、{@code textile:wild_crop/flax}），
     * 不补的话世界加载会失败：
     * <pre>
     * Unidentified mapping from registry minecraft:item
     *   textile:wild_crop/cotton: 2728
     *   textile:wild_crop/flax: 2729
     * </pre>
     * 其余 4 个方块（crop ×2、dead_crop ×2）原模组<b>没有</b>物品形态，这里也不注册。
     */
    public static final DeferredRegister<net.minecraft.world.item.Item> TextileItemRegister =
            DeferredRegister.create(Registries.ITEM, "textile");

    static {
        for (first.wildfires.textile.crop.TextileCrop crop : first.wildfires.textile.crop.TextileCrop.values())
        {
            final String name = crop.getSerializedName();

            // 可种植：双高作物（棉花 maxSingleAge=2/maxAge=4，亚麻 maxSingleAge=2/maxAge=3）
            first.wildfires.textile.crop.TextileBlocks.CROPS.put(crop,
                    TextileRegister.register("crop/" + name,
                            () -> first.wildfires.textile.crop.TextileDoubleCropBlock.create(
                                    first.wildfires.textile.crop.TextileCrop.doubleCrop(),
                                    crop.getMaxSingleAge(),
                                    crop.getMaxAge(),
                                    crop)));

            // 枯死：TFC 现成类
            first.wildfires.textile.crop.TextileBlocks.DEAD_CROPS.put(crop,
                    TextileRegister.register("dead_crop/" + name,
                            () -> new net.dries007.tfc.common.blocks.crop.DeadCropBlock(
                                    first.wildfires.textile.crop.TextileCrop.dead(),
                                    first.wildfires.textile.crop.TextileClimateRanges.supplier(crop))));

            // ★ 2026-10-31 停用 textile 的野生方块：改用 TFC 自带的 tfc:wild_crop/cotton|flax。
            //   原因：textile 命名空间下从来没有 blockstates/ 和 models/block/（assets/textile 只有
            //   lang 1 个 + textures 170 个），这些方块真生成出来是紫黑方块；而 TFC 那套有完整模型。
            //   作物（crop/）和枯死（dead_crop/）仍保留 textile 命名空间。
            //   ⚠ 已存在的存档里如果种过 textile:wild_crop/*，会变成未识别方块。
            // 原代码（保留备查）：
            // final net.minecraftforge.registries.RegistryObject<Block> wild =
            //         TextileRegister.register("wild_crop/" + name,
            //                 () -> new first.wildfires.textile.crop.TextileWildDoubleCropBlock(
            //                 first.wildfires.textile.crop.TextileCrop.wild()));
            // first.wildfires.textile.crop.TextileBlocks.WILD_CROPS.put(crop, wild);
            // TextileItemRegister.register("wild_crop/" + name,
            //         () -> new net.minecraft.world.item.BlockItem(wild.get(),
            //                 new net.minecraft.world.item.Item.Properties()));
        }
    }

    // 水下涡轮
    public static final RegistryObject<Block> UnderwaterTurbine = Register.register("underwater_turbine",
            () -> {
                BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                        .sound(SoundType.NETHERITE_BLOCK)
                        .strength(1.5f)
                        .requiresCorrectToolForDrops()
                        .noOcclusion();
                VoxelShape north = Shapes.block();
                VoxelShape south = Shapes.block();
                VoxelShape west = Shapes.block();
                VoxelShape east = Shapes.block();
                return new WrenchableDirectionalBlock(properties, north, east, south, west);
            });

    // 潜艇核心
    public static final RegistryObject<Block> SubmarineCore = Register.register("submarine_core", () -> {
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                .sound(SoundType.COPPER)
                .strength(1.5f)
                .requiresCorrectToolForDrops()
                .noOcclusion();
        VoxelShape north = Shapes.block();
        VoxelShape south = Shapes.block();
        VoxelShape west = Shapes.block();
        VoxelShape east = Shapes.block();
        return new WrenchableDirectionalBlock(properties, north, east, south, west);
    });

    // 简易气球
    public static final RegistryObject<Block> SimpleAirCushion = Register.register("simple_air_cushion", () -> {
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                .sound(SoundType.WOOL)
                .strength(1.5f)
                .noOcclusion();
        VoxelShape north = Shapes.block();
        VoxelShape south = Shapes.block();
        VoxelShape west = Shapes.block();
        VoxelShape east = Shapes.block();
        return new CustomDirectionalBlock(properties, north, east, south, west);
    });

    // 气球
    public static final RegistryObject<Block> AirCushion = Register.register("air_cushion", () -> {
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                .sound(SoundType.WOOL)
                .strength(1.5f)
                .noOcclusion();
        VoxelShape north = Shapes.block();
        VoxelShape south = Shapes.block();
        VoxelShape west = Shapes.block();
        VoxelShape east = Shapes.block();
        return new CustomDirectionalBlock(properties, north, east, south, west);
    });

    // 双翼
    public static final RegistryObject<Block> DoubleWing = Register.register("double_wing", () -> {
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                .sound(SoundType.SCAFFOLDING)
                .strength(1.5f)
                .requiresCorrectToolForDrops()
                .noOcclusion();

        VoxelShape north = box(0, 3, 6, 16, 14, 26).optimize();
        VoxelShape south = box(0, 3, -10, 16, 14, 10).optimize();
        VoxelShape west = box(6, 3, 0, 26, 14, 16).optimize();
        VoxelShape east = box(-10, 3, 0, 10, 14, 16).optimize();
        return new WrenchableDirectionalBlock(properties, north, east, south, west);
    });

    // 飞艇侧板
    public static final RegistryObject<Block> AirshipSlats = Register.register("airship_slats", () -> {
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                .sound(SoundType.SCAFFOLDING)
                .strength(1.5f)
                .requiresCorrectToolForDrops()
                .noOcclusion();
        VoxelShape north = box(0, 4, 14, 16, 13, 16);
        VoxelShape south = box(0, 4, 0, 16, 13, 2);
        VoxelShape west = box(14, 4, 0, 16, 13, 16);
        VoxelShape east = box(0, 4, 0, 2, 13, 16);
        return new WrenchableDirectionalBlock(properties, north, east, south, west);
    });

    // 人力飞机扇叶
    public static final RegistryObject<Block> GyrodynePropeller = Register.register("gyrodyne_propeller",
            () -> {
                BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                        .sound(SoundType.SCAFFOLDING)
                        .strength(1.5f)
                        .requiresCorrectToolForDrops()
                        .noOcclusion();
                return new WrenchableShapeBlock(properties, box(0, 4, 0, 2, 13, 16));
            });


    // 双翼机引擎
    public static final RegistryObject<Block> BiplaneEngine = Register.register("biplane_engine", () -> {
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                .sound(SoundType.NETHERITE_BLOCK)
                .strength(1.5f)
                .requiresCorrectToolForDrops()
                .noOcclusion();
        VoxelShape north = box(0, 0, 0, 16, 16, 16);
        VoxelShape east = box(0, 0, 0, 16, 16, 16);
        VoxelShape south = box(0, 0, 0, 16, 16, 16);
        VoxelShape west = box(0, 0, 0, 16, 16, 16);
        return new WrenchableDirectionalBlock(properties, north, east, south, west);
    });

    // 大型飞艇引擎
    public static final RegistryObject<Block> LargeAirshipEngine = Register.register("large_airship_engine",
            () -> {
                BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                        .sound(SoundType.NETHERITE_BLOCK)
                        .strength(1.5f)
                        .requiresCorrectToolForDrops()
                        .noOcclusion();
                VoxelShape north = box(-1, 0, -2, 17, 18, 16);
                VoxelShape south = box(-1, 0, -2, 17, 18, 16);
                VoxelShape west = box(-1, 0, -2, 17, 18, 16);
                VoxelShape east = box(-1, 0, -2, 17, 18, 16);
                return new WrenchableDirectionalBlock(properties, north, east, south, west);
            });

    // 小型引擎
    public static final RegistryObject<Block> SmallEngine = Register.register("small_engine", () -> {
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                .sound(SoundType.NETHERITE_BLOCK)
                .strength(1.5f)
                .requiresCorrectToolForDrops()
                .noOcclusion();
        VoxelShape north = box(1, 0, 0, 15, 16, 16);
        VoxelShape south = box(1, 0, 0, 15, 16, 16);
        VoxelShape west = box(0, 0, 1, 16, 16, 15);
        VoxelShape east = box(0, 0, 1, 16, 16, 15);
        return new WrenchableDirectionalBlock(properties, north, east, south, west);
    });

    // 小型侧引擎
    public static final RegistryObject<Block> SmallSideEngine = Register.register("small_side_engine", () -> {
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                .sound(SoundType.NETHERITE_BLOCK)
                .strength(1.5f)
                .requiresCorrectToolForDrops()
                .noOcclusion();
        VoxelShape north = box(2, 2, 0, 14, 14, 16);
        VoxelShape south = box(2, 2, 0, 14, 14, 16);
        VoxelShape west = box(0, 2, 2, 16, 14, 14);
        VoxelShape east = box(0, 2, 2, 16, 14, 14);
        return new WrenchableDirectionalBlock(properties, north, east, south, west);
    });

    // 坚固小型引擎
    public static final RegistryObject<Block> RuggedSmallEngine = Register.register("rugged_small_engine",
            () -> {
                BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                        .sound(SoundType.NETHERITE_BLOCK)
                        .strength(1.5f)
                        .requiresCorrectToolForDrops()
                        .noOcclusion();
                VoxelShape north = box(1, 0, 0, 15, 16, 16);
                VoxelShape south = box(1, 0, 0, 15, 16, 16);
                VoxelShape west = box(0, 0, 1, 16, 16, 15);
                VoxelShape east = box(0, 0, 1, 16, 16, 15);
                return new WrenchableDirectionalBlock(properties, north, east, south, west);
            });

    // 大型螺旋桨
    public static final RegistryObject<Block> LargePropeller = Register.register("large_propeller", () -> {
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                .sound(SoundType.NETHERITE_BLOCK)
                .strength(1.5f)
                .requiresCorrectToolForDrops()
                .noOcclusion();
        VoxelShape north = box(5, 6, 12.5, 11, 12, 16.5);
        VoxelShape east = box(-0.5, 6, 5, 3.5, 12, 11); // 旋转90°（顺时针）
        VoxelShape south = box(5, 6, -0.5, 11, 12, 3.5); // 旋转180°
        VoxelShape west = box(12.5, 6, 5, 16.5, 12, 11); // 旋转-90°（逆时针）
        return new WrenchableDirectionalBlock(properties, north, east, south, west);
    });

    // 大型双螺旋桨
    public static final RegistryObject<Block> LargeTwinPropeller = Register.register("large_twin_propeller",
            () -> {
                BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                        .sound(SoundType.NETHERITE_BLOCK)
                        .strength(1.5f)
                        .requiresCorrectToolForDrops()
                        .noOcclusion();
                VoxelShape north = box(5, 5, 12.5, 11, 11, 16.5);
                VoxelShape east  = box(-0.5, 5, 5, 3.5, 11, 11);
                VoxelShape south = box(5, 5, -0.5, 11, 11, 3.5);
                VoxelShape west  = box(12.5, 5, 5, 16.5, 11, 11);
                return new WrenchableDirectionalBlock(properties, north, east, south, west);
            });

    // 中型螺旋桨
    public static final RegistryObject<Block> MediumPropeller = Register.register("medium_propeller", () -> {
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                .sound(SoundType.NETHERITE_BLOCK)
                .strength(20.0f)
                .requiresCorrectToolForDrops()
                .noOcclusion();
        VoxelShape north = box(5, 5, 12.5, 11, 11, 16.5);
        VoxelShape east  = box(-0.5, 5, 5, 3.5, 11, 11);
        VoxelShape south = box(5, 5, -0.5, 11, 11, 3.5);
        VoxelShape west  = box(12.5, 5, 5, 16.5, 11, 11);
        return new WrenchableDirectionalBlock(properties, north, east, south, west);
    });

    // 小型螺旋桨
    public static final RegistryObject<Block> SmallPropeller = Register.register("small_propeller", () -> {
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                .sound(SoundType.NETHERITE_BLOCK)
                .strength(1.5f)
                .requiresCorrectToolForDrops()
                .noOcclusion();
        VoxelShape north = box(5, 5, 12.5, 11, 11, 16.5);
        VoxelShape east  = box(-0.5, 5, 5, 3.5, 11, 11);
        VoxelShape south = box(5, 5, -0.5, 11, 11, 3.5);
        VoxelShape west  = box(12.5, 5, 5, 16.5, 11, 11);
        return new WrenchableDirectionalBlock(properties, north, east, south, west);
    });

    public static void register(IEventBus eventBus) {
        // Textile 作物的气候区间要在方块真正被使用前登记好
        first.wildfires.textile.crop.TextileClimateRanges.init();
        Register.register(eventBus);
        // 作物方块注册在 textile 命名空间下（见上方注释）
        TextileRegister.register(eventBus);
        // 野生方块的 BlockItem
        TextileItemRegister.register(eventBus);
    }

}
