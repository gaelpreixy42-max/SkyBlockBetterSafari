package dev.sbbs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

/**
 * The Riftstalker Bloodfiend's own looks, one a tier, on the player's shape: a vampire's high
 * collar and cape, drops of blood, bat wings, horns, and for the fifth a blood halo and bats.
 * Made for SBBS.
 *
 * <p>The fight is read from what happens above the boss and on the ground around it, so nothing
 * here stands over its head or lies at its feet.
 */
public class BloodfiendModel extends RenderLayer<AvatarRenderState, PlayerModel> {

	public static final int TIERS = 5;
	private static final int FULL = 0xF000F0;
	private static final float TURN = (float) (Math.PI * 2);

	private record Skin(RenderType eyes, RenderType solid, RenderType glow) {
	}

	private final Skin[] skins = new Skin[TIERS];
	private final ModelPart root;

	public BloodfiendModel(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
		for (int i = 0; i < TIERS; i++) {
			String file = "bloodfiend" + (i + 1);
			skins[i] = new Skin(Glow.eyes(id(file + "_eyes")), RenderTypes.entityCutout(id(file + "_parts")),
				Glow.eyes(id(file + "_parts")));
		}
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition top = mesh.getRoot();
		// Cloth, then trim, then blood: the three bands of the parts texture.
		box(top, "collar", 0, -5, -5, -0.4f, 10, 6, 0.8f);
		box(top, "flap", 0, -0.4f, -4, -3, 0.8f, 5, 4);
		box(top, "cape", 0, -4.5f, 0, -0.3f, 9, 8, 0.6f);
		box(top, "cape_tip", 0, -1.2f, 0, -0.3f, 2.4f, 4, 0.6f);
		box(top, "membrane", 0, 0, 0, -0.2f, 4, 9, 0.4f);
		box(top, "bat", 0, -1, -1, -1, 2, 2, 2);
		box(top, "bone", 16, 0, -0.5f, -0.5f, 10, 1, 1);
		box(top, "horn", 16, -0.7f, -3.5f, -0.7f, 1.4f, 3.5f, 1.4f);
		box(top, "point", 16, -0.4f, -3, -0.4f, 0.8f, 3, 0.8f);
		box(top, "drop", 32, -0.8f, -0.8f, -0.8f, 1.6f, 1.6f, 1.6f);
		box(top, "eye", 32, -0.3f, -0.3f, -0.2f, 0.6f, 0.6f, 0.4f);
		box(top, "shard", 32, -0.5f, -3, -0.5f, 1, 3, 1);
		this.root = LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	private static void box(PartDefinition parent, String name, int band, float x, float y, float z,
			float w, float h, float d) {
		parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(0, band).addBox(x, y, z, w, h, d),
			PartPose.ZERO);
	}

	public static Identifier skin(int tier) {
		return id("bloodfiend" + tier);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, AvatarRenderState state,
			float yRot, float xRot) {
		Nudge.start();
		if (!(state instanceof VoidlingFlag flag) || state.isInvisible) return;
		int tier = flag.sbbs$voidling() - VoidlingFlag.BLOODFIEND + 1;
		if (tier < 1 || tier > TIERS) return;
		Skin skin = skins[tier - 1];
		PlayerModel model = getParentModel();
		float age = state.ageInTicks;
		Draw draw = new Draw(pose, nodes, root, skin, light);

		for (ModelPart part : new ModelPart[] {model.head, model.body, model.rightArm, model.leftArm, model.rightLeg,
				model.leftLeg}) {
			nodes.order(1).submitModelPart(part, pose, Glow.now(skin.eyes), FULL, OverlayTexture.NO_OVERLAY, null);
		}

		if (tier >= 4) {
			pose.pushPose();
			model.head.translateAndRotate(pose);
			for (int side = -1; side <= 1; side += 2) {
				draw.solid("horn", side * 3, -7.6f, -1, 1, new Matrix4f().rotationZ(side * 0.6f));
				draw.solid("point", side * 4.8f, -10, -1, 1, new Matrix4f().rotationZ(side * 0.15f));
			}
			pose.popPose();
		}

		pose.pushPose();
		model.body.translateAndRotate(pose);
		collar(draw, tier);
		cape(draw, tier, age);
		if (tier >= 3) wings(pose, draw, tier, age);
		if (tier == 5) halo(draw, age);
		pose.popPose();

		// Drops of blood circling it from the second tier.
		for (int i = 0; i < (tier >= 2 ? tier : 0); i++) {
			float a = age * 0.06f + i * TURN / tier;
			draw.glow("drop", (float) Math.cos(a) * 10, 10 + (float) Math.sin(age * 0.09f + i * 2) * 3,
				(float) Math.sin(a) * 10, 0.8f, new Matrix4f().rotationY(-a).rotateZ(TURN / 8));
		}
		if (tier == 5) bats(pose, draw, age);
	}

	/** Stood up behind the neck, higher at each tier. */
	private void collar(Draw draw, int tier) {
		float high = 0.75f + tier * 0.09f;
		draw.solid("collar", 0, 0.5f, 3, high, new Matrix4f().rotationX(-0.25f));
		for (int side = -1; side <= 1; side += 2) {
			draw.solid("flap", side * 4.8f, 0.5f, 1.5f, high, new Matrix4f().rotationZ(side * 0.35f));
		}
	}

	private void cape(Draw draw, int tier, float age) {
		float lift = 0.18f + (float) Math.sin(age * 0.09f) * 0.07f;
		Matrix4f upper = new Matrix4f().rotationX(lift);
		draw.solid("cape", 0, 1, 2.8f, 1, upper);
		float y = 1 + 8 * (float) Math.cos(lift);
		float z = 2.8f + 8 * (float) Math.sin(lift);
		float lower = lift + 0.1f + (float) Math.sin(age * 0.09f + 1) * 0.08f;
		draw.solid("cape", 0, y, z, 1.08f, new Matrix4f().rotationX(lower));
		if (tier >= 2) {
			// A torn hem.
			for (int i = -1; i <= 1; i++) {
				draw.solid("cape_tip", i * 3.4f, y + 8.4f * (float) Math.cos(lower), z + 8.4f * (float) Math.sin(lower),
					i == 0 ? 1.1f : 0.85f, new Matrix4f().rotationX(lower));
			}
		}
	}

	/** Two bat wings, each a bone with its skin hanging from it. */
	private void wings(PoseStack pose, Draw draw, int tier, float age) {
		float beat = (float) Math.sin(age * 0.13f) * 0.2f;
		float size = 0.85f + (tier - 3) * 0.2f;
		for (int side = -1; side <= 1; side += 2) {
			pose.pushPose();
			pose.translate(side * 2 / 16f, 3 / 16f, 4 / 16f);
			pose.mulPose(new Matrix4f().rotationY((side > 0 ? 0 : TURN / 2) - side * (0.35f + beat))
				.rotateZ(-0.55f - beat * 0.4f));
			pose.scale(size, size, size);
			Nudge.apart(pose);
			draw.solid("bone", 0, 0, 0, 1, new Matrix4f());
			draw.solid("bone", 9.5f, 0, 0, 0.8f, new Matrix4f().rotationZ(0.75f));
			for (int i = 0; i < 3; i++) {
				draw.solid("membrane", 0.5f + i * 3.8f, 0, 0, 1 - i * 0.14f, new Matrix4f().rotationZ(-i * 0.12f));
			}
			draw.solid("point", 10, -0.5f, 0, 1, new Matrix4f().rotationZ(0.3f));
			pose.popPose();
		}
	}

	/** A broken ring of blood behind its head. */
	private void halo(Draw draw, float age) {
		for (int i = 0; i < 10; i++) {
			float a = age * 0.03f + i * TURN / 10;
			draw.glow("shard", (float) Math.sin(a) * 7.5f, -4 - (float) Math.cos(a) * 7.5f, 5.5f, 0.9f,
				new Matrix4f().rotationZ(a));
		}
	}

	/** Three bats about it, flapping. */
	private void bats(PoseStack pose, Draw draw, float age) {
		for (int i = 0; i < 3; i++) {
			float a = -age * 0.07f + i * TURN / 3;
			float x = (float) Math.cos(a) * 16;
			float z = (float) Math.sin(a) * 16;
			float y = 4 + (float) Math.sin(age * 0.15f + i * 2) * 3;
			pose.pushPose();
			pose.translate(x / 16, y / 16, z / 16);
			pose.mulPose(new Matrix4f().rotationY(TURN / 2 - a));
			draw.solid("bat", 0, 0, 0, 1.1f, new Matrix4f());
			float flap = (float) Math.sin(age * 0.9f + i) * 0.6f;
			for (int side = -1; side <= 1; side += 2) {
				draw.solid("membrane", side * 1, -0.5f, 0, 0.55f,
					new Matrix4f().rotationZ(-side * (TURN / 4 + flap)));
				draw.glow("eye", side * 0.55f, -0.3f, -1.2f, 1, new Matrix4f());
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
