package dev.sbbs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.monster.slime.SlimeModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.SlimeRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

/**
 * The Emerald Slime's own look: a cut stone for a heart, emeralds grown through its jelly and a
 * little gold crown. Its size, which tells its level, stays the game's. Made for SBBS.
 */
public class EmeraldSlimeModel extends RenderLayer<SlimeRenderState, SlimeModel> {

	public static final Identifier SKIN = id("emerald_slime");
	private static final RenderType EYES = Glow.eyes(id("emerald_slime_eyes"));
	private static final RenderType SOLID = RenderTypes.entityCutout(id("emerald_slime_parts"));
	private static final RenderType GLOW = Glow.eyes(id("emerald_slime_parts"));
	private static final int FULL = 0xF000F0;
	private static final float TURN = (float) (Math.PI * 2);

	private final ModelPart root;

	public EmeraldSlimeModel(RenderLayerParent<SlimeRenderState, SlimeModel> parent) {
		super(parent);
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition top = mesh.getRoot();
		// Emerald, then gold, then what glows: the three bands of the parts texture.
		box(top, "gem", 0, -0.8f, -3.5f, -0.8f, 1.6f, 3.5f, 1.6f);
		box(top, "band", 16, -2, -0.5f, -2, 4, 1, 4);
		box(top, "point", 16, -0.4f, -1.4f, -0.4f, 0.8f, 1.4f, 0.8f);
		box(top, "mote", 32, -0.35f, -0.35f, -0.35f, 0.7f, 0.7f, 0.7f);
		this.root = LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	private static void box(PartDefinition parent, String name, int band, float x, float y, float z,
			float w, float h, float d) {
		parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(0, band).addBox(x, y, z, w, h, d),
			PartPose.ZERO);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, SlimeRenderState state,
			float yRot, float xRot) {
		Nudge.start();
		if (!(state instanceof VoidlingFlag flag) || flag.sbbs$voidling() != VoidlingFlag.EMERALD || state.isInvisible) return;
		float age = state.ageInTicks;
		nodes.order(1).submitModelPart(getParentModel().root(), pose, Glow.now(EYES), FULL, OverlayTexture.NO_OVERLAY, null);

		// The crown, on the top of the jelly.
		place(pose, nodes, "band", 0, 15.6f, 0, 1, new Matrix4f(), light, false);
		for (int x = -1; x <= 1; x += 2) {
			for (int z = -1; z <= 1; z += 2) {
				place(pose, nodes, "point", x * 1.6f, 15.1f, z * 1.6f, 1, new Matrix4f(), light, false);
			}
		}
		place(pose, nodes, "mote", 0, 13.6f, 0, 2, new Matrix4f().rotationY(age * 0.1f).rotateZ(TURN / 8), light, true);
		// Emeralds grown out of its corners and sides.
		for (int x = -1; x <= 1; x += 2) {
			for (int z = -1; z <= 1; z += 2) {
				place(pose, nodes, "gem", x * 3.4f, 16.6f, z * 3.4f, 0.8f,
					new Matrix4f().rotationZ(x * 0.7f).rotateX(-z * 0.7f), light, false);
			}
			place(pose, nodes, "gem", x * 3.8f, 21, 1, 0.9f, new Matrix4f().rotationZ(x * 1.3f), light, false);
		}
		place(pose, nodes, "gem", -1, 19, 3.8f, 1, new Matrix4f().rotationX(-1.4f), light, false);
		// Splinters turning about it.
		for (int i = 0; i < 3; i++) {
			float a = age * 0.06f + i * TURN / 3;
			place(pose, nodes, "mote", (float) Math.cos(a) * 7, 19 + (float) Math.sin(age * 0.11f + i * 2) * 2,
				(float) Math.sin(a) * 7, 1.3f, new Matrix4f().rotationY(-a).rotateZ(TURN / 8), light, true);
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
