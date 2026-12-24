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
 * The Revenant Horror's own looks, one a tier, on the zombie's shape: bone breaking out of it,
 * more at each tier, then chains, skulls, and for the Atoned Horror horns, fire, a bomb on its back
 * and a blast every few seconds. Made for SBBS.
 */
public class RevenantModel extends RenderLayer<ZombieRenderState, ZombieModel<ZombieRenderState>> {

	public static final int TIERS = 5;
	private static final int FULL = 0xF000F0;
	private static final float TURN = (float) (Math.PI * 2);
	/** Ticks from one blast to the next. */
	private static final float BLAST = 70;

	private record Skin(RenderType eyes, RenderType solid, RenderType glow) {
	}

	private final Skin[] skins = new Skin[TIERS];
	private final ModelPart root;

	public RevenantModel(RenderLayerParent<ZombieRenderState, ZombieModel<ZombieRenderState>> parent) {
		super(parent);
		for (int i = 0; i < TIERS; i++) {
			String file = "revenant" + (i + 1);
			skins[i] = new Skin(Glow.eyes(id(file + "_eyes")), RenderTypes.entityCutout(id(file + "_parts")),
				Glow.eyes(id(file + "_parts")));
		}
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition top = mesh.getRoot();
		// Bone, then dark iron, then what glows: the three bands of the parts texture.
		box(top, "spike", 0, -0.8f, -6, -0.8f, 1.6f, 6, 1.6f);
		box(top, "tip", 0, -0.4f, -9, -0.4f, 0.8f, 3, 0.8f);
		box(top, "rib", 0, 0, -0.5f, -0.5f, 4.5f, 1, 1);
		box(top, "rib_end", 0, 3.5f, -0.5f, -2, 1, 1, 1.5f);
		box(top, "vertebra", 0, -1.2f, -0.8f, -0.8f, 2.4f, 1.6f, 1.6f);
		box(top, "skull", 0, -2.5f, -2.5f, -2.5f, 5, 5, 5);
		box(top, "socket", 16, -0.6f, -0.6f, -0.3f, 1.2f, 1.2f, 0.6f);
		box(top, "link", 16, -1, -0.4f, -0.4f, 2, 0.8f, 0.8f);
		box(top, "bomb", 16, -3, -3, -3, 6, 6, 6);
		box(top, "stone", 16, -4, -10, -0.8f, 8, 10, 1.6f);
		box(top, "stone_top", 16, -3, -12, -0.8f, 6, 2, 1.6f);
		box(top, "bar", 16, -0.5f, -8, -0.3f, 1, 8, 0.6f);
		box(top, "arm_bar", 16, -2.5f, -6.5f, -0.3f, 5, 1, 0.6f);
		box(top, "mote", 32, -0.4f, -0.4f, -0.4f, 0.8f, 0.8f, 0.8f);
		box(top, "core", 32, -1.5f, -1.5f, -1.5f, 3, 3, 3);
		box(top, "flame", 32, -0.6f, -3, -0.6f, 1.2f, 3, 1.2f);
		box(top, "crack", 32, -0.3f, -4, -0.3f, 0.6f, 4, 0.6f);
		this.root = LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	private static void box(PartDefinition parent, String name, int band, float x, float y, float z,
			float w, float h, float d) {
		parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(0, band).addBox(x, y, z, w, h, d),
			PartPose.ZERO);
	}

	public static Identifier skin(int tier) {
		return id("revenant" + tier);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, ZombieRenderState state,
			float yRot, float xRot) {
		Nudge.start();
		if (!(state instanceof VoidlingFlag flag) || state.isInvisible) return;
		int tier = flag.sbbs$voidling() - VoidlingFlag.REVENANT + 1;
		if (tier < 1 || tier > TIERS) return;
		Skin skin = skins[tier - 1];
		ZombieModel<ZombieRenderState> model = getParentModel();
		float age = state.ageInTicks;
		Draw draw = new Draw(pose, nodes, root, skin, light);

		for (ModelPart part : new ModelPart[] {model.head, model.body, model.rightArm, model.leftArm, model.rightLeg,
				model.leftLeg}) {
			nodes.order(1).submitModelPart(part, pose, Glow.now(skin.eyes), FULL, OverlayTexture.NO_OVERLAY, null);
		}

		head(model, pose, draw, tier, age);
		body(model, pose, draw, tier, age);

		// Bone breaking out of the forearms.
		for (int side = -1; side <= 1; side += 2) {
			pose.pushPose();
			(side < 0 ? model.rightArm : model.leftArm).translateAndRotate(pose);
			for (int i = 0; i < Math.min(tier, 3); i++) {
				draw.solid("spike", side * 2.4f, 4 + i * 2.2f, 0, 0.55f, new Matrix4f().rotationZ(side * 1.9f));
			}
			pose.popPose();
		}

		// Flies, more of them as it rots.
		for (int i = 0; i < tier * 3; i++) {
			float a = age * (0.11f + (i % 3) * 0.04f) + i * 2.4f;
			float r = 8 + (i % 4) * 1.7f;
			draw.glow("mote", (float) Math.cos(a) * r, 4 + (float) Math.sin(age * 0.17f + i * 1.3f) * 10,
				(float) Math.sin(a) * r, 0.7f, new Matrix4f().rotationY(-a));
		}
	}

	private void head(ZombieModel<ZombieRenderState> model, PoseStack pose, Draw draw, int tier, float age) {
		pose.pushPose();
		model.head.translateAndRotate(pose);
		if (tier == 4) {
			// A crown of bone.
			for (int i = 0; i < 8; i++) {
				float a = i * TURN / 8;
				draw.solid("spike", (float) Math.cos(a) * 3.6f, -7.6f, (float) Math.sin(a) * 3.6f,
					i % 2 == 0 ? 0.7f : 0.45f, new Matrix4f());
			}
		}
		if (tier == 5) {
			for (int side = -1; side <= 1; side += 2) {
				Matrix4f horn = new Matrix4f().rotationX(-0.35f).rotateZ(side * 1.0f);
				draw.solid("spike", side * 3.8f, -6.5f, 0, 1.3f, horn);
				draw.solid("spike", side * 9.5f, -11.5f, 2.5f, 0.9f,
					new Matrix4f().rotationX(-0.35f).rotateZ(side * 0.15f));
			}
			// A ring of flames where a halo would be.
			for (int i = 0; i < 10; i++) {
				float a = age * 0.05f + i * TURN / 10;
				draw.glow("flame", (float) Math.cos(a) * 6, -11, (float) Math.sin(a) * 6,
					0.8f + (float) Math.sin(age * 0.5f + i * 1.9f) * 0.3f, new Matrix4f().rotationY(-a));
			}
		}
		pose.popPose();
	}

	private void body(ZombieModel<ZombieRenderState> model, PoseStack pose, Draw draw, int tier, float age) {
		pose.pushPose();
		model.body.translateAndRotate(pose);

		// A bone through each shoulder, and more beside it.
		for (int side = -1; side <= 1; side += 2) {
			for (int i = 0; i < Math.min(tier, 3); i++) {
				draw.solid("spike", side * (4.5f + i * 1.3f), 1 + i * 0.6f, 1.2f - i * 1.1f, 1.1f - i * 0.2f,
					new Matrix4f().rotationZ(side * (0.55f + i * 0.35f)));
			}
		}
		// The spine shows from the second tier.
		if (tier >= 2) {
			for (int i = 0; i < 5; i++) {
				draw.solid("vertebra", 0, 1.5f + i * 2.3f, 2.5f, 1 - i * 0.07f, new Matrix4f());
				if (tier >= 3) draw.solid("spike", 0, 1.5f + i * 2.3f, 2.8f, 0.55f, new Matrix4f().rotationX(-1.4f));
			}
		}
		// Ribs standing out of the chest from the third, around a burning heart.
		if (tier >= 3) {
			float breath = (float) Math.sin(age * 0.13f) * 0.12f;
			for (int side = -1; side <= 1; side += 2) {
				for (int i = 0; i < 3; i++) {
					Matrix4f turn = new Matrix4f().rotationY(side > 0 ? 0.35f + breath : TURN / 2 - 0.35f - breath);
					draw.solid("rib", side * 0.6f, 2.8f + i * 2.4f, -2.6f, 0.95f - i * 0.08f, turn);
				}
			}
			float beat = 1 + (float) Math.sin(age * 0.28f) * 0.22f;
			draw.glow("core", 0, 5, -2.2f, (tier == 5 ? 1.1f : 0.7f) * beat, new Matrix4f().rotationZ(TURN / 8));
		}
		// A gravestone on its back at the fourth.
		if (tier == 4) {
			Matrix4f lean = new Matrix4f().rotationX(0.18f);
			draw.solid("stone", 0, 11, 4.2f, 1, lean);
			draw.solid("stone_top", 0, 11, 4.2f, 1, lean);
			draw.solid("bar", 0, 9.5f, 5.3f, 0.8f, lean);
			draw.solid("arm_bar", 0, 9.5f, 5.3f, 0.8f, lean);
		}
		// Chains around it from the second tier, turning slowly.
		for (int chain = 0; chain < (tier >= 5 ? 2 : tier >= 2 ? 1 : 0); chain++) {
			for (int i = 0; i < 22; i++) {
				float a = age * (chain == 0 ? 0.035f : -0.045f) + i * TURN / 22;
				float tilt = chain == 0 ? 0.28f : -0.34f;
				draw.solid("link", (float) Math.cos(a) * 9, 8 + chain * 2 + (float) Math.cos(a) * tilt * 9,
					(float) Math.sin(a) * 9, 1, new Matrix4f().rotationY(-a + TURN / 4).rotateX(i % 2 * TURN / 4));
			}
		}
		// Skulls in attendance at the fourth and fifth.
		for (int i = 0; i < (tier >= 4 ? tier - 1 : 0); i++) {
			float a = -age * 0.05f + i * TURN / (tier - 1);
			float x = (float) Math.cos(a) * 15;
			float z = (float) Math.sin(a) * 15;
			float y = -1 + (float) Math.sin(age * 0.1f + i * 2) * 2;
			Matrix4f outwards = new Matrix4f().rotationY(-a - TURN / 4);
			draw.solid("skull", x, y, z, 0.8f, outwards);
			pose.pushPose();
			pose.translate(x / 16, y / 16, z / 16);
			pose.mulPose(outwards);
			draw.glow("socket", -1, -0.2f, -2.1f, 1, new Matrix4f());
			draw.glow("socket", 1, -0.2f, -2.1f, 1, new Matrix4f());
			pose.popPose();
		}
		// The Atoned Horror trails fire.
		if (tier == 5) {
			blast(draw, age);
			for (int i = 0; i < 9; i++) {
				float up = (age * 0.05f + i * 0.137f) % 1;
				draw.glow("flame", (i - 4) * 1.6f, 10 - up * 16, 3.5f + (i % 3), (1 - up) * 1.1f,
					new Matrix4f().rotationZ((float) Math.sin(age * 0.2f + i) * 0.3f));
			}
			for (int side = -1; side <= 1; side += 2) {
				for (int i = 0; i < 3; i++) {
					draw.glow("crack", side * (6 + i * 3.4f), 3 - i * 2.6f, 3.5f, 1.6f - i * 0.25f,
						new Matrix4f().rotationZ(side * (0.7f + i * 0.25f)));
					draw.solid("spike", side * (5 + i * 3.4f), 4 - i * 2.6f, 3, 1.3f - i * 0.2f,
						new Matrix4f().rotationZ(side * (1.3f - i * 0.2f)));
				}
			}
		}
		pose.popPose();
	}

	/**
	 * The fifth tier's taste for explosions: a bomb on its back whose fuse flickers faster and
	 * faster, then a ring of fire thrown outwards. Its own clock, not the boss's attacks.
	 */
	private void blast(Draw draw, float age) {
		float cycle = (age % BLAST) / BLAST;
		float charge = Math.min(1, cycle / 0.75f);
		float swell = 1 + charge * charge * 0.35f;
		draw.solid("bomb", 0, 5, 6, swell, new Matrix4f().rotationZ(TURN / 8));
		draw.solid("spike", 1.5f, 2, 6, 0.6f, new Matrix4f().rotationZ(0.6f));
		float flicker = 1 + (float) Math.sin(charge * charge * 90) * 0.4f;
		draw.glow("core", 3.8f, -1.5f, 6, 0.45f * flicker * swell, new Matrix4f().rotationY(age * 0.3f));
		if (cycle < 0.75f) return;
		float out = (cycle - 0.75f) / 0.25f;
		float reach = 4 + (1 - (1 - out) * (1 - out)) * 24;
		for (int i = 0; i < 18; i++) {
			float a = i * TURN / 18;
			draw.glow("flame", (float) Math.cos(a) * reach, 20, (float) Math.sin(a) * reach, 2.2f * (1 - out),
				new Matrix4f().rotationY(-a));
		}
		for (int i = 0; i < 12; i++) {
			float a = i * 2.4f;
			float up = (i % 3 - 1) * 0.5f;
			draw.glow("core", (float) Math.cos(a) * reach * 0.8f, 6 - up * reach, (float) Math.sin(a) * reach * 0.8f,
				0.9f * (1 - out), new Matrix4f().rotationY(out * 4 + i));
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
