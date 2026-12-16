package first.wildfires.mixin.createbits;

import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import first.wildfires.compat.createbits.GearChainCompat;
import first.wildfires.compat.createbits.GearChainMaterial;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Group;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.kipti.bnb.content.cogwheel_chain.block.CogwheelChainBlockEntity", remap = false)
abstract class GearChainEntityMixin implements GearChainMaterial {
    @Unique private volatile BlockState wildfires$gear;
    @Unique private volatile Item wildfires$chain;

    @Override public BlockState wildfires$originalGear() { return wildfires$gear; }
    @Override public Item wildfires$chainMaterial() { return wildfires$chain; }
    @Override public void wildfires$setMaterials(BlockState gear, Item chain) {
        wildfires$gear = GearChainCompat.isCompatibleGear(gear) ? gear : null;
        wildfires$chain = chain == Items.CHAIN ? null : chain;
    }

    @Inject(method = "read", at = @At("TAIL"))
    private void wildfires$loadMaterials(CompoundTag tag, boolean clientPacket, CallbackInfo ci) {
        // A partial client update from another Create integration is not a materials reset.
        if (clientPacket && !tag.contains("WildfiresGearMaterials")
                && !tag.contains("WildfiresSourceCogwheel") && !tag.contains("WildfiresChainMaterial")) return;
        BlockState source = null;
        Item chain = null;
        if (tag.contains("WildfiresSourceCogwheel", Tag.TAG_COMPOUND)) {
            var state = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), tag.getCompound("WildfiresSourceCogwheel"));
            if (GearChainCompat.isCompatibleGear(state)) source = state;
        }
        if (tag.contains("WildfiresChainMaterial", Tag.TAG_STRING)) {
            var id = ResourceLocation.tryParse(tag.getString("WildfiresChainMaterial"));
            Item item = id == null ? null : ForgeRegistries.ITEMS.getValue(id);
            if (item != null && GearChainCompat.isChain(new ItemStack(item))) chain = item;
        }
        wildfires$gear = source;
        wildfires$chain = chain;
    }

    @Inject(method = "writeConnectionInfo", at = @At("TAIL"))
    private void wildfires$saveMaterials(CompoundTag tag, CallbackInfo ci) {
        tag.putBoolean("WildfiresGearMaterials", true);
        if (wildfires$gear != null) tag.put("WildfiresSourceCogwheel", NbtUtils.writeBlockState(wildfires$gear));
        if (wildfires$chain != null) {
            var id = ForgeRegistries.ITEMS.getKey(wildfires$chain);
            if (id != null) tag.putString("WildfiresChainMaterial", id.toString());
        }
    }

    @Inject(method = "destroyChain", at = @At("HEAD"), cancellable = true)
    private void wildfires$skipUncommittedRefund(boolean drop, CallbackInfoReturnable<ItemStack> cir) {
        var be = (BlockEntity) (Object) this;
        if (GearChainCompat.isUncommittedPlacement(be.getLevel(), be.getBlockPos())) {
            cir.setReturnValue(ItemStack.EMPTY);
        }
    }

    @Group(name = "wildfires$bnbRefund", min = 1, max = 1)
    @Redirect(method = "destroyChain", at = @At(value = "FIELD", target = "Lnet/minecraft/world/item/Items;f_42026_:Lnet/minecraft/world/item/Item;", opcode = Opcodes.GETSTATIC), require = 0)
    private Item wildfires$refundSrg() { return wildfires$chain == null ? Items.CHAIN : wildfires$chain; }

    @Group(name = "wildfires$bnbRefund", min = 1, max = 1)
    @Redirect(method = "destroyChain", at = @At(value = "FIELD", target = "Lnet/minecraft/world/item/Items;CHAIN:Lnet/minecraft/world/item/Item;", opcode = Opcodes.GETSTATIC), require = 0)
    private Item wildfires$refundDev() { return wildfires$chain == null ? Items.CHAIN : wildfires$chain; }

    @Inject(method = "getRequiredItems", at = @At("RETURN"), cancellable = true)
    private void wildfires$requireChainMaterial(BlockState state, CallbackInfoReturnable<ItemRequirement> cir) {
        if (wildfires$chain == null || cir.getReturnValue().isEmpty()) return;
        var replacements = cir.getReturnValue().getRequiredItems().stream()
            .map(r -> r.stack.is(Items.CHAIN) ? new ItemRequirement.StackRequirement(new ItemStack(wildfires$chain, r.stack.getCount()), r.usage) : r)
            .toList();
        cir.setReturnValue(new ItemRequirement(replacements));
    }
}
