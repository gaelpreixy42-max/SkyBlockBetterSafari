package dev.sbbs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.monster.zombie.ZombieModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

/**
 * The Lapis Zombie's own look, on the zombie's shape: the stone of the Deep Caverns grown out of it
 * in lapis crystals. Made for SBBS.
 *
 * <p>They come in crowds, so they carry few pieces, all of them clear of the armor and of the block
 * the server puts about the head.
 */
public class LapisModel extends RenderLayer<ZombieRenderState, ZombieModel<ZombieRenderState>> {

	public static final Identifier SKIN = id("lapis_zombie");
	private static final RenderType EYES = Glow.eyes(id("lapis_zombie_eyes"));
	private static final RenderType SOLID = RenderTypes.entityCutout(id("lapis_zombie_parts"));
	private static final RenderType GLOW = Glow.eyes(id("lapis_zombie_parts"));
	private static final int FULL = 0xF000F0;
	private static final float TURN = (float) (Math.PI * 2);

	private final ModelPart root;

	public LapisModel(RenderLayerParent<ZombieRenderState, ZombieModel<ZombieRenderState>> parent) {
		super(parent);
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition top = mesh.getRoot();
		// Lapis, then rock, then what glows: the three bands of the parts texture.
		box(top, "crystal", 0, -1, -5, -1, 2, 5, 2);
		box(top, "rock", 16, -1.8f, -1, -1.8f, 3.6f, 2, 3.6f);
		box(top, "heart", 32, -0.8f, -0.8f, -0.8f, 1.6f, 1.6f, 1.6f);
		box(top, "mote", 32, -0.35f, -0.35f, -0.35f, 0.7f, 0.7f, 0.7f);
		this.root = LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	private static void box(PartDefinition parent, String name, int band, float x, float y, float z,
			float w, float h, float d) {
		parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(0, band).addBox(x, y, z, w, h, d),
			PartPose.ZERO);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, ZombieRenderState state,
			float yRot, float xRot) {
		Nudge.start();
		if (!(state instanceof VoidlingFlag flag) || flag.sbbs$voidling() != VoidlingFlag.LAPIS || state.isInvisible) return;
		ZombieModel<ZombieRenderState> model = getParentModel();
		float age = state.ageInTicks;

		for (ModelPart part : new ModelPart[] {model.head, model.body, model.rightArm, model.leftArm}) {
			nodes.order(1).submitModelPart(part, pose, Glow.now(EYES), FULL, OverlayTexture.NO_OVERLAY, null);
		}

		pose.pushPose();
		model.head.translateAndRotate(pose);
		// Crystals broken out of the skull.
		place(pose, nodes, "crystal", 0, -9.5f, 0.5f, 1.2f, new Matrix4f().rotationX(-0.15f), light, false);
		place(pose, nodes, "crystal", -3.5f, -9, 1, 0.8f, new Matrix4f().rotationZ(-0.55f), light, false);
		place(pose, nodes, "crystal", 3.5f, -9, -0.5f, 0.9f, new Matrix4f().rotationZ(0.5f), light, false);
		pose.popPose();

		pose.pushPose();
		model.body.translateAndRotate(pose);
		// A cluster on each shoulder and another down the back.
		for (int side = -1; side <= 1; side += 2) {
			place(pose, nodes, "rock", side * 5.5f, -0.8f, 0, 1.1f, new Matrix4f().rotationZ(side * 0.25f), light, false);
			place(pose, nodes, "crystal", side * 5.5f, -1.2f, 0, 1.1f, new Matrix4f().rotationZ(side * 0.45f), light, false);
			place(pose, nodes, "crystal", side * 7, -0.5f, 1.2f, 0.7f, new Matrix4f().rotationZ(side * 1), light, false);
			place(pose, nodes, "crystal", side * 2, 4, 3.2f, 0.9f,
				new Matrix4f().rotationZ(side * 0.5f).rotateX(-1.1f), light, false);
		}
		place(pose, nodes, "rock", 0, 4.5f, 3.2f, 1.2f, new Matrix4f().rotationX(TURN / 4), light, false);
		place(pose, nodes, "heart", 0, 4.5f, 4.8f, 1.2f, new Matrix4f().rotationZ(TURN / 8), light, true);
		pose.popPose();

		// Splinters turning about it, and dust falling.
		for (int i = 0; i < 3; i++) {
			float a = age * 0.05f + i * TURN / 3;
			place(pose, nodes, "crystal", (float) Math.cos(a) * 11, 9 + (float) Math.sin(age * 0.1f + i * 2) * 2,
				(float) Math.sin(a) * 11, 0.45f, new Matrix4f().rotationY(age * 0.12f + i).rotateZ(0.35f), light, true);
			float up = (age * 0.014f + i * 0.33f) % 1;
			place(pose, nodes, "mote", (float) Math.cos(i * 2.4f) * 7, up * 22, (float) Math.sin(i * 2.4f) * 7,
				1.2f * (1 - up), new Matrix4f(), light, true);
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
