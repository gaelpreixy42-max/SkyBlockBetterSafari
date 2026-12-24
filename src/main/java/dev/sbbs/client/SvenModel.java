package dev.sbbs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.animal.wolf.WolfModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.WolfRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

/**
 * The Sven Packmaster's own looks, one a tier, on the wolf's shape: fangs and hackles, a spiked
 * collar, a ridge and a moon, then horns and claws, and for the fifth the Packmaster Soul with
 * the four spirits of its pack. Made for SBBS.
 */
public class SvenModel extends RenderLayer<WolfRenderState, WolfModel> {

	public static final int TIERS = 5;
	private static final int FULL = 0xF000F0;
	private static final float TURN = (float) (Math.PI * 2);
	private static final String[] PARTS = {"head", "body", "upper_body", "right_hind_leg", "left_hind_leg",
		"right_front_leg", "left_front_leg", "tail"};

	private record Skin(RenderType eyes, RenderType solid, RenderType glow) {
	}

	private final Skin[] skins = new Skin[TIERS];
	private final ModelPart root;

	public SvenModel(RenderLayerParent<WolfRenderState, WolfModel> parent) {
		super(parent);
		for (int i = 0; i < TIERS; i++) {
			String file = "sven" + (i + 1);
			skins[i] = new Skin(Glow.eyes(id(file + "_eyes")), RenderTypes.entityCutout(id(file + "_parts")),
				Glow.eyes(id(file + "_parts")));
		}
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition top = mesh.getRoot();
		// Bone, then iron, then what glows: the three bands of the parts texture.
		box(top, "spike", 0, -0.5f, -3, -0.5f, 1, 3, 1);
		box(top, "fang", 0, -0.3f, 0, -0.3f, 0.6f, 1.8f, 0.6f);
		box(top, "skull", 0, -1.5f, -1.5f, -1.5f, 3, 3, 3);
		box(top, "muzzle", 0, -0.8f, -0.2f, -3, 1.6f, 1.4f, 1.6f);
		box(top, "ear", 0, -0.4f, -2.6f, -0.3f, 0.8f, 1.2f, 0.6f);
		box(top, "band", 16, -4.4f, -0.6f, -0.6f, 8.8f, 1.2f, 1.2f);
		box(top, "stud", 16, -0.6f, -0.6f, -0.6f, 1.2f, 1.2f, 1.2f);
		box(top, "link", 16, -0.6f, -0.3f, -0.3f, 1.2f, 0.6f, 0.6f);
		box(top, "gem", 32, -0.8f, -0.8f, -0.8f, 1.6f, 1.6f, 1.6f);
		box(top, "mote", 32, -0.4f, -0.4f, -0.4f, 0.8f, 0.8f, 0.8f);
		box(top, "flame", 32, -0.5f, -2.5f, -0.5f, 1, 2.5f, 1);
		box(top, "claw", 32, -0.25f, -4, -0.25f, 0.5f, 8, 0.5f);
		this.root = LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	private static void box(PartDefinition parent, String name, int band, float x, float y, float z,
			float w, float h, float d) {
		parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(0, band).addBox(x, y, z, w, h, d),
			PartPose.ZERO);
	}

	public static Identifier skin(int tier) {
		return id("sven" + tier);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, WolfRenderState state,
			float yRot, float xRot) {
		Nudge.start();
		if (!(state instanceof VoidlingFlag flag) || state.isInvisible || state.isBaby) return;
		int tier = flag.sbbs$voidling() - VoidlingFlag.SVEN + 1;
		if (tier < 1 || tier > TIERS) return;
		Skin skin = skins[tier - 1];
		ModelPart wolf = getParentModel().root();
		float age = state.ageInTicks;
		Draw draw = new Draw(pose, nodes, root, skin, light);

		for (String part : PARTS) {
			nodes.order(1).submitModelPart(wolf.getChild(part), pose, Glow.now(skin.eyes), FULL, OverlayTexture.NO_OVERLAY, null);
		}

		pose.pushPose();
		wolf.getChild("head").translateAndRotate(pose);
		head(draw, tier);
		pose.popPose();
		back(draw, tier);
		if (tier >= 2) collar(draw, tier, age);
		if (tier >= 3) moon(draw, tier, age);
		if (tier >= 4) claws(draw, age);
		if (tier == 5) pack(pose, draw, age);

		// A few motes drifting up.
		for (int i = 0; i < 3 + tier; i++) {
			float up = (age * (0.014f + (i % 3) * 0.004f) + i * 0.211f) % 1;
			float a = i * 2.4f + age * 0.025f;
			float r = 6 + (i % 4) * 1.6f;
			draw.glow("mote", (float) Math.cos(a) * r, 23 - up * 18, (float) Math.sin(a) * r, 1.1f * (1 - up),
				new Matrix4f().rotationY(-a));
		}
	}

	/** The head's pivot is a pixel off its middle, which is at x 1. */
	private void head(Draw draw, int tier) {
		for (int side = -1; side <= 1; side += 2) {
			// Fangs below the muzzle, longer at each tier.
			draw.solid("fang", 1 + side * 1.1f, 2.6f, -4.4f, 0.8f + tier * 0.14f, new Matrix4f());
			// Ears drawn out into points.
			draw.solid("spike", 1 + side * 2, -4.6f, 0, 0.7f + tier * 0.08f, new Matrix4f().rotationZ(side * 0.25f));
			if (tier >= 4) {
				draw.solid("spike", 1 + side * 3, -1.5f, 0.5f, 1.2f, new Matrix4f().rotationZ(side * 1.2f));
				draw.solid("spike", 1 + side * 5.8f, -2.8f, 0.5f, 0.8f, new Matrix4f().rotationZ(side * 0.4f));
			}
		}
		if (tier == 5) draw.glow("gem", 1, -2.2f, -2.4f, 0.9f, new Matrix4f().rotationZ(TURN / 8));
	}

	/** Hackles along the mane, and from the third tier a ridge down the whole back. */
	private void back(Draw draw, int tier) {
		for (int i = 0; i < 3; i++) {
			draw.solid("spike", 0, 10.4f, -5 + i * 2.2f, 0.8f + tier * 0.16f - i * 0.08f,
				new Matrix4f().rotationX(-0.55f));
			if (tier >= 2) {
				for (int side = -1; side <= 1; side += 2) {
					draw.solid("spike", side * 3.2f, 10.6f, -4.5f + i * 2, 0.55f + tier * 0.08f,
						new Matrix4f().rotationZ(side * 0.6f).rotateX(-0.6f));
				}
			}
		}
		if (tier >= 3) {
			for (int i = 0; i < 4; i++) {
				draw.solid("spike", 0, 11.3f, 1.2f + i * 2.1f, 0.9f - i * 0.1f, new Matrix4f().rotationX(-0.8f));
			}
		}
	}

	/** A spiked collar, with a broken chain hanging from it from the third tier. */
	private void collar(Draw draw, int tier, float age) {
		float z = -5.6f;
		draw.solid("band", 0, 9.8f, z, 1, new Matrix4f());
		draw.solid("band", 0, 17.2f, z, 1, new Matrix4f());
		for (int side = -1; side <= 1; side += 2) {
			draw.solid("band", side * 4.2f, 13.5f, z, 0.86f, new Matrix4f().rotationZ(TURN / 4));
			for (int i = 0; i < 3; i++) {
				draw.solid("spike", side * 4.6f, 11.3f + i * 2.2f, z, 0.6f, new Matrix4f().rotationZ(side * TURN / 4));
			}
		}
		draw.glow("gem", 0, 17.6f, z - 0.5f, 1, new Matrix4f().rotationZ(TURN / 8));
		if (tier >= 3) {
			for (int i = 0; i < 4; i++) {
				float sway = (float) Math.sin(age * 0.12f + i * 0.6f) * i * 0.3f;
				draw.solid("link", sway, 18.6f + i * 1.1f, z - 0.4f, 1, new Matrix4f().rotationZ(TURN / 4)
					.rotateX(i % 2 * TURN / 4));
			}
		}
	}

	/** A crescent moon standing over it. */
	private void moon(Draw draw, int tier, float age) {
		float bob = (float) Math.sin(age * 0.08f) * 0.6f;
		float size = 3.6f + (tier - 3) * 0.5f;
		for (int i = 0; i <= 10; i++) {
			float a = TURN * (0.08f + i * 0.042f);
			float thick = 1.3f - Math.abs(i - 5) * 0.17f;
			draw.glow("gem", (float) Math.cos(a) * size, 2 + bob + (float) Math.sin(a) * size, -2, thick,
				new Matrix4f().rotationZ(a));
		}
	}

	/** Three slashes of claws going round it, and fire on its tail. */
	private void claws(Draw draw, float age) {
		for (int i = 0; i < 3; i++) {
			float a = age * 0.07f + i * TURN / 3;
			float x = (float) Math.cos(a) * 12;
			float z = (float) Math.sin(a) * 12;
			for (int k = -1; k <= 1; k++) {
				draw.glow("claw", x + (float) Math.cos(a) * k * 0.3f - (float) Math.sin(a) * k * 1.2f, 14 + k * 0.6f,
					z + (float) Math.sin(a) * k * 0.3f + (float) Math.cos(a) * k * 1.2f, 0.8f,
					new Matrix4f().rotationY(-a).rotateX(0.7f));
			}
		}
		for (int i = 0; i < 3; i++) {
			draw.glow("flame", 0, 12.5f + i * 1.3f, 10 + i * 1.2f,
				1 + (float) Math.sin(age * 0.5f + i * 2) * 0.3f - i * 0.15f, new Matrix4f().rotationX(-0.6f));
		}
	}

	/** The four Alpha Chiefs' spirits, circling their Packmaster. */
	private void pack(PoseStack pose, Draw draw, float age) {
		for (int i = 0; i < 4; i++) {
			float a = -age * 0.04f + i * TURN / 4;
			float x = (float) Math.cos(a) * 17;
			float z = (float) Math.sin(a) * 17;
			float y = 9 + (float) Math.sin(age * 0.1f + i * 1.6f) * 2;
			// Each faces the way it runs.
			Matrix4f facing = new Matrix4f().rotationY(TURN / 2 - a);
			pose.pushPose();
			pose.translate(x / 16, y / 16, z / 16);
			pose.mulPose(facing);
			draw.solid("skull", 0, 0, 0, 1.1f, new Matrix4f());
			draw.solid("muzzle", 0, 0, 0, 1.1f, new Matrix4f());
			for (int side = -1; side <= 1; side += 2) {
				draw.solid("ear", side * 1.1f, 0, 0.6f, 1.1f, new Matrix4f());
				draw.glow("mote", side * 0.8f, -0.5f, -1.8f, 0.9f, new Matrix4f());
			}
			for (int k = 1; k <= 3; k++) {
				draw.glow("gem", 0, 0, 1.6f + k * 1.5f, 1 - k * 0.22f, new Matrix4f().rotationZ(age * 0.15f + k));
			}
			pose.popPose();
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
