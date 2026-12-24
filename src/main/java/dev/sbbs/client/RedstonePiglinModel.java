package dev.sbbs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.monster.piglin.ZombifiedPiglinModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.ZombifiedPiglinRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

/**
 * The Redstone Piglin's own look, on the zombified piglin's shape: powered by the ore of the Deep
 * Caverns, with a torch of it on its back and ore broken out of its shoulders. Made for SBBS.
 *
 * <p>They come in crowds, so they carry few pieces, and nothing stands by the hands and the sword.
 */
public class RedstonePiglinModel extends RenderLayer<ZombifiedPiglinRenderState, ZombifiedPiglinModel> {

	public static final Identifier SKIN = id("redstone_piglin");
	private static final RenderType EYES = Glow.eyes(id("redstone_piglin_eyes"));
	private static final RenderType SOLID = RenderTypes.entityCutout(id("redstone_piglin_parts"));
	private static final RenderType GLOW = Glow.eyes(id("redstone_piglin_parts"));
	private static final int FULL = 0xF000F0;
	private static final float TURN = (float) (Math.PI * 2);

	private final ModelPart root;

	public RedstonePiglinModel(RenderLayerParent<ZombifiedPiglinRenderState, ZombifiedPiglinModel> parent) {
		super(parent);
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition top = mesh.getRoot();
		// Ore, then wood, then what glows: the three bands of the parts texture.
		box(top, "shard", 0, -1, -4, -1, 2, 4, 2);
		box(top, "ore", 0, -1.8f, -1.8f, -1.8f, 3.6f, 3.6f, 3.6f);
		box(top, "stick", 16, -0.7f, -7, -0.7f, 1.4f, 7, 1.4f);
		box(top, "ember", 32, -1, -1.6f, -1, 2, 1.6f, 2);
		box(top, "mote", 32, -0.35f, -0.35f, -0.35f, 0.7f, 0.7f, 0.7f);
		this.root = LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	private static void box(PartDefinition parent, String name, int band, float x, float y, float z,
			float w, float h, float d) {
		parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(0, band).addBox(x, y, z, w, h, d),
			PartPose.ZERO);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, ZombifiedPiglinRenderState state,
			float yRot, float xRot) {
		Nudge.start();
		if (!(state instanceof VoidlingFlag flag) || flag.sbbs$voidling() != VoidlingFlag.REDSTONE || state.isInvisible) return;
		ZombifiedPiglinModel model = getParentModel();
		float age = state.ageInTicks;
		// The torch beats like a signal.
		float pulse = 1 + (float) Math.sin(age * 0.4f) * 0.15f;

		for (ModelPart part : new ModelPart[] {model.head, model.body, model.rightArm, model.leftArm, model.rightLeg,
				model.leftLeg}) {
			nodes.order(1).submitModelPart(part, pose, Glow.now(EYES), FULL, OverlayTexture.NO_OVERLAY, null);
		}

		pose.pushPose();
		model.head.translateAndRotate(pose);
		for (int i = 0; i < 3; i++) {
			place(pose, nodes, "shard", 0, -7.8f, -2 + i * 2.5f, 0.9f - i * 0.1f, new Matrix4f().rotationX(-0.4f - i * 0.2f),
				light, false);
		}
		pose.popPose();

		pose.pushPose();
		model.body.translateAndRotate(pose);
		for (int side = -1; side <= 1; side += 2) {
			place(pose, nodes, "ore", side * 5.5f, -0.5f, 0, 1, new Matrix4f().rotationZ(side * 0.5f).rotateY(0.6f), light, false);
			place(pose, nodes, "shard", side * 6.2f, -1.6f, 0, 0.8f, new Matrix4f().rotationZ(side * 0.7f), light, false);
		}
		// A torch slung across its back.
		Matrix4f slung = new Matrix4f().rotationZ(0.5f).rotateX(-0.15f);
		place(pose, nodes, "stick", -2, 9, 3.4f, 1.6f, slung, light, false);
		place(pose, nodes, "ember", 3.4f, -0.8f, 4.9f, 1.3f * pulse, slung, light, true);
		pose.popPose();

		// Dust of redstone rising about it.
		for (int i = 0; i < 6; i++) {
			float up = (age * (0.012f + (i % 3) * 0.004f) + i * 0.17f) % 1;
			float a = i * 2.4f + age * 0.02f;
			place(pose, nodes, "mote", (float) Math.cos(a) * 7, 23 - up * 20, (float) Math.sin(a) * 7, 1.3f * (1 - up),
				new Matrix4f().rotationY(-a), light, true);
		}
	}

	private void place(PoseStack pose, SubmitNodeCollector nodes, String name, float x, float y, float z, float scale,
			Matrix4f turn, int light, boolean glow) {
		ModelPart part = root.getChild(name);
		pose.pushPose();
		pose.translate(x / 16, y / 16, z / 16);
		pose.mulPose(turn);
		pose.scale(scale, scale, scale);
		Nudge.apart(pose);
		nodes.submitModelPart(part, pose, Glow.now(SOLID), glow ? FULL : light, OverlayTexture.NO_OVERLAY, null);
		if (glow) nodes.order(1).submitModelPart(part, pose, Glow.now(GLOW), FULL, OverlayTexture.NO_OVERLAY, null);
		pose.popPose();
	}

	private static Identifier id(String name) {
		return Identifier.fromNamespaceAndPath("sbbs", "textures/entity/" + name + ".png");
	}
}
