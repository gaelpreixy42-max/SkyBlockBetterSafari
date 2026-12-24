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
 * The Voidling Radical, the one that broke its chains: a crest of black crystal, what is left of
 * its shackles hanging from its shoulders, daggers circling it and the void crackling about.
 */
public class RadicalModel extends RenderLayer<EndermanRenderState, EndermanModel<EndermanRenderState>> {

	public static final Identifier SKIN = id("radical");
	private static final int FULL = 0xF000F0;
	private static final float TURN = (float) (Math.PI * 2);

	private record Skin(RenderType eyes, RenderType solid, RenderType glow) {
	}

	private final Skin skin = new Skin(Glow.eyes(id("radical_eyes")), RenderTypes.entityCutout(id("radical_parts")),
		Glow.eyes(id("radical_parts")));
	private final ModelPart root;

	public RadicalModel(RenderLayerParent<EndermanRenderState, EndermanModel<EndermanRenderState>> parent) {
		super(parent);
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition top = mesh.getRoot();
		// Crystal, then iron, then what glows: the three bands of the parts texture.
		box(top, "spike", 0, -0.7f, -4, -0.7f, 1.4f, 4, 1.4f);
		box(top, "plate", 0, -2, -1.2f, -2.4f, 4, 2.4f, 4.8f);
		box(top, "scarf", 0, -1.2f, 0, -0.3f, 2.4f, 6, 0.6f);
		box(top, "link", 16, -0.6f, -0.3f, -0.3f, 1.2f, 0.6f, 0.6f);
		box(top, "cuff", 16, -1.3f, -0.6f, -1.3f, 2.6f, 1.2f, 2.6f);
		box(top, "hilt", 16, -1.2f, -0.4f, -0.4f, 2.4f, 0.8f, 0.8f);
		box(top, "blade", 32, -0.4f, 0, -0.2f, 0.8f, 5, 0.4f);
		box(top, "gem", 32, -0.8f, -0.8f, -0.8f, 1.6f, 1.6f, 1.6f);
		box(top, "bolt", 32, -0.2f, -2, -0.2f, 0.4f, 4, 0.4f);
		this.root = LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	private static void box(PartDefinition parent, String name, int band, float x, float y, float z,
			float w, float h, float d) {
		parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(0, band).addBox(x, y, z, w, h, d),
			PartPose.ZERO);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, EndermanRenderState state,
			float yRot, float xRot) {
		Nudge.start();
		if (SculptModel.has(VoidlingFlag.RADICAL)) return;
		if (!(state instanceof VoidlingFlag flag) || flag.sbbs$voidling() != VoidlingFlag.RADICAL || state.isInvisible) return;
		EndermanModel<EndermanRenderState> model = getParentModel();
		float age = state.ageInTicks;
		Draw draw = new Draw(pose, nodes, root, skin, light);

		for (ModelPart part : new ModelPart[] {model.head, model.body}) {
			nodes.order(1).submitModelPart(part, pose, Glow.now(skin.eyes), FULL, OverlayTexture.NO_OVERLAY, null);
		}

		pose.pushPose();
		model.head.translateAndRotate(pose);
		// A crest from brow to nape, tallest in the middle.
		float[] high = {0.8f, 1.35f, 1.7f, 1.3f, 0.85f};
		for (int i = 0; i < high.length; i++) {
			draw.solid("spike", 0, -7.6f, -3.6f + i * 1.8f, high[i], new Matrix4f().rotationX(-0.25f - i * 0.18f));
		}
		for (int side = -1; side <= 1; side += 2) {
			draw.solid("spike", side * 3.8f, -5, 0.5f, 0.9f, new Matrix4f().rotationZ(side * 1.15f).rotateX(-0.5f));
			draw.glow("gem", side * 4.1f, -3.6f, -2.6f, 0.45f, new Matrix4f());
		}
		pose.popPose();

		pose.pushPose();
		model.body.translateAndRotate(pose);
		draw.glow("gem", 0, 3.5f, -2.4f, 1.2f, new Matrix4f().rotationZ(TURN / 8));
		for (int side = -1; side <= 1; side += 2) {
			draw.solid("plate", side * 5, 0.2f, 0, 1, new Matrix4f().rotationZ(side * 0.35f));
			draw.solid("spike", side * 5.8f, -0.6f, 0, 0.8f, new Matrix4f().rotationZ(side * 0.8f));
			// The broken chains, swinging, a cuff still at the end of each.
			float swing = (float) Math.sin(age * 0.11f + side) * 0.3f;
			for (int i = 0; i < 4; i++) {
				draw.solid("link", side * (6.2f + i * swing * 0.6f), 1.8f + i * 1.15f, i * swing, 1,
					new Matrix4f().rotationZ(TURN / 4).rotateX(i % 2 * TURN / 4));
			}
			draw.solid("cuff", side * (6.2f + 4 * swing * 0.6f), 6.8f, 4 * swing, 1, new Matrix4f().rotationZ(side * 0.3f));
			// A torn scarf streaming behind.
			draw.solid("scarf", side * 1.5f, 0.8f, 2.6f, 1,
				new Matrix4f().rotationX(0.55f + (float) Math.sin(age * 0.13f + side * 2) * 0.2f).rotateZ(side * 0.12f));
		}
		pose.popPose();

		// Three daggers circling it, points down.
		for (int i = 0; i < 3; i++) {
			float a = age * 0.08f + i * TURN / 3;
			float x = (float) Math.cos(a) * 12;
			float z = (float) Math.sin(a) * 12;
			float y = -2 + (float) Math.sin(age * 0.1f + i * 2) * 3;
			draw.solid("hilt", x, y, z, 1, new Matrix4f().rotationY(-a + TURN / 4));
			draw.glow("blade", x, y + 0.3f, z, 1, new Matrix4f().rotationY(-a + TURN / 4));
		}

		// Sparks of the void, leaping somewhere new every few moments.
		int beat = (int) (age / 3);
		for (int i = 0; i < 6; i++) {
			float a = (beat * 2.39f + i * 4.1f) % TURN;
			float y = ((beat * 7 + i * 11) % 34) - 6;
			float r = 5.5f + (beat + i * 3) % 4;
			float x = (float) Math.cos(a) * r;
			float z = (float) Math.sin(a) * r;
			draw.glow("bolt", x, y, z, 0.8f, new Matrix4f().rotationZ(0.7f));
			draw.glow("bolt", x + 1.2f, y + 2.6f, z, 0.6f, new Matrix4f().rotationZ(-0.8f));
		}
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
