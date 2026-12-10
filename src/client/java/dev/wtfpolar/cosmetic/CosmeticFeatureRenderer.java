package dev.wtfpolar.cosmetic;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;

import java.util.List;
import java.util.UUID;

public class CosmeticFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {

	public CosmeticFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
		super(context);
	}

	@Override
	public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.world == null || queue == null || state == null || state.spectator) return;
		Entity entity = mc.world.getEntityById(state.id);
		if (!(entity instanceof AbstractClientPlayerEntity)) return;

		if (entity != mc.player && !dev.wtfpolar.module.impl.render.Globals.cosmeticsAllowed()) return;
		UUID uuid = entity.getUuid();

		List<CosmeticModel> list = SiteCosmetics.of(uuid);
		if (list.isEmpty()) return;

		for (CosmeticModel model : list) {
			renderModel(model, matrices, queue, light);
		}
	}

	private void renderModel(CosmeticModel model, MatrixStack matrices, OrderedRenderCommandQueue queue, int light) {
			if ("cape".equals(model.type)) return;
			if (!model.textureReady || model.textureId == null || model.rawModelJson == null) return;
			RenderLayer layer = RenderLayers.entityCutoutNoCull(model.textureId);
			matrices.push();
			CosmeticGeoRenderer.get().transformToPosition(model, this.getContextModel(), matrices);
			org.joml.Matrix3f normal = new org.joml.Matrix3f(matrices.peek().getNormalMatrix());
			queue.submitCustom(matrices, layer, (entry, vertexConsumer) -> {
				MatrixStack local = new MatrixStack();
				local.multiplyPositionMatrix(entry.getPositionMatrix());
				local.peek().getNormalMatrix().set(normal);
				CosmeticGeoRenderer.get().render(model, local, vertexConsumer, light, null);
			});
			matrices.pop();
	}
}
