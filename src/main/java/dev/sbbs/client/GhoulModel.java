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
 * The Crypt Ghoul's and the Golden Ghoul's own looks, on the zombie's shape: candles, bones and
 * wrappings for the one, a broken crown and coins for the other. Made for SBBS.
 *
 * <p>They come in crowds, so they carry few pieces, and all of them stand clear of the armor the
 * server gives them.
 */
public class GhoulModel extends RenderLayer<ZombieRenderState, ZombieModel<ZombieRenderState>> {

	public static final int KINDS = 2;
	private static final int FULL = 0xF000F0;
	private static final float TURN = (float) (Math.PI * 2);

	private record Skin(RenderType eyes, RenderType solid, RenderType glow) {
	}

	private final Skin[] skins = new Skin[KINDS];
	private final ModelPart root;

	public GhoulModel(RenderLayerParent<ZombieRenderState, ZombieModel<ZombieRenderState>> parent) {
		super(parent);
		for (int i = 0; i < KINDS; i++) {
			String file = "ghoul" + (i + 1);
			skins[i] = new Skin(Glow.eyes(id(file + "_eyes")), RenderTypes.entityCutout(id(file + "_parts")),
				Glow.eyes(id(file + "_parts")));
		}
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition top = mesh.getRoot();
		// Bone or gold, then what is darker, then what glows: the three bands of the parts texture.
		box(top, "spike", 0, -0.6f, -4, -0.6f, 1.2f, 4, 1.2f);
		box(top, "bone", 0, -5, -0.5f, -0.5f, 10, 1, 1);
		box(top, "knob", 0, -0.8f, -0.8f, -0.8f, 1.6f, 1.6f, 1.6f);
		box(top, "band", 0, -4.4f, -0.6f, -4.4f, 8.8f, 1.2f, 8.8f);
		box(top, "coin", 0, -1.2f, -1.2f, -0.25f, 2.4f, 2.4f, 0.5f);
		box(top, "wax", 16, -0.8f, -2.5f, -0.8f, 1.6f, 2.5f, 1.6f);
		box(top, "strip", 16, -0.9f, 0, -0.2f, 1.8f, 6, 0.4f);
		box(top, "sack", 16, -3, -3, -2, 6, 6, 4);
		box(top, "flame", 32, -0.5f, -2, -0.5f, 1, 2, 1);
		box(top, "mote", 32, -0.4f, -0.4f, -0.4f, 0.8f, 0.8f, 0.8f);
		box(top, "gem", 32, -0.8f, -0.8f, -0.4f, 1.6f, 1.6f, 0.8f);
		this.root = LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	private static void box(PartDefinition parent, String name, int band, float x, float y, float z,
			float w, float h, float d) {
		parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(0, band).addBox(x, y, z, w, h, d),
			PartPose.ZERO);
	}

	public static Identifier skin(int kind) {
		return id("ghoul" + kind);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, ZombieRenderState state,
			float yRot, float xRot) {
		Nudge.start();
		if (!(state instanceof VoidlingFlag flag) || state.isInvisible) return;
		int kind = flag.sbbs$voidling() - VoidlingFlag.GHOUL + 1;
		if (kind < 1 || kind > KINDS) return;
		Skin skin = skins[kind - 1];
		ZombieModel<ZombieRenderState> model = getParentModel();
		float age = state.ageInTicks;
		Draw draw = new Draw(pose, nodes, root, skin, light);

		for (ModelPart part : new ModelPart[] {model.head, model.body, model.rightArm, model.leftArm}) {
			nodes.order(1).submitModelPart(part, pose, Glow.now(skin.eyes), FULL, OverlayTexture.NO_OVERLAY, null);
		}
		if (kind == 1) crypt(model, pose, draw, age);
		else golden(model, pose, draw, age);
	}

	private void crypt(ZombieModel<ZombieRenderState> model, PoseStack pose, Draw draw, float age) {
		pose.pushPose();
		model.head.translateAndRotate(pose);
		// A candle left to burn on its skull, its wax run down the side.
		draw.solid("wax", 1.5f, -8, 0, 1.2f, new Matrix4f().rotationZ(0.12f));
		draw.glow("flame", 1.9f, -11, 0, 1 + (float) Math.sin(age * 0.6f) * 0.2f, new Matrix4f());
		draw.solid("strip", -4.3f, -6.5f, 1, 0.8f, new Matrix4f().rotationY(TURN / 4));
		pose.popPose();

		pose.pushPose();
		model.body.translateAndRotate(pose);
		// Bones bound crosswise to its back.
		for (int side = -1; side <= 1; side += 2) {
			Matrix4f cross = new Matrix4f().rotationZ(side * 0.75f);
			draw.solid("bone", 0, 5, 3.8f, 1.2f, cross);
			draw.solid("knob", side * 4.5f, 5 + side * side * 4.2f, 3.8f, 1.3f, cross);
			draw.solid("knob", -side * 4.5f, 0.8f, 3.8f, 1.3f, cross);
			draw.solid("spike", side * 5.5f, -0.5f, 0, 0.9f, new Matrix4f().rotationZ(side * 0.6f));
		}
		pose.popPose();

		// Wrappings coming loose from its arms.
		for (int side = -1; side <= 1; side += 2) {
			pose.pushPose();
			(side < 0 ? model.rightArm : model.leftArm).translateAndRotate(pose);
			draw.solid("strip", side * 1, 7, 2.6f, 1, new Matrix4f()
				.rotationX(1.3f + (float) Math.sin(age * 0.12f + side) * 0.25f));
			pose.popPose();
		}
		motes(draw, age, 4);
	}

	private void golden(ZombieModel<ZombieRenderState> model, PoseStack pose, Draw draw, float age) {
		pose.pushPose();
		model.head.translateAndRotate(pose);
		// A crown, one point of it snapped.
		draw.solid("band", 0, -8.2f, 0, 1, new Matrix4f());
		for (int i = 0; i < 8; i++) {
			float a = i * TURN / 8;
			float tall = i == 3 ? 0.35f : i % 2 == 0 ? 0.95f : 0.65f;
			draw.solid("spike", (float) Math.sin(a) * 3.9f, -8.5f, (float) Math.cos(a) * 3.9f, tall, new Matrix4f());
		}
		draw.glow("gem", 0, -8.2f, -4.6f, 1, new Matrix4f().rotationZ(TURN / 8));
		pose.popPose();

		pose.pushPose();
		model.body.translateAndRotate(pose);
		// Its hoard on its back.
		draw.solid("sack", 0, 6, 5.2f, 1, new Matrix4f().rotationZ(0.1f));
		draw.solid("coin", -1, 2.4f, 5, 1, new Matrix4f().rotationZ(0.4f));
		draw.solid("coin", 1.4f, 2.8f, 6, 0.9f, new Matrix4f().rotationZ(-0.5f));
		for (int side = -1; side <= 1; side += 2) {
			draw.solid("spike", side * 5.8f, -0.3f, 0, 1.1f, new Matrix4f().rotationZ(side * 0.55f));
			draw.solid("spike", side * 7, 0.8f, 0, 0.7f, new Matrix4f().rotationZ(side * 1.1f));
		}
		pose.popPose();

		// Coins turning about it.
		for (int i = 0; i < 4; i++) {
			float a = age * 0.06f + i * TURN / 4;
			draw.glow("coin", (float) Math.cos(a) * 11, 10 + (float) Math.sin(age * 0.1f + i * 1.7f) * 2.5f,
				(float) Math.sin(a) * 11, 0.9f, new Matrix4f().rotationY(age * 0.2f + i));
		}
		motes(draw, age, 4);
	}

	private void motes(Draw draw, float age, int count) {
		for (int i = 0; i < count; i++) {
			float up = (age * (0.012f + (i % 3) * 0.004f) + i * 0.27f) % 1;
			float a = i * 2.4f + age * 0.02f;
			draw.glow("mote", (float) Math.cos(a) * 7, 22 - up * 22, (float) Math.sin(a) * 7, 1.1f * (1 - up),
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
