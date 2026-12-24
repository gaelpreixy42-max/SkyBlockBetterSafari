package dev.sbbs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.monster.enderman.EndermanModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

/**
 * The Voidling Fanatic's own look, a cultist of the void: a hood, a crown of floating stones, a
 * tattered robe that sways, a sigil on the chest and two blades circling it. Made for SBBS.
 */
public class FanaticModel extends RenderLayer<EndermanRenderState, EndermanModel<EndermanRenderState>> {

	public static final Identifier SKIN = id("fanatic");
	private static final RenderType EYES = Glow.eyes(id("fanatic_eyes"));
	private static final RenderType CLOTH = RenderTypes.entityCutout(id("fanatic_parts"));
	private static final RenderType GLOW = Glow.eyes(id("fanatic_parts"));
	private static final int FULL = 0xF000F0;
	private static final int STONES = 8;

	private final ModelPart hood;
	private final ModelPart stone;
	private final ModelPart mantle;
	private final ModelPart sigil;
	private final ModelPart front;
	private final ModelPart back;
	private final ModelPart blade;

	public FanaticModel(RenderLayerParent<EndermanRenderState, EndermanModel<EndermanRenderState>> parent) {
		super(parent);
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		PartDefinition hood = root.addOrReplaceChild("hood", CubeListBuilder.create(), PartPose.ZERO);
		hood.addOrReplaceChild("top", cloth(-5, -9.5f, -4.8f, 10, 1, 9), PartPose.ZERO);
		hood.addOrReplaceChild("left", cloth(-5, -8.5f, -4.5f, 1, 10, 9), PartPose.ZERO);
		hood.addOrReplaceChild("right", cloth(4, -8.5f, -4.5f, 1, 10, 9), PartPose.ZERO);
		hood.addOrReplaceChild("behind", cloth(-4, -8.5f, 4, 8, 10, 1), PartPose.ZERO);
		hood.addOrReplaceChild("tail", cloth(-2.5f, 0, 0, 5, 3, 3),
			PartPose.offsetAndRotation(0, -9.3f, 4, -0.5f, 0, 0));
		hood.addOrReplaceChild("point", cloth(-1, 0, 0, 2, 2, 4),
			PartPose.offsetAndRotation(0, -7.8f, 6.3f, -0.8f, 0, 0));

		root.addOrReplaceChild("stone", glow(-0.5f, -1.5f, -0.5f, 1, 3, 1), PartPose.ZERO);

		PartDefinition mantle = root.addOrReplaceChild("mantle", CubeListBuilder.create(), PartPose.ZERO);
		for (int side = -1; side <= 1; side += 2) {
			mantle.addOrReplaceChild("cape" + side, cloth(-3, -1, -3, 6, 2, 6),
				PartPose.offsetAndRotation(side * 4.5f, 0.8f, 0, 0, 0, side * 0.4f));
			mantle.addOrReplaceChild("spike" + side, glow(-0.5f, -5, -0.5f, 1, 5, 1),
				PartPose.offsetAndRotation(side * 6.5f, 1, 0, 0, 0, side * 0.6f));
		}
		mantle.addOrReplaceChild("belt", cloth(-4.5f, 10, -2.5f, 9, 2, 5), PartPose.ZERO);

		root.addOrReplaceChild("sigil", glow(-1.5f, -1.5f, -0.5f, 3, 3, 1),
			PartPose.offsetAndRotation(0, 4.5f, -2.4f, 0, 0, 0.785f));

		// The robe hangs from the belt: its pivot is at the top, so that it can sway.
		PartDefinition front = root.addOrReplaceChild("front", cloth(-3, 0, 0, 6, 13, 1), PartPose.ZERO);
		front.addOrReplaceChild("tip", cloth(-1.5f, 13, 0, 3, 4, 1), PartPose.ZERO);
		front.addOrReplaceChild("rune", glow(-0.5f, 3, -0.3f, 1, 7, 1), PartPose.ZERO);
		PartDefinition back = root.addOrReplaceChild("back", cloth(-4, 0, 0, 8, 17, 1), PartPose.ZERO);
		back.addOrReplaceChild("left", cloth(-4, 17, 0, 2, 5, 1), PartPose.ZERO);
		back.addOrReplaceChild("middle", cloth(-1, 17, 0, 2, 3, 1), PartPose.ZERO);
		back.addOrReplaceChild("right", cloth(2, 17, 0, 2, 6, 1), PartPose.ZERO);

		PartDefinition blade = root.addOrReplaceChild("blade", glow(-0.5f, -5, -1, 1, 8, 2), PartPose.ZERO);
		blade.addOrReplaceChild("point", glow(-0.5f, -7, -0.5f, 1, 2, 1), PartPose.ZERO);
		blade.addOrReplaceChild("guard", cloth(-0.8f, 3, -2, 2, 1, 4), PartPose.ZERO);
		blade.addOrReplaceChild("grip", cloth(-0.5f, 4, -0.5f, 1, 3, 1), PartPose.ZERO);

		ModelPart baked = LayerDefinition.create(mesh, 64, 64).bakeRoot();
		this.hood = baked.getChild("hood");
		this.stone = baked.getChild("stone");
		this.mantle = baked.getChild("mantle");
		this.sigil = baked.getChild("sigil");
		this.front = baked.getChild("front");
		this.back = baked.getChild("back");
		this.blade = baked.getChild("blade");
	}

	private static CubeListBuilder cloth(float x, float y, float z, float w, float h, float d) {
		return CubeListBuilder.create().texOffs(0, 0).addBox(x, y, z, w, h, d);
	}

	private static CubeListBuilder glow(float x, float y, float z, float w, float h, float d) {
		return CubeListBuilder.create().texOffs(0, 32).addBox(x, y, z, w, h, d);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, EndermanRenderState state,
			float yRot, float xRot) {
		Nudge.start();
		if (!(state instanceof VoidlingFlag flag) || flag.sbbs$voidling() != VoidlingFlag.FANATIC || state.isInvisible) return;
		EndermanModel<EndermanRenderState> model = getParentModel();
		int overlay = OverlayTexture.NO_OVERLAY;
		float age = state.ageInTicks;

		pose.pushPose();
		model.head.translateAndRotate(pose);
		Nudge.apart(pose);
		nodes.submitModelPart(hood, pose, Glow.now(CLOTH), light, overlay, null);
		// A crown of stones turning above the hood.
		for (int i = 0; i < STONES; i++) {
			float angle = age * 0.06f + i * (float) (Math.PI * 2 / STONES);
			pose.pushPose();
			pose.translate(Math.cos(angle) * 6.5f / 16, (-13.5f + Math.sin(age * 0.12f + i * 1.6f) * 0.9f) / 16,
				Math.sin(angle) * 6.5f / 16);
			nodes.submitModelPart(stone, pose, Glow.now(CLOTH), FULL, overlay, null);
			nodes.order(1).submitModelPart(stone, pose, Glow.now(GLOW), FULL, overlay, null);
			pose.popPose();
		}
		pose.popPose();

		pose.pushPose();
		model.body.translateAndRotate(pose);
		Nudge.apart(pose);
		nodes.submitModelPart(mantle, pose, Glow.now(CLOTH), light, overlay, null);
		nodes.submitModelPart(sigil, pose, Glow.now(CLOTH), FULL, overlay, null);
		nodes.order(1).submitModelPart(sigil, pose, Glow.now(GLOW), FULL, overlay, null);

		float sway = (float) Math.sin(age * 0.09f) * 0.07f;
		pose.pushPose();
		pose.translate(0, 11.5f / 16, -3.2f / 16);
		pose.mulPose(new Matrix4f().rotationX(-0.1f + sway));
		nodes.submitModelPart(front, pose, Glow.now(CLOTH), light, overlay, null);
		// The rune on it lights itself.
		nodes.order(1).submitModelPart(front.getChild("rune"), pose, Glow.now(GLOW), FULL, overlay, null);
		pose.popPose();
		pose.pushPose();
		pose.translate(0, 11 / 16f, 2.4f / 16);
		pose.mulPose(new Matrix4f().rotationX(0.16f - sway));
		nodes.submitModelPart(back, pose, Glow.now(CLOTH), light, overlay, null);
		pose.popPose();

		// Two blades circling, points down.
		for (int i = 0; i < 2; i++) {
			float angle = age * 0.05f + i * (float) Math.PI;
			pose.pushPose();
			pose.translate(Math.cos(angle) * 12 / 16, (6 + Math.sin(age * 0.1f + i * 3) * 1.5f) / 16,
				Math.sin(angle) * 12 / 16);
			pose.mulPose(new Matrix4f().rotationY(-angle).rotateZ((float) Math.PI));
			nodes.submitModelPart(blade, pose, Glow.now(CLOTH), FULL, overlay, null);
			nodes.order(1).submitModelPart(blade.getChild("point"), pose, Glow.now(GLOW), FULL, overlay, null);
			pose.popPose();
		}
		pose.popPose();

		nodes.order(1).submitModelPart(model.head, pose, Glow.now(EYES), FULL, overlay, null);
		nodes.order(1).submitModelPart(model.body, pose, Glow.now(EYES), FULL, overlay, null);
		nodes.order(1).submitModelPart(model.rightArm, pose, Glow.now(EYES), FULL, overlay, null);
		nodes.order(1).submitModelPart(model.leftArm, pose, Glow.now(EYES), FULL, overlay, null);
		nodes.order(1).submitModelPart(model.rightLeg, pose, Glow.now(EYES), FULL, overlay, null);
		nodes.order(1).submitModelPart(model.leftLeg, pose, Glow.now(EYES), FULL, overlay, null);
	}

	private static Identifier id(String name) {
		return Identifier.fromNamespaceAndPath("sbbs", "textures/entity/" + name + ".png");
	}
}
