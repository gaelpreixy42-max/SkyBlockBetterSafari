package dev.sbbs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.monster.spider.SpiderModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

/**
 * The Tarantula Broodfather's own looks, one a tier, on the spider's shape: fangs and bristles,
 * then egg sacs and leg spurs, a crown and a brood circling it, and for the Primordial a carapace
 * of ancient ribs and crystals. Made for SBBS.
 */
public class TarantulaModel extends RenderLayer<LivingEntityRenderState, SpiderModel> {

	public static final int TIERS = 5;
	private static final int FULL = 0xF000F0;
	private static final float TURN = (float) (Math.PI * 2);
	private static final String[] RIGHT_LEGS = {"right_hind_leg", "right_middle_hind_leg", "right_middle_front_leg",
		"right_front_leg"};
	private static final String[] LEFT_LEGS = {"left_hind_leg", "left_middle_hind_leg", "left_middle_front_leg",
		"left_front_leg"};

	private record Skin(RenderType eyes, RenderType solid, RenderType glow) {
	}

	private final Skin[] skins = new Skin[TIERS];
	private final ModelPart root;

	public TarantulaModel(RenderLayerParent<LivingEntityRenderState, SpiderModel> parent) {
		super(parent);
		for (int i = 0; i < TIERS; i++) {
			String file = "tarantula" + (i + 1);
			skins[i] = new Skin(Glow.eyes(id(file + "_eyes")), RenderTypes.entityCutout(id(file + "_parts")),
				Glow.eyes(id(file + "_parts")));
		}
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition top = mesh.getRoot();
		// Bristle, then bone, then what glows: the three bands of the parts texture.
		box(top, "spine", 0, -0.7f, -5, -0.7f, 1.4f, 5, 1.4f);
		box(top, "jaw", 0, -1.2f, 0, -1.2f, 2.4f, 4, 2.4f);
		box(top, "fang", 16, -0.6f, 0, -0.6f, 1.2f, 3.5f, 1.2f);
		box(top, "rib", 16, -0.6f, -6, -0.6f, 1.2f, 6, 1.2f);
		box(top, "claw", 16, -0.4f, -3, -0.4f, 0.8f, 3, 0.8f);
		box(top, "egg", 32, -1.5f, -1.5f, -1.5f, 3, 3, 3);
		box(top, "drop", 32, -0.4f, -0.4f, -0.4f, 0.8f, 0.8f, 0.8f);
		box(top, "crystal", 32, -0.8f, -6, -0.8f, 1.6f, 6, 1.6f);
		box(top, "brood", 0, -1.2f, -0.9f, -1.6f, 2.4f, 1.8f, 3.2f);
		box(top, "brood_leg", 0, -3, -0.25f, -0.25f, 6, 0.5f, 0.5f);
		this.root = LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	private static void box(PartDefinition parent, String name, int band, float x, float y, float z,
			float w, float h, float d) {
		parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(0, band).addBox(x, y, z, w, h, d),
			PartPose.ZERO);
	}

	public static Identifier skin(int tier) {
		return id("tarantula" + tier);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, LivingEntityRenderState state,
			float yRot, float xRot) {
		Nudge.start();
		if (!(state instanceof VoidlingFlag flag) || state.isInvisible) return;
		int tier = flag.sbbs$voidling() - VoidlingFlag.TARANTULA + 1;
		if (tier < 1 || tier > TIERS) return;
		Skin skin = skins[tier - 1];
		ModelPart spider = getParentModel().root();
		float age = state.ageInTicks;
		Draw draw = new Draw(pose, nodes, root, skin, light);

		for (String name : new String[] {"head", "body0", "body1"}) {
			nodes.order(1).submitModelPart(spider.getChild(name), pose, Glow.now(skin.eyes), FULL, OverlayTexture.NO_OVERLAY, null);
		}
		for (int i = 0; i < 4; i++) {
			nodes.order(1).submitModelPart(spider.getChild(RIGHT_LEGS[i]), pose, Glow.now(skin.eyes), FULL,
				OverlayTexture.NO_OVERLAY, null);
			nodes.order(1).submitModelPart(spider.getChild(LEFT_LEGS[i]), pose, Glow.now(skin.eyes), FULL,
				OverlayTexture.NO_OVERLAY, null);
		}

		// The head: jaws that work, longer fangs at each tier, then horns.
		pose.pushPose();
		spider.getChild("head").translateAndRotate(pose);
		float bite = (float) Math.sin(age * 0.22f) * 0.14f;
		float size = 0.75f + tier * 0.1f;
		for (int side = -1; side <= 1; side += 2) {
			Matrix4f jaw = new Matrix4f().rotationX(-0.25f).rotateZ(-side * (0.1f + bite));
			draw.solid("jaw", side * 2.2f, 2, -8, size, jaw);
			draw.solid("fang", side * (2.2f - bite * 2), 2 + 3.6f * size, -8.6f, size,
				new Matrix4f().rotationZ(side * (0.35f + bite)));
			draw.glow("drop", side * 1.6f, 5.5f + 3.5f * size + (age * 0.09f + side) % 1.5f * 2, -8.8f, 0.8f,
				new Matrix4f());
			if (tier >= 4) {
				draw.solid("rib", side * 3.4f, -3.5f, -5, tier == 5 ? 1.2f : 0.9f,
					new Matrix4f().rotationX(0.5f).rotateZ(side * 0.8f));
				draw.solid("claw", side * 8, -7.5f, -7.5f, 1.2f, new Matrix4f().rotationX(0.8f).rotateZ(side * 0.25f));
			}
		}
		pose.popPose();

		abdomen(spider, pose, draw, tier, age);

		// Spurs on the knees from the third tier.
		if (tier >= 3) {
			for (int side = -1; side <= 1; side += 2) {
				for (String name : side < 0 ? RIGHT_LEGS : LEFT_LEGS) {
					pose.pushPose();
					spider.getChild(name).translateAndRotate(pose);
					draw.solid("spine", side * 6.5f, -0.8f, 0, 0.75f, new Matrix4f().rotationZ(side * 0.3f));
					if (tier >= 4) draw.solid("claw", side * 11, -0.8f, 0, 1, new Matrix4f().rotationZ(side * 0.5f));
					pose.popPose();
				}
			}
		}

		// Its brood, circling on the ground around it.
		for (int i = 0; i < (tier >= 4 ? (tier == 5 ? 6 : 4) : 0); i++) {
			float a = age * 0.045f + i * TURN / (tier == 5 ? 6 : 4);
			float x = (float) Math.cos(a) * 21;
			float z = (float) Math.sin(a) * 21 + 4;
			float y = 22 - Math.abs((float) Math.sin(age * 0.4f + i)) * 1.5f;
			Matrix4f facing = new Matrix4f().rotationY(-a);
			draw.solid("brood", x, y, z, 1, facing);
			pose.pushPose();
			pose.translate(x / 16, y / 16, z / 16);
			pose.mulPose(facing);
			for (int leg = -1; leg <= 1; leg++) {
				float step = (float) Math.sin(age * 0.8f + leg * 2) * 0.25f;
				draw.solid("brood_leg", 0, 0.2f, leg * 1.1f, 1, new Matrix4f().rotationY(leg * 0.3f + step));
			}
			draw.glow("drop", -0.6f, -0.4f, 1.7f, 0.8f, new Matrix4f());
			draw.glow("drop", 0.6f, -0.4f, 1.7f, 0.8f, new Matrix4f());
			pose.popPose();
		}
	}

	private void abdomen(ModelPart spider, PoseStack pose, Draw draw, int tier, float age) {
		pose.pushPose();
		spider.getChild("body1").translateAndRotate(pose);

		// Bristles in rows down both sides of the back, more at each tier.
		for (int i = 0; i < 2 + tier; i++) {
			float z = -4 + i * (9.0f / (1 + tier));
			for (int side = -1; side <= 1; side += 2) {
				draw.solid("spine", side * 4, -3.6f, z, 0.55f + tier * 0.09f,
					new Matrix4f().rotationX(-0.45f).rotateZ(side * 0.55f));
			}
		}
		// Egg sacs that swell, from the second tier.
		if (tier >= 2) {
			float[][] places = {{-2.4f, -5, 2.5f}, {2.6f, -4.8f, -1}, {0.4f, -4.6f, 5}, {-3, -4.6f, -3},
				{3.2f, -4.6f, 4}};
			for (int i = 0; i < Math.min(places.length, tier + 1); i++) {
				float swell = 0.75f + (float) Math.sin(age * 0.14f + i * 1.8f) * 0.12f;
				draw.glow("egg", places[i][0], places[i][1], places[i][2], swell, new Matrix4f().rotationY(i));
			}
		}
		// The Primordial: ancient ribs closing over its back, and crystals growing out of it.
		if (tier == 5) {
			for (int i = 0; i < 4; i++) {
				float z = -3.5f + i * 3;
				for (int side = -1; side <= 1; side += 2) {
					draw.solid("rib", side * 5.4f, 1, z, 1.3f, new Matrix4f().rotationZ(-side * 0.15f));
					draw.solid("rib", side * 6.6f, -6.6f, z, 0.95f, new Matrix4f().rotationZ(-side * 1.05f));
				}
			}
			for (int i = -1; i <= 1; i++) {
				draw.glow("crystal", i * 2.2f, -4, 4 - Math.abs(i) * 2, i == 0 ? 1.8f : 1.2f,
					new Matrix4f().rotationX(-0.55f).rotateZ(i * 0.45f));
			}
			for (int i = 0; i < 12; i++) {
				float a = age * 0.05f + i * TURN / 12;
				draw.glow("drop", (float) Math.cos(a) * 9, -14, (float) Math.sin(a) * 9, 1.4f,
					new Matrix4f().rotationY(-a));
			}
		}
		pose.popPose();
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
