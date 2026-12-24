package dev.sbbs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.monster.blaze.BlazeModel;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

/**
 * Ashfang, a column of blazes under one name: each burnt to a grey crust with plates of ash about
 * it, and the topmost crowned, with horns and a jaw of long fangs.
 */
public class AshfangModel extends RenderLayer<LivingEntityRenderState, BlazeModel> {

	private static final int FULL = 0xF000F0;
	private static final float TURN = (float) (Math.PI * 2);

	private record Skin(RenderType eyes, RenderType solid, RenderType glow) {
	}

	private static Skin skinOf(String file) {
		return new Skin(Glow.eyes(id(file + "_eyes")), RenderTypes.entityCutout(id(file + "_parts")),
			Glow.eyes(id(file + "_parts")));
	}

	private static void box(PartDefinition parent, String name, int band, float x, float y, float z,
			float w, float h, float d) {
		parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(0, band).addBox(x, y, z, w, h, d),
			PartPose.ZERO);
	}

	private final Skin ash = skinOf("ashfang");
	private final ModelPart root;

	public AshfangModel(RenderLayerParent<LivingEntityRenderState, BlazeModel> parent) {
		super(parent);
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition top = mesh.getRoot();
		// Ash, then bone, then fire: the three bands of the parts texture.
		box(top, "plate", 0, -2.5f, -2, -0.6f, 5, 4, 1.2f);
		box(top, "horn", 0, -1.2f, -4, -1.2f, 2.4f, 4, 2.4f);
		box(top, "tip", 0, -0.6f, -4, -0.6f, 1.2f, 4, 1.2f);
		box(top, "jaw", 0, -4.6f, 0, -4.6f, 9.2f, 1.4f, 5);
		box(top, "fang", 16, -0.45f, 0, -0.45f, 0.9f, 3, 0.9f);
		box(top, "spike", 16, -0.35f, -4, -0.35f, 0.7f, 4, 0.7f);
		box(top, "core", 32, -1.4f, -1.4f, -1.4f, 2.8f, 2.8f, 2.8f);
		box(top, "flame", 32, -0.6f, -3, -0.6f, 1.2f, 3, 1.2f);
		box(top, "ember", 32, -0.4f, -0.4f, -0.4f, 0.8f, 0.8f, 0.8f);
		this.root = LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	public static Identifier skin() {
		return id("ashfang");
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, LivingEntityRenderState state,
			float yRot, float xRot) {
		Nudge.start();
		if (!(state instanceof VoidlingFlag flag) || state.isInvisible) return;
		int kind = flag.sbbs$voidling();
		if (kind != VoidlingFlag.ASHFANG && kind != VoidlingFlag.ASHFANG_CROWN) return;
		ModelPart blaze = getParentModel().root();
		float age = state.ageInTicks;
		Draw draw = new Draw(pose, nodes, root, ash, light);

		nodes.order(1).submitModelPart(blaze.getChild("head"), pose, Glow.now(ash.eyes), FULL, OverlayTexture.NO_OVERLAY, null);
		for (int i = 0; i < 12; i++) {
			nodes.order(1).submitModelPart(blaze.getChild("part" + i), pose, Glow.now(ash.eyes), FULL, OverlayTexture.NO_OVERLAY,
				null);
		}

		// Plates of crust drifting round its middle, embers between them.
		for (int i = 0; i < 4; i++) {
			float a = -age * 0.03f + i * TURN / 4;
			float y = 12 + (float) Math.sin(age * 0.08f + i * 1.6f) * 1.5f;
			draw.solid("plate", (float) Math.sin(a) * 7.5f, y, (float) Math.cos(a) * 7.5f, 1,
				new Matrix4f().rotationY(a).rotateX(-0.2f));
			draw.glow("ember", (float) Math.sin(a + TURN / 8) * 8, y - 2, (float) Math.cos(a + TURN / 8) * 8, 1.6f, new Matrix4f());
		}

		if (kind == VoidlingFlag.ASHFANG_CROWN) {
			pose.pushPose();
			blaze.getChild("head").translateAndRotate(pose);
			crown(draw, age);
			pose.popPose();
		}

		for (int i = 0; i < 6; i++) {
			float up = (age * (0.012f + (i % 3) * 0.004f) + i * 0.173f) % 1;
			float a = i * 2.4f + age * 0.02f;
			draw.glow("ember", (float) Math.cos(a) * 9, 22 - up * 30, (float) Math.sin(a) * 9, 1.4f * (1 - up),
				new Matrix4f().rotationY(-a));
		}
	}

	private void crown(Draw draw, float age) {
		for (int side = -1; side <= 1; side += 2) {
			draw.solid("horn", side * 3.6f, -3.4f, 0, 1, new Matrix4f().rotationZ(side * 0.85f));
			draw.solid("tip", side * 6.4f, -6, 0, 1, new Matrix4f().rotationZ(side * 0.15f));
			// Two great fangs, and lesser ones between.
			draw.solid("fang", side * 2.8f, -1, -4.6f, 1.35f, new Matrix4f().rotationZ(side * 0.12f));
			draw.solid("fang", side * 1, -1, -4.5f, 0.6f, new Matrix4f());
		}
		float chew = (float) Math.sin(age * 0.11f) * 0.08f + 0.08f;
		draw.solid("jaw", 0, 1, 0, 1, new Matrix4f().rotationX(chew));
		for (int i = -2; i <= 2; i++) {
			draw.solid("spike", i * 1.7f, -8, -2.5f + Math.abs(i) * 0.6f, 1 - Math.abs(i) * 0.14f,
				new Matrix4f().rotationZ(i * 0.18f));
			draw.glow("flame", i * 1.5f, -8.5f, 2, 1 + (float) Math.sin(age * 0.45f + i * 2) * 0.35f,
				new Matrix4f().rotationZ(i * 0.15f));
		}
		draw.glow("core", 0, -9.5f, -0.5f, 0.6f + (float) Math.sin(age * 0.2f) * 0.1f, new Matrix4f().rotationY(age * 0.08f));
	}

	private record Draw(PoseStack pose, SubmitNodeCollector nodes, ModelPart root, Skin skin, int light) {

		void solid(String name, float x, float y, float z, float scale, Matrix4f turn) {
			place(name, x, y, z, scale, turn, false);
		}

		void glow(String name, float x, float y, float z, float scale, Matrix4f turn) {
			place(name, x, y, z, scale, turn, true);
		}

		private void place(String name, float x, float y, float z, float scale, Matrix4f turn, boolean glow) {
			ModelPart part = root.getChild(name);
			pose.pushPose();
			pose.translate(x / 16, y / 16, z / 16);
			pose.mulPose(turn);
			pose.scale(scale, scale, scale);
			Nudge.apart(pose);
			nodes.submitModelPart(part, pose, Glow.now(skin.solid), glow ? FULL : light, OverlayTexture.NO_OVERLAY, null);
			if (glow) nodes.order(1).submitModelPart(part, pose, Glow.now(skin.glow), FULL, OverlayTexture.NO_OVERLAY, null);
			pose.popPose();
		}
	}

	private static Identifier id(String name) {
		return Identifier.fromNamespaceAndPath("sbbs", "textures/entity/" + name + ".png");
	}
}
