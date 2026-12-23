package dev.sbbs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.monster.blaze.BlazeModel;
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
 * The Inferno Demonlord's own looks, one a tier, on the blaze's shape: horns and a burning
 * heart, then a spine and ribs under the head, wings of blades, and for the fourth a ring of
 * daggers. Made for SBBS.
 */
public class DemonlordModel extends RenderLayer<LivingEntityRenderState, BlazeModel> {

	public static final int TIERS = 4;
	private static final int FULL = 0xF000F0;
	private static final float TURN = (float) (Math.PI * 2);

	private record Skin(RenderType eyes, RenderType solid, RenderType glow) {
	}

	private final Skin[] skins = new Skin[TIERS];
	private final ModelPart root;

	public DemonlordModel(RenderLayerParent<LivingEntityRenderState, BlazeModel> parent) {
		super(parent);
		for (int i = 0; i < TIERS; i++) {
			String file = "demonlord" + (i + 1);
			skins[i] = new Skin(RenderTypes.eyes(id(file + "_eyes")), RenderTypes.entityCutout(id(file + "_parts")),
				RenderTypes.eyes(id(file + "_parts")));
		}
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition top = mesh.getRoot();
		// Horn, then charred rock, then fire: the three bands of the parts texture.
		box(top, "horn", 0, -1, -5, -1, 2, 5, 2);
		box(top, "tip", 0, -0.5f, -4, -0.5f, 1, 4, 1);
		box(top, "blade", 0, -0.5f, 0, -1, 1, 12, 2);
		box(top, "hilt", 16, -1.5f, -0.5f, -0.8f, 3, 1, 1.6f);
		box(top, "vertebra", 16, -1.2f, -0.9f, -1.2f, 2.4f, 1.8f, 2.4f);
		box(top, "rib", 16, 0, -0.5f, -0.5f, 5, 1, 1);
		box(top, "plate", 16, -3, -1.2f, -2.5f, 6, 2.4f, 5);
		box(top, "bone", 16, -0.5f, -0.5f, -0.5f, 12, 1, 1);
		box(top, "core", 32, -1.5f, -1.5f, -1.5f, 3, 3, 3);
		box(top, "flame", 32, -0.6f, -3, -0.6f, 1.2f, 3, 1.2f);
		box(top, "ember", 32, -0.4f, -0.4f, -0.4f, 0.8f, 0.8f, 0.8f);
		box(top, "edge", 32, -0.25f, 0, -0.25f, 0.5f, 9, 0.5f);
		this.root = LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	private static void box(PartDefinition parent, String name, int band, float x, float y, float z,
			float w, float h, float d) {
		parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(0, band).addBox(x, y, z, w, h, d),
			PartPose.ZERO);
	}

	public static Identifier skin(int tier) {
		return id("demonlord" + tier);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, LivingEntityRenderState state,
			float yRot, float xRot) {
		if (!(state instanceof VoidlingFlag flag) || state.isInvisible) return;
		int tier = flag.sbbs$voidling() - VoidlingFlag.DEMONLORD + 1;
		if (tier < 1 || tier > TIERS) return;
		Skin skin = skins[tier - 1];
		ModelPart blaze = getParentModel().root();
		float age = state.ageInTicks;
		Draw draw = new Draw(pose, nodes, root, skin, light);

		nodes.order(1).submitModelPart(blaze.getChild("head"), pose, skin.eyes, FULL, OverlayTexture.NO_OVERLAY, null);
		for (int i = 0; i < 12; i++) {
			nodes.order(1).submitModelPart(blaze.getChild("part" + i), pose, skin.eyes, FULL, OverlayTexture.NO_OVERLAY,
				null);
		}

		pose.pushPose();
		blaze.getChild("head").translateAndRotate(pose);
		head(pose, draw, tier, age);
		pose.popPose();
		torso(draw, tier, age);
		if (tier >= 3) wings(pose, draw, tier, age);
		if (tier == 4) daggers(pose, draw, age);

		// Embers rising around it.
		for (int i = 0; i < 6 + tier * 4; i++) {
			float up = (age * (0.012f + (i % 3) * 0.004f) + i * 0.173f) % 1;
			float a = i * 2.4f + age * 0.02f;
			float r = 6 + (i % 5) * 1.6f;
			draw.glow("ember", (float) Math.cos(a) * r, 22 - up * 34, (float) Math.sin(a) * r, 1.4f * (1 - up),
				new Matrix4f().rotationY(-a));
		}
	}

	private void head(PoseStack pose, Draw draw, int tier, float age) {
		for (int side = -1; side <= 1; side += 2) {
			float size = 0.8f + tier * 0.15f;
			// A horn that sweeps out, then turns up.
			draw.solid("horn", side * 3.6f, -3, 0, size, new Matrix4f().rotationZ(side * 1.05f));
			draw.solid("tip", side * (3.6f + 3.9f * size), -3 - 2.3f * size, 0, size * 1.2f,
				new Matrix4f().rotationZ(side * 0.2f));
			if (tier >= 3) {
				draw.solid("horn", side * 2, -4, 2, size * 0.8f, new Matrix4f().rotationX(-0.7f).rotateZ(side * 0.5f));
			}
		}
		if (tier >= 2) {
			// A crown of fire.
			int flames = tier == 4 ? 10 : 6;
			for (int i = 0; i < flames; i++) {
				float a = age * 0.04f + i * TURN / flames;
				draw.glow("flame", (float) Math.cos(a) * 3.4f, -5, (float) Math.sin(a) * 3.4f,
					0.8f + (float) Math.sin(age * 0.45f + i * 1.7f) * 0.3f, new Matrix4f().rotationY(-a));
			}
		}
	}

	private void torso(Draw draw, int tier, float age) {
		float beat = 1 + (float) Math.sin(age * 0.25f) * 0.2f;
		draw.glow("core", 0, 9, 0, (0.8f + tier * 0.15f) * beat,
			new Matrix4f().rotationY(age * 0.08f).rotateZ(TURN / 8));
		for (int side = -1; side <= 1; side += 2) {
			draw.solid("plate", side * 6, 5, 0, 0.7f + tier * 0.08f, new Matrix4f().rotationZ(side * 0.35f));
			for (int i = 0; i < tier - 1; i++) {
				draw.solid("tip", side * (6.5f + i * 1.5f), 4.2f, 0, 1.1f - i * 0.2f,
					new Matrix4f().rotationZ(side * (0.5f + i * 0.35f)));
			}
		}
		if (tier >= 2) {
			for (int i = 0; i < 5; i++) {
				float sway = (float) Math.sin(age * 0.08f + i * 0.7f) * i * 0.25f;
				draw.solid("vertebra", sway, 6 + i * 2.6f, 2.6f, 1 - i * 0.12f, new Matrix4f());
			}
			for (int side = -1; side <= 1; side += 2) {
				for (int i = 0; i < 3; i++) {
					Matrix4f turn = new Matrix4f().rotationY(side > 0 ? 0.6f : TURN / 2 - 0.6f).rotateZ(0.2f);
					draw.solid("rib", side * 0.8f, 6.8f + i * 2.4f, 2.2f, 0.9f - i * 0.1f, turn);
				}
			}
		}
	}

	/** Two wings, each a bone with blades of metal and fire hanging from it. */
	private void wings(PoseStack pose, Draw draw, int tier, float age) {
		float beat = (float) Math.sin(age * 0.11f) * 0.14f;
		for (int side = -1; side <= 1; side += 2) {
			pose.pushPose();
			pose.translate(side * 3 / 16f, 5 / 16f, 4 / 16f);
			pose.mulPose(new Matrix4f().rotationY((side > 0 ? 0 : TURN / 2) - side * 0.3f).rotateZ(-0.45f - beat));
			draw.solid("bone", 0, 0, 0, tier == 4 ? 1.5f : 1.15f, new Matrix4f());
			int blades = tier == 4 ? 5 : 4;
			for (int i = 0; i < blades; i++) {
				float x = 3 + i * (tier == 4 ? 3.6f : 3.2f);
				float length = (tier == 4 ? 1.25f : 1) * (1 - Math.abs(i - 2) * 0.13f);
				Matrix4f hang = new Matrix4f().rotationZ(-0.35f - i * 0.08f);
				draw.solid("blade", x, 0.5f, 0, length, hang);
				draw.glow("edge", x, 3 * length, 0.3f, length * 1.35f, hang);
			}
			pose.popPose();
		}
	}

	private void daggers(PoseStack pose, Draw draw, float age) {
		for (int i = 0; i < 4; i++) {
			float a = -age * 0.06f + i * TURN / 4;
			float x = (float) Math.cos(a) * 17;
			float z = (float) Math.sin(a) * 17;
			float y = 3 + (float) Math.sin(age * 0.09f + i * 1.6f) * 2.5f;
			Matrix4f facing = new Matrix4f().rotationY(-a);
			draw.solid("blade", x, y, z, 0.85f, facing);
			draw.glow("edge", x, y + 1, z, 1.1f, facing);
			draw.solid("hilt", x, y, z, 1.2f, new Matrix4f().rotationY(-a + TURN / 4));
			draw.solid("tip", x, y, z, 0.8f, facing);
		}
		for (int i = 0; i < 16; i++) {
			float a = age * 0.05f + i * TURN / 16;
			draw.glow("ember", (float) Math.cos(a) * 11, 21, (float) Math.sin(a) * 11, 2,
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
			nodes.submitModelPart(part, pose, skin.solid, glow ? FULL : light, OverlayTexture.NO_OVERLAY, null);
			if (glow) nodes.order(1).submitModelPart(part, pose, skin.glow, FULL, OverlayTexture.NO_OVERLAY, null);
			pose.popPose();
		}
	}

	private static Identifier id(String name) {
		return Identifier.fromNamespaceAndPath("sbbs", "textures/entity/" + name + ".png");
	}
}
