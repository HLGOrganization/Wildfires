package first.wildfires.mixin.tfe;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.model.geometry.IGeometryBakingContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.newterraearth.tfe.client.model.NTELogPileBlockModel", remap = false)
public abstract class LogPileModelBakeMixin {
    @Shadow @Final private List<BlockModel> unbaked;

    // ModernFix can bake the same model while a mesh worker still uses it.
    // Build per-call lists; publish both axes together only after baking succeeds.
    @Unique private volatile List<List<BakedModel>> wildfires$bakedAxes = List.of(List.of(), List.of());

    @Inject(method = "bake", at = @At("HEAD"), cancellable = true, remap = false)
    private void wildfires$bakeAtomically(IGeometryBakingContext context, ModelBaker baker,
            Function<Material, TextureAtlasSprite> atlas, ModelState state, ItemOverrides overrides,
            ResourceLocation location, CallbackInfoReturnable<BakedModel> cir) {
        List<BakedModel> alongZ = new ArrayList<>(unbaked.size());
        List<BakedModel> alongX = new ArrayList<>(unbaked.size());
        for (BlockModel model : unbaked) {
            alongZ.add(model.bake(baker, model, atlas, BlockModelRotation.X0_Y0, location, false));
            alongX.add(model.bake(baker, model, atlas, BlockModelRotation.X0_Y90, location, false));
        }
        wildfires$bakedAxes = List.of(List.copyOf(alongZ), List.copyOf(alongX));
        cir.setReturnValue((BakedModel) (Object) this);
    }

    @WrapOperation(method = "select", at = @At(value = "FIELD",
            target = "Lcom/newterraearth/tfe/client/model/NTELogPileBlockModel;alongZ:Ljava/util/List;",
            remap = false), remap = false)
    private List<BakedModel> wildfires$modelsAlongZ(@org.spongepowered.asm.mixin.injection.Coerce Object self,
            Operation<List<BakedModel>> original) {
        return wildfires$bakedAxes.get(0);
    }

    @WrapOperation(method = "select", at = @At(value = "FIELD",
            target = "Lcom/newterraearth/tfe/client/model/NTELogPileBlockModel;alongX:Ljava/util/List;",
            remap = false), remap = false)
    private List<BakedModel> wildfires$modelsAlongX(@org.spongepowered.asm.mixin.injection.Coerce Object self,
            Operation<List<BakedModel>> original) {
        return wildfires$bakedAxes.get(1);
    }

    @WrapOperation(method = "select", at = @At(value = "INVOKE",
            target = "Ljava/util/List;get(I)Ljava/lang/Object;", remap = false), remap = false)
    private Object wildfires$clampToAvailableModels(List<?> models, int index, Operation<Object> original) {
        return original.call(models, Math.min(index, models.size() - 1));
    }
}
