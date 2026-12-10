package dev.wtfpolar.cosmetic;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import dev.wtfpolar.module.impl.render.Pioneer;

@SuppressWarnings({"rawtypes", "unchecked"})
public class PioneerMaskFeatureRenderer extends FeatureRenderer {

    private CosmeticModel model;

    public PioneerMaskFeatureRenderer(FeatureRendererContext context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                       EntityRenderState state, float limbAngle, float limbDistance) {
        Pioneer pioneer = Pioneer.get();
        if (pioneer == null || !pioneer.isEnabled()) return;
        if (!(state instanceof LivingEntityRenderState living)) return;
        if (living.invisible || !pioneer.isTarget(state.entityType)) return;
        if (!PioneerMaskRenderer.ensureLoaded()) return;

        ModelPart head = getContextModel().getRootPart().getChild("head");
        if (head == null) return;
        if (model == null) model = PioneerMaskRenderer.createModel(head);
        PioneerMaskRenderer.render(matrices, queue, light, head, model);
    }
}
