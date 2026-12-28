package dev.rift.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.rift.module.Modules;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionfc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** ItemPhysics: dropped items tumble as they fall and lie where they land. */
@Mixin(ItemEntityRenderer.class)
abstract class ItemEntityRendererMixin {
	@Unique private static final RenderStateDataKey<Boolean> LANDED = RenderStateDataKey.create(() -> "rift item landed");

	/** Thinner than this lies on its side. Anything else, such as a block, stands. */
	@Unique private static final double FLAT = 0.0626;

	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V", at = @At("TAIL"))
	private void rift$landed(ItemEntity item, ItemEntityRenderState state, float partial, CallbackInfo ci) {
		state.setData(LANDED, item.onGround());
	}

	@WrapOperation(method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V"))
	private void rift$noHover(PoseStack pose, float x, float y, float z, Operation<Void> original, @Local(argsOnly = true) ItemEntityRenderState state, @Local AABB box) {
		if (!Modules.ITEM_PHYSICS.isActive()) {
			original.call(pose, x, y, z);
			return;
		}
		boolean flat = box.getZsize() < FLAT;
		// A pile is centred on its middle, so lift it by half its height.
		double pile = box.getZsize() * 1.5 * (state.count - 1) / 2;
		original.call(pose, x, (float) (flat ? box.getZsize() / 2 + pile + 0.005 : -box.minY + 0.005), z);
	}

	@WrapOperation(method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionfc;)V"))
	private void rift$lie(PoseStack pose, Quaternionfc spin, Operation<Void> original, @Local(argsOnly = true) ItemEntityRenderState state, @Local AABB box) {
		if (!Modules.ITEM_PHYSICS.isActive()) {
			original.call(pose, spin);
			return;
		}
		boolean landed = state.getDataOrDefault(LANDED, true);
		// Each item has its own angle, the same every time.
		original.call(pose, Axis.YP.rotation(state.bobOffset * 7));
		if (box.getZsize() < FLAT) original.call(pose, Axis.XP.rotation((float) Math.PI / 2 + (landed ? 0 : state.ageInTicks * 0.35f)));
		else if (!landed) original.call(pose, Axis.XP.rotation(state.ageInTicks * 0.2f));
	}
}
