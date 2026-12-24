package dev.sbbs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

/**
 * The miners of the Deep Caverns, zombie and skeleton both: a lamp on the head, a pick across the
 * back and a lantern at the hip. Made for SBBS.
 *
 * <p>The server puts a block of diamond on their heads and diamond armor on the rest, so every
 * piece stands clear of both, and none goes near the sword or the bow.
 */
public class MinerModel<S extends HumanoidRenderState, M extends HumanoidModel<S>> extends RenderLayer<S, M> {

	public static final Identifier ZOMBIE_SKIN = id("miner_zombie");
	public static final Identifier SKELETON_SKIN = id("miner_skeleton");
	private static final RenderType SOLID = RenderTypes.entityCutout(id("miner_parts"));
	private static final RenderType GLOW = Glow.eyes(id("miner_parts"));
	private static final int FULL = 0xF000F0;
	private static final float TURN = (float) (Math.PI * 2);

	private final RenderType eyes;
	private final boolean skeleton;
	private final ModelPart root;

	public MinerModel(RenderLayerParent<S, M> parent, boolean skeleton) {
		super(parent);
		this.skeleton = skeleton;
		this.eyes = Glow.eyes(id(skeleton ? "miner_skeleton_eyes" : "miner_zombie_eyes"));
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition top = mesh.getRoot();
		// Iron, then wood, then the light: the three bands of the parts texture.
		box(top, "case", 0, -2, -1.5f, -1.5f, 4, 3, 3);
		box(top, "blade", 0, -5.5f, -0.8f, -0.8f, 11, 1.6f, 1.6f);
		box(top, "tooth", 0, -0.6f, 0, -0.6f, 1.2f, 2.4f, 1.2f);
		box(top, "cap", 0, -1.4f, -0.5f, -1.4f, 2.8f, 1, 2.8f);
		box(top, "handle", 16, -0.6f, -7, -0.6f, 1.2f, 14, 1.2f);
		box(top, "sack", 16, -2.5f, -3, -1.5f, 5, 6, 3);
		box(top, "lens", 32, -1.2f, -1, -0.4f, 2.4f, 2, 0.8f);
		box(top, "flame", 32, -0.9f, -1.3f, -0.9f, 1.8f, 2.6f, 1.8f);
		box(top, "mote", 32, -0.35f, -0.35f, -0.35f, 0.7f, 0.7f, 0.7f);
		this.root = LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	private static void box(PartDefinition parent, String name, int band, float x, float y, float z,
			float w, float h, float d) {
		parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(0, band).addBox(x, y, z, w, h, d),
			PartPose.ZERO);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, S state, float yRot, float xRot) {
		Nudge.start();
		if (!(state instanceof VoidlingFlag flag) || flag.sbbs$voidling() != VoidlingFlag.MINER || state.isInvisible) return;
		M model = getParentModel();
		float age = state.ageInTicks;

		nodes.order(1).submitModelPart(model.head, pose, Glow.now(eyes), FULL, OverlayTexture.NO_OVERLAY, null);

		// The lamp, above whatever is on the head.
		pose.pushPose();
		model.head.translateAndRotate(pose);
		place(pose, nodes, "case", 0, -10.5f, -3, 1, new Matrix4f(), light, false);
		place(pose, nodes, "lens", 0, -10.5f, -4.9f, 1, new Matrix4f(), light, true);
		pose.popPose();

		pose.pushPose();
		model.body.translateAndRotate(pose);
		// A pick slung across the back.
		Matrix4f slung = new Matrix4f().rotationZ(0.75f);
		place(pose, nodes, "handle", 0, 6, 4.2f, 1, slung, light, false);
		place(pose, nodes, "blade", 4.6f, 1.1f, 4.2f, 1, slung, light, false);
		for (int side = -1; side <= 1; side += 2) {
			place(pose, nodes, "tooth", 4.6f + side * 3.6f, 1.1f + side * 3.4f, 4.2f, 1,
				new Matrix4f().rotationZ(0.75f + side * 0.3f), light, false);
		}
		if (skeleton) place(pose, nodes, "sack", -1.5f, 7, 4.6f, 1, new Matrix4f().rotationZ(-0.12f), light, false);
		// A lantern swinging at the hip.
		float swing = (float) Math.sin(age * 0.15f) * 0.15f;
		place(pose, nodes, "cap", 5, 9.6f, 2, 0.9f, new Matrix4f().rotationZ(swing), light, false);
		place(pose, nodes, "flame", 5, 11.3f, 2, 1, new Matrix4f().rotationZ(swing), light, true);
		place(pose, nodes, "cap", 5, 13, 2, 0.9f, new Matrix4f().rotationZ(swing), light, false);
		pose.popPose();

		// Glints of the dust about them.
		for (int i = 0; i < 3; i++) {
			float up = (age * 0.012f + i * 0.33f) % 1;
			float a = i * TURN / 3 + age * 0.02f;
			place(pose, nodes, "mote", (float) Math.cos(a) * 8, 22 - up * 20, (float) Math.sin(a) * 8, 1.2f * (1 - up),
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
