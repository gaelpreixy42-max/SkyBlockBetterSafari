package dev.sbbs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

/**
 * The two characters among the Crimson Isle's minibosses, on the player's shape: the Mage Outlaw,
 * hatted, with a grimoire and shards of its magic about it, and Barbarian Duke X, horned, with a
 * fur mantle, a war banner and a great axe on its back.
 */
public class OutlawModel extends RenderLayer<AvatarRenderState, PlayerModel> {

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

	private final Skin mage = skinOf("outlaw");
	private final Skin duke = skinOf("duke");
	private final ModelPart root;

	public OutlawModel(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition top = mesh.getRoot();
		// Cloth, then leather or bone, then what glows: the three bands of the parts textures.
		box(top, "brim", 0, -6.5f, -0.5f, -6.5f, 13, 1, 13);
		box(top, "crown", 0, -3.5f, -3, -3.5f, 7, 3, 7);
		box(top, "peak", 0, -2, -3, -2, 4, 3, 4);
		box(top, "point", 0, -1, -3, -1, 2, 3, 2);
		box(top, "cloak", 0, -4.5f, 0, -0.3f, 9, 9, 0.6f);
		box(top, "tatter", 0, -1.1f, 0, -0.3f, 2.2f, 5, 0.6f);
		box(top, "page", 0, -2.2f, -3, -0.2f, 2.2f, 4, 0.4f);
		box(top, "band", 16, -4.3f, -0.6f, -4.3f, 8.6f, 1.2f, 8.6f);
		box(top, "cover", 16, -2.6f, -3.3f, 0, 2.6f, 4.6f, 0.6f);
		box(top, "horn", 16, -1, -3.5f, -1, 2, 3.5f, 2);
		box(top, "tusk", 16, -0.45f, -2.4f, -0.45f, 0.9f, 2.4f, 0.9f);
		box(top, "haft", 16, -0.6f, -9, -0.6f, 1.2f, 18, 1.2f);
		box(top, "blade", 16, 0, -3.5f, -0.4f, 4.5f, 7, 0.8f);
		box(top, "fur", 0, -1.4f, -1.4f, -1.4f, 2.8f, 2.8f, 2.8f);
		box(top, "shard", 32, -0.6f, -2, -0.6f, 1.2f, 4, 1.2f);
		box(top, "gem", 32, -0.8f, -0.8f, -0.8f, 1.6f, 1.6f, 1.6f);
		box(top, "mote", 32, -0.4f, -0.4f, -0.4f, 0.8f, 0.8f, 0.8f);
		this.root = LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	public static Identifier skin(int kind) {
		return id(kind == VoidlingFlag.MAGE_OUTLAW ? "outlaw" : "duke");
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, AvatarRenderState state,
			float yRot, float xRot) {
		Nudge.start();
		if (!(state instanceof VoidlingFlag flag) || state.isInvisible) return;
		int kind = flag.sbbs$voidling();
		if (kind != VoidlingFlag.MAGE_OUTLAW && kind != VoidlingFlag.BARBARIAN_DUKE) return;
		boolean isMage = kind == VoidlingFlag.MAGE_OUTLAW;
		Skin skin = isMage ? mage : duke;
		PlayerModel model = getParentModel();
		float age = state.ageInTicks;
		Draw draw = new Draw(pose, nodes, root, skin, light);

		for (ModelPart part : new ModelPart[] {model.head, model.body, model.rightArm, model.leftArm, model.rightLeg,
				model.leftLeg}) {
			nodes.order(1).submitModelPart(part, pose, Glow.now(skin.eyes), FULL, OverlayTexture.NO_OVERLAY, null);
		}
		if (isMage) mage(pose, draw, model, age);
		else duke(pose, draw, model, age);
	}

	private void mage(PoseStack pose, Draw draw, PlayerModel model, float age) {
		// A wide hat, its point bent back.
		pose.pushPose();
		model.head.translateAndRotate(pose);
		draw.solid("brim", 0, -8.2f, 0, 1, new Matrix4f().rotationX(-0.08f));
		draw.solid("crown", 0, -8.4f, 0.2f, 1, new Matrix4f().rotationX(-0.12f));
		draw.solid("band", 0, -9.4f, 0.3f, 0.86f, new Matrix4f().rotationX(-0.12f));
		draw.solid("peak", 0, -11, 0.8f, 1, new Matrix4f().rotationX(-0.35f));
		draw.solid("point", 0, -13.4f, 2, 1, new Matrix4f().rotationX(-0.95f));
		draw.glow("gem", 0, -9.6f, -3.4f, 0.8f, new Matrix4f().rotationZ(TURN / 8));
		pose.popPose();

		pose.pushPose();
		model.body.translateAndRotate(pose);
		float lift = 0.2f + (float) Math.sin(age * 0.08f) * 0.08f;
		draw.solid("cloak", 0, 0.5f, 2.6f, 1, new Matrix4f().rotationX(lift));
		for (int i = -1; i <= 1; i++) {
			draw.solid("tatter", i * 3.2f, 0.5f + 9 * (float) Math.cos(lift), 2.6f + 9 * (float) Math.sin(lift),
				i == 0 ? 1.1f : 0.8f, new Matrix4f().rotationX(lift + 0.15f + (float) Math.sin(age * 0.1f + i) * 0.12f));
		}
		pose.popPose();

		// Its grimoire, open and floating at its left, the pages turning.
		pose.pushPose();
		pose.translate(11 / 16f, (8 + (float) Math.sin(age * 0.09f) * 1.2f) / 16f, -3 / 16f);
		pose.mulPose(new Matrix4f().rotationY(0.55f).rotateX(0.5f));
		for (int side = -1; side <= 1; side += 2) {
			Matrix4f half = new Matrix4f().rotationY((side > 0 ? TURN / 2 : 0) + side * 0.35f);
			draw.solid("cover", 0, 0, 0, 1, half);
			draw.solid("page", 0, 0.6f, -side * 0.4f, 1, half);
		}
		float turn = (age * 0.03f) % 1;
		draw.solid("page", 0, 0.6f, -0.9f, 0.95f, new Matrix4f().rotationY(0.3f + turn * (TURN / 2 - 0.6f)));
		draw.glow("mote", 0, -5 - turn * 3, -1, 1.4f * (1 - turn), new Matrix4f());
		pose.popPose();

		// Shards of its magic going round.
		for (int i = 0; i < 4; i++) {
			float a = age * 0.05f + i * TURN / 4;
			draw.glow("shard", (float) Math.cos(a) * 11, 9 + (float) Math.sin(age * 0.11f + i * 1.7f) * 4,
				(float) Math.sin(a) * 11, 0.85f, new Matrix4f().rotationY(-a).rotateZ(0.4f));
		}
	}

	private void duke(PoseStack pose, Draw draw, PlayerModel model, float age) {
		pose.pushPose();
		model.head.translateAndRotate(pose);
		draw.solid("band", 0, -7.4f, 0, 1.05f, new Matrix4f());
		draw.glow("gem", 0, -7.6f, -4.6f, 1, new Matrix4f().rotationZ(TURN / 8));
		for (int side = -1; side <= 1; side += 2) {
			// Horns curving up, tusks from the jaw.
			draw.solid("horn", side * 4.4f, -6.6f, 0, 1, new Matrix4f().rotationZ(side * 1.25f));
			draw.solid("horn", side * 7.4f, -7.8f, 0, 0.72f, new Matrix4f().rotationZ(side * 0.4f));
			draw.solid("tusk", side * 2.6f, -0.8f, -4.4f, 1, new Matrix4f().rotationZ(side * 0.3f));
		}
		pose.popPose();

		pose.pushPose();
		model.body.translateAndRotate(pose);
		// The fur about its shoulders.
		for (int i = -3; i <= 3; i++) {
			draw.solid("fur", i * 1.9f, 0.4f + Math.abs(i % 2) * 0.5f, 1.8f, 1, new Matrix4f().rotationY(i * 0.5f).rotateZ(0.3f));
			if (Math.abs(i) > 1) draw.solid("fur", i * 1.9f, 0.3f, -1.6f, 0.85f, new Matrix4f().rotationZ(i * 0.4f));
		}
		// A war banner torn at the hem.
		float lift = 0.14f + (float) Math.sin(age * 0.08f) * 0.05f;
		draw.solid("cloak", 0, 2, 2.6f, 1, new Matrix4f().rotationX(lift));
		for (int i = -1; i <= 1; i += 2) {
			draw.solid("tatter", i * 2.8f, 2 + 9 * (float) Math.cos(lift), 2.6f + 9 * (float) Math.sin(lift), 1,
				new Matrix4f().rotationX(lift + 0.1f));
		}
		// The great axe slung across its back, two-bladed.
		pose.pushPose();
		pose.translate(0, 5 / 16f, 4.4f / 16f);
		pose.mulPose(new Matrix4f().rotationZ(0.7f));
		draw.solid("haft", 0, 0, 0, 1, new Matrix4f());
		for (int side = -1; side <= 1; side += 2) {
			Matrix4f out = new Matrix4f().rotationY(side > 0 ? 0 : TURN / 2);
			draw.solid("blade", side * 0.5f, -6.5f, 0, 1, out);
			draw.glow("shard", side * 5.4f, -6.5f, 0, 1.3f, new Matrix4f());
		}
		draw.glow("gem", 0, -10, 0, 1.1f, new Matrix4f().rotationZ(TURN / 8));
		pose.popPose();
		pose.popPose();

		for (int i = 0; i < 6; i++) {
			float up = (age * (0.012f + (i % 3) * 0.004f) + i * 0.197f) % 1;
			float a = i * 2.4f + age * 0.02f;
			draw.glow("mote", (float) Math.cos(a) * 9, 23 - up * 20, (float) Math.sin(a) * 9, 1.2f * (1 - up),
				new Matrix4f().rotationY(-a));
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
