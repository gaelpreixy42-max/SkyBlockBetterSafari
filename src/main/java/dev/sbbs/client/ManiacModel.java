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
 * The Voidling Maniac, gone mad with the void: crooked horns, a jaw that will not stop
 * chattering, long blades for fingers and knives stuck in its own back.
 */
public class ManiacModel extends RenderLayer<EndermanRenderState, EndermanModel<EndermanRenderState>> {

	public static final Identifier SKIN = id("maniac");
	private static final int FULL = 0xF000F0;
	private static final float TURN = (float) (Math.PI * 2);

	private record Skin(RenderType eyes, RenderType solid, RenderType glow) {
	}

	private final Skin skin = new Skin(Glow.eyes(id("maniac_eyes")), RenderTypes.entityCutout(id("maniac_parts")),
		Glow.eyes(id("maniac_parts")));
	private final ModelPart root;

	public ManiacModel(RenderLayerParent<EndermanRenderState, EndermanModel<EndermanRenderState>> parent) {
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
		if (SculptModel.has(VoidlingFlag.MANIAC)) return;
		if (!(state instanceof VoidlingFlag flag) || flag.sbbs$voidling() != VoidlingFlag.MANIAC || state.isInvisible) return;
		EndermanModel<EndermanRenderState> model = getParentModel();
		float age = state.ageInTicks;
		Draw draw = new Draw(pose, nodes, root, skin, light);

		for (ModelPart part : new ModelPart[] {model.head, model.body}) {
			nodes.order(1).submitModelPart(part, pose, Glow.now(skin.eyes), FULL, OverlayTexture.NO_OVERLAY, null);
		}

		pose.pushPose();
		model.head.translateAndRotate(pose);
		// One horn whole and curling, the other snapped short.
		draw.solid("spike", -3.4f, -7, 0, 1.3f, new Matrix4f().rotationZ(-0.6f));
		draw.solid("spike", -6.2f, -10.8f, 0, 0.9f, new Matrix4f().rotationZ(0.35f));
		draw.solid("spike", -5, -13.6f, 0, 0.55f, new Matrix4f().rotationZ(1.2f));
		draw.solid("spike", 3.4f, -7, 0, 0.9f, new Matrix4f().rotationZ(0.75f));
		// The jaw, chattering in fits.
		float fit = Math.max(0, (float) Math.sin(age * 0.07f));
		float open = 1.2f + Math.abs((float) Math.sin(age * 1.4f)) * fit * 1.6f;
		draw.solid("plate", 0, open, -2.4f, 1.5f, new Matrix4f().scaling(1, 0.5f, 0.7f));
		for (int i = -2; i <= 2; i++) {
			draw.solid("cuff", i * 1.3f, open - 1, -4.2f, 0.32f, new Matrix4f().rotationZ(TURN / 8));
		}
		pose.popPose();

		pose.pushPose();
		model.body.translateAndRotate(pose);
		// Knives left standing in its own back.
		float[][] stuck = {{-2.5f, 2, -0.5f}, {2, 4, 0.4f}, {-0.5f, 8, 0.15f}};
		for (float[] one : stuck) {
			Matrix4f out = new Matrix4f().rotationZ(one[2]).rotateX(-TURN / 4);
			draw.glow("blade", one[0], one[1], 2, 0.9f, out);
			draw.solid("hilt", one[0], one[1], 6.4f, 0.9f, new Matrix4f().rotationZ(one[2]));
		}
		// Bones strapped over its shoulders.
		for (int side = -1; side <= 1; side += 2) {
			draw.solid("cuff", side * 4.8f, 0.6f, 0, 1.4f, new Matrix4f().rotationZ(side * 0.4f));
			draw.solid("spike", side * 5.6f, -0.4f, 0, 0.7f, new Matrix4f().rotationZ(side * 0.7f));
			draw.solid("scarf", side * 2, 9, -2, 0.8f,
				new Matrix4f().rotationX(-0.15f + (float) Math.sin(age * 0.2f + side) * 0.18f).rotateZ(side * 0.2f));
		}
		pose.popPose();

		for (int side = -1; side <= 1; side += 2) {
			pose.pushPose();
			boolean posed = EndermanPose.applies(state);
			EndermanPose.Pose held = posed ? EndermanPose.of(state) : null;
			ModelPart arm = side < 0 ? model.rightArm : model.leftArm;
			pose.translate(arm.x / 16, arm.y / 16, arm.z / 16);
			EndermanPose.Limb limb = posed ? side < 0 ? held.rightArm() : held.leftArm()
				: new EndermanPose.Limb(arm.xRot, arm.zRot, 0);
			pose.mulPose(new Matrix4f().rotationZYX(limb.spread(), 0, limb.swing()));
			pose.translate(0, 13f / 16, 0);
			pose.mulPose(new Matrix4f().rotationX(limb.bend()));
			for (int i = -1; i <= 1; i++) {
				draw.glow("blade", i * 0.9f, 13, 0, 1.3f, new Matrix4f().rotationZ(-i * 0.22f).rotateX(-0.35f));
			}
			pose.popPose();
		}

		// Knives it juggles about itself, tumbling end over end.
		for (int i = 0; i < 4; i++) {
			float t = age * 0.16f + i * TURN / 4;
			float x = (float) Math.cos(t) * 13;
			float y = -6 + (float) Math.sin(t * 2) * 4;
			float z = (float) Math.sin(t) * 6 - 3;
			Matrix4f spin = new Matrix4f().rotationZ(age * 0.5f + i);
			draw.glow("blade", x, y, z, 0.9f, spin);
			draw.solid("hilt", x, y, z, 0.9f, spin);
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
