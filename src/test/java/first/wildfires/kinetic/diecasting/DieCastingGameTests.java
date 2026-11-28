package first.wildfires.kinetic.diecasting;

import com.google.gson.JsonParser;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import fr.lucreeper74.createmetallurgy.content.blocks.casting.CastingBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.gametest.ForgeGameTestHooks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

@GameTestHolder("wildfires")
@PrefixGameTestTemplate(false)
@Mod.EventBusSubscriber(modid = "wildfires", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DieCastingGameTests {
    private static final String TEMPLATE = "die_casting_empty";
    private static final ResourceLocation TEST_RECIPE = ResourceLocation.fromNamespaceAndPath("wildfires", "gametest/die_casting");
    private static final ResourceLocation PRESS = ResourceLocation.fromNamespaceAndPath("wildfires", "die_casting_machine");
    private static final ResourceLocation CREATIVE_MOTOR = ResourceLocation.fromNamespaceAndPath("create", "creative_motor");
    private static final ResourceLocation COGWHEEL = ResourceLocation.fromNamespaceAndPath("create", "cogwheel");
    private static final BlockPos TABLE = new BlockPos(1, 1, 1);
    private static final BlockPos GAP = TABLE.above();
    private static final BlockPos MACHINE = GAP.above();
    private static final BlockPos GEAR = MACHINE.east();
    private static final BlockPos MOTOR = GEAR.above();
    private static final int AMOUNT = 100;
    private static final int CAST_TIME = 20;
    private static final int WAIT = CAST_TIME + 4;
    private static Recipe<?> fixture;

    private DieCastingGameTests() {
    }

    @SubscribeEvent
    public static void installFixture(ServerStartingEvent event) {
        if (!ForgeGameTestHooks.isGametestServer()) {
            return;
        }
        var level = event.getServer().overworld();
        level.getStructureManager().getOrCreate(ResourceLocation.fromNamespaceAndPath("wildfires", TEMPLATE))
                .fillFromWorld(level, new BlockPos(0, 200, 0), new Vec3i(3, 6, 3), false, Blocks.STRUCTURE_VOID);

        RecipeManager recipes = level.getRecipeManager();
        if (recipes.byKey(TEST_RECIPE).isPresent()) {
            throw new IllegalStateException("GameTest recipe already exists: " + TEST_RECIPE);
        }
        fixture = RecipeManager.fromJson(TEST_RECIPE, JsonParser.parseString("""
                {
                  "type": "wildfires:die_casting",
                  "upper_mold": { "item": "minecraft:copper_ingot" },
                  "lower_mold": { "item": "minecraft:brick" },
                  "fluid": { "fluid": "minecraft:water", "amount": %d },
                  "result": { "item": "minecraft:glass_bottle", "nbt": { "DieCastingGameTest": 1 } },
                  "processing_time": %d
                }
                """.formatted(AMOUNT, CAST_TIME)).getAsJsonObject());
        List<Recipe<?>> allRecipes = new ArrayList<>(recipes.getRecipes());
        allRecipes.add(fixture);
        recipes.replaceRecipes(allRecipes);
    }

    @SubscribeEvent
    public static void removeFixture(ServerStoppingEvent event) {
        if (ForgeGameTestHooks.isGametestServer() && fixture != null) {
            RecipeManager recipes = event.getServer().getRecipeManager();
            recipes.replaceRecipes(recipes.getRecipes().stream().filter(recipe -> recipe != fixture).toList());
            fixture = null;
        }
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void poweredMachineCastsAndPreservesBothMolds(GameTestHelper helper) {
        Rig rig = setUp(helper);
        helper.assertTrue(rig.fill(AMOUNT + 25, FluidAction.SIMULATE) == AMOUNT,
                "Casting tank did not simulate the recipe capacity");
        rig.assertUnchanged(helper, 0);
        helper.assertTrue(rig.fill(AMOUNT + 25, FluidAction.EXECUTE) == AMOUNT,
                "Casting tank did not accept the recipe fluid");
        powerOn(helper);

        helper.startSequence()
                .thenWaitUntil(() -> rig.assertPowered(helper))
                .thenExecuteFor(CAST_TIME - 4, () -> rig.assertUnchanged(helper, AMOUNT))
                .thenWaitUntil(() -> rig.assertResult(helper))
                .thenSucceed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 160)
    public static void losingPowerOrBlockingTheGapInterruptsCasting(GameTestHelper helper) {
        Rig rig = setUp(helper);
        helper.assertTrue(rig.fill(AMOUNT, FluidAction.EXECUTE) == AMOUNT, "Could not fill casting tank");
        powerOn(helper);

        helper.startSequence()
                .thenWaitUntil(() -> rig.assertPowered(helper))
                .thenExecuteFor(8, () -> rig.assertUnchanged(helper, AMOUNT))
                .thenExecute(() -> helper.setBlock(MOTOR, Blocks.AIR))
                .thenWaitUntil(() -> helper.assertTrue(rig.machine().getSpeed() == 0, "Press did not lose power"))
                .thenExecuteFor(WAIT, () -> rig.assertUnchanged(helper, AMOUNT))
                .thenExecute(() -> {
                    helper.setBlock(GAP, Blocks.STONE);
                    powerOn(helper);
                })
                .thenWaitUntil(() -> rig.assertPowered(helper))
                .thenExecuteFor(WAIT, () -> rig.assertUnchanged(helper, AMOUNT))
                .thenExecute(() -> helper.setBlock(GAP, Blocks.AIR))
                .thenExecuteFor(CAST_TIME - 4, () -> rig.assertUnchanged(helper, AMOUNT))
                .thenWaitUntil(() -> rig.assertResult(helper))
                .thenSucceed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 160)
    public static void wrongMoldLowFluidAndOccupiedOutputPreventCasting(GameTestHelper helper) {
        Rig rig = setUp(helper);
        helper.assertTrue(rig.fill(AMOUNT - 1, FluidAction.EXECUTE) == AMOUNT - 1,
                "Casting tank did not accept a partial fill");
        powerOn(helper);

        helper.startSequence()
                .thenWaitUntil(() -> rig.assertPowered(helper))
                .thenExecuteFor(WAIT, () -> rig.assertUnchanged(helper, AMOUNT - 1))
                .thenExecute(() -> {
                    helper.assertTrue(rig.fill(1, FluidAction.EXECUTE) == 1, "Tank could not be topped up");
                    rig.table().moldInv.setStackInSlot(0, new ItemStack(Items.STICK));
                })
                .thenExecuteFor(WAIT, () -> rig.assertUnchanged(helper, AMOUNT))
                .thenExecute(() -> {
                    rig.table().moldInv.setStackInSlot(0, new ItemStack(Items.BRICK));
                    rig.table().inv.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 64));
                })
                .thenExecuteFor(WAIT, () -> {
                    ItemStack output = rig.table().inv.getStackInSlot(0);
                    helper.assertTrue(output.is(Items.COBBLESTONE) && output.getCount() == 64,
                            "Press overwrote an occupied output slot");
                    helper.assertTrue(rig.handler().getFluidInTank(0).getAmount() == AMOUNT,
                            "Press consumed fluid with a full output slot");
                })
                .thenExecute(() -> rig.table().inv.setStackInSlot(0, ItemStack.EMPTY))
                .thenWaitUntil(() -> rig.assertResult(helper))
                .thenSucceed();
    }

    private static Rig setUp(GameTestHelper helper) {
        Block castingTable = ForgeRegistries.BLOCKS.getValue(DieCastingTableAccess.CASTING_TABLE);
        if (castingTable == null || castingTable == Blocks.AIR) {
            throw new IllegalStateException("Create Metallurgy casting table is absent");
        }
        helper.setBlock(TABLE, castingTable);
        helper.setBlock(GAP, Blocks.AIR);
        helper.setBlock(MACHINE, requireBlock(PRESS));
        if (!(helper.getBlockEntity(TABLE) instanceof CastingBlockEntity table)
                || !(table instanceof DieCastingTableAccess)
                || !(helper.getBlockEntity(MACHINE) instanceof DieCastingMachineBlockEntity machine)) {
            throw new IllegalStateException("Missing casting table integration or press block entity");
        }
        IFluidHandler handler = table.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.UP)
                .orElseThrow(() -> new IllegalStateException("Casting table has no fluid handler"));
        table.moldInv.setStackInSlot(0, new ItemStack(Items.BRICK));
        helper.assertFalse(machine.insertUpperMold(new ItemStack(Items.STICK), true), "Press allowed a wrong upper mold");
        helper.assertTrue(machine.insertUpperMold(new ItemStack(Items.COPPER_INGOT), false),
                "Press rejected the recipe's upper mold");
        return new Rig(table, machine, handler);
    }

    private static void powerOn(GameTestHelper helper) {
        helper.setBlock(GEAR, requireBlock(COGWHEEL).defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        helper.setBlock(MOTOR, requireBlock(CREATIVE_MOTOR).defaultBlockState()
                .setValue(DirectionalKineticBlock.FACING, Direction.DOWN));
    }

    private static Block requireBlock(ResourceLocation id) {
        Block block = ForgeRegistries.BLOCKS.getValue(id);
        if (block == null || block == Blocks.AIR) {
            throw new IllegalStateException("Missing test block: " + id);
        }
        return block;
    }

    private record Rig(CastingBlockEntity table, DieCastingMachineBlockEntity machine, IFluidHandler handler) {
        int fill(int amount, FluidAction action) {
            return handler.fill(new FluidStack(Fluids.WATER, amount), action);
        }

        void assertPowered(GameTestHelper helper) {
            helper.assertTrue(machine.getSpeed() != 0, "Creative motor did not power the press through its side cogwheel");
        }

        void assertUnchanged(GameTestHelper helper, int amount) {
            helper.assertTrue(table.inv.getStackInSlot(0).isEmpty(), "Press produced an item before it was ready");
            helper.assertTrue(handler.getFluidInTank(0).getAmount() == amount, "Press consumed liquid before it was ready");
        }

        void assertResult(GameTestHelper helper) {
            ItemStack result = table.inv.getStackInSlot(0);
            helper.assertTrue(result.is(Items.GLASS_BOTTLE) && result.getCount() == 1,
                    "Press did not produce the recipe item");
            helper.assertTrue(result.hasTag() && result.getTag().getInt("DieCastingGameTest") == 1,
                    "Press lost the recipe result's NBT");
            helper.assertTrue(handler.getFluidInTank(0).isEmpty(), "Press left fluid after a complete cast");
            helper.assertTrue(machine.getUpperMold().is(Items.COPPER_INGOT), "Press consumed the upper mold");
            helper.assertTrue(table.moldInv.getStackInSlot(0).is(Items.BRICK), "Press consumed the lower mold");
        }
    }
}
