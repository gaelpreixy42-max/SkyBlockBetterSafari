package dev.sbbs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.monster.piglin.ZombifiedPiglinModel;
import net.minecraft.client.model.monster.slime.MagmaCubeModel;
import net.minecraft.client.model.monster.spider.SpiderModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.SlimeRenderState;
import net.minecraft.client.renderer.entity.state.ZombifiedPiglinRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

/**
 * The looks of two mobs of the Crimson Isle: the Flaming Spider, and the Magma Cube Rider with
 * both its mount and the one riding it. Made for SBBS.
 */
public final class CrimsonModels {

	public static final Identifier SPIDER_SKIN = id("flaming_spider");
	public static final Identifier CUBE_SKIN = id("magma_rider");
	private static final RenderType SPIDER_EYES = Glow.eyes(id("flaming_spider_eyes"));
	private static final RenderType CUBE_EYES = Glow.eyes(id("magma_rider_eyes"));
	private static final RenderType SOLID = RenderTypes.entityCutout(id("crimson_parts"));
	private static final RenderType GLOW = Glow.eyes(id("crimson_parts"));
	private static final int FULL = 0xF000F0;
	private static final float TURN = (float) (Math.PI * 2);
	private static ModelPart pieces;

	private CrimsonModels() {
	}

	private static ModelPart pieces() {
		if (pieces == null) {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition top = mesh.getRoot();
			// Black rock, then ember, then fire: the three bands of the texture.
			box(top, "spike", 0, -0.7f, -4, -0.7f, 1.4f, 4, 1.4f);
			box(top, "rock", 0, -1, -1, -1, 2, 2, 2);
			box(top, "fang", 16, -0.4f, 0, -0.4f, 0.8f, 2.4f, 0.8f);
			box(top, "plate", 16, -1.8f, -0.8f, -2.4f, 3.6f, 1.6f, 4.8f);
			box(top, "flame", 32, -0.6f, -3, -0.6f, 1.2f, 3, 1.2f);
			box(top, "mote", 32, -0.35f, -0.35f, -0.35f, 0.7f, 0.7f, 0.7f);
			pieces = LayerDefinition.create(mesh, 64, 64).bakeRoot();
		}
		return pieces;
	}

	private static void box(PartDefinition parent, String name, int band, float x, float y, float z,
			float w, float h, float d) {
		parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(0, band).addBox(x, y, z, w, h, d),
			PartPose.ZERO);
	}

	private static boolean wants(LivingEntityRenderState state, int kind) {
		return state instanceof VoidlingFlag flag && flag.sbbs$voidling() == kind && !state.isInvisible;
	}

	/** Fire standing on its back, and two burning horns. */
	public static final class Spider extends RenderLayer<LivingEntityRenderState, SpiderModel> {

		public Spider(RenderLayerParent<LivingEntityRenderState, SpiderModel> parent) {
			super(parent);
		}

		@Override
		public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, LivingEntityRenderState state,
				float yRot, float xRot) {
		Nudge.start();
			if (!wants(state, VoidlingFlag.FLAMING_SPIDER)) return;
			float age = state.ageInTicks;
			Draw draw = new Draw(pose, nodes, light);
			nodes.order(1).submitModelPart(getParentModel().root(), pose, Glow.now(SPIDER_EYES), FULL, OverlayTexture.NO_OVERLAY, null);
			for (int i = 0; i < 4; i++) {
				float z = 5 + i * 2.8f;
				for (int side = -1; side <= 1; side += 2) {
					draw.glow("flame", side * (1.5f + (i % 2)), 11.2f, z,
						1.1f + (float) Math.sin(age * 0.5f + i * 1.7f + side) * 0.35f, new Matrix4f().rotationX(-0.3f));
				}
				draw.solid("spike", 0, 11.2f, z + 1, 0.8f - i * 0.08f, new Matrix4f().rotationX(-0.7f));
			}
			for (int side = -1; side <= 1; side += 2) {
				draw.solid("spike", side * 3, 11.2f, -7, 1, new Matrix4f().rotationZ(side * 0.5f));
				draw.glow("flame", side * 5, 8.2f, -7, 0.8f, new Matrix4f().rotationZ(side * 0.3f));
				draw.solid("fang", side * 1.5f, 17.5f, -11.4f, 1.1f, new Matrix4f().rotationZ(side * 0.2f));
			}
			embers(draw, age, 8, 9, 22);
		}
	}

	/** The mount: horns at the corners, tusks, and rocks of lava going round. The middle of its top is the rider's. */
	public static final class Cube extends RenderLayer<SlimeRenderState, MagmaCubeModel> {

		public Cube(RenderLayerParent<SlimeRenderState, MagmaCubeModel> parent) {
			super(parent);
		}

		@Override
		public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, SlimeRenderState state,
				float yRot, float xRot) {
		Nudge.start();
			if (!wants(state, VoidlingFlag.MAGMA_RIDER)) return;
			float age = state.ageInTicks;
			Draw draw = new Draw(pose, nodes, light);
			nodes.order(1).submitModelPart(getParentModel().root(), pose, Glow.now(CUBE_EYES), FULL, OverlayTexture.NO_OVERLAY, null);
			for (int x = -1; x <= 1; x += 2) {
				for (int z = -1; z <= 1; z += 2) {
					draw.solid("spike", x * 3.5f, 16.4f, z * 3.5f, 0.6f,
						new Matrix4f().rotationZ(x * 0.55f).rotateX(-z * 0.55f));
				}
				draw.solid("fang", x * 2.2f, 21.6f, -4.3f, 0.7f, new Matrix4f().rotationZ(TURN / 2 + x * 0.25f));
			}
			for (int i = 0; i < 3; i++) {
				float a = age * 0.05f + i * TURN / 3;
				float x = (float) Math.cos(a) * 7.5f;
				float z = (float) Math.sin(a) * 7.5f;
				float y = 20 + (float) Math.sin(age * 0.11f + i * 2) * 1.5f;
				draw.solid("rock", x, y, z, 0.7f, new Matrix4f().rotationY(age * 0.1f + i).rotateX(TURN / 8));
				draw.glow("mote", x, y - 1, z, 1, new Matrix4f().rotationY(-a));
			}
			embers(draw, age, 6, 6, 22);
		}
	}

	/** The rider: a crest of fire and plates of black rock. */
	public static final class Rider extends RenderLayer<ZombifiedPiglinRenderState, ZombifiedPiglinModel> {

		public Rider(RenderLayerParent<ZombifiedPiglinRenderState, ZombifiedPiglinModel> parent) {
			super(parent);
		}

		@Override
		public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, ZombifiedPiglinRenderState state,
				float yRot, float xRot) {
		Nudge.start();
			if (!wants(state, VoidlingFlag.MAGMA_RIDER)) return;
			float age = state.ageInTicks;
			Draw draw = new Draw(pose, nodes, light);
			ZombifiedPiglinModel model = getParentModel();
			float fit = state.isBaby ? 0.75f : 1;

			pose.pushPose();
			model.head.translateAndRotate(pose);
			for (int i = 0; i < 4; i++) {
				draw.glow("flame", 0, -7.8f * fit, -2.5f + i * 2,
					fit * (1.1f + (float) Math.sin(age * 0.5f + i * 1.9f) * 0.35f), new Matrix4f().rotationX(-0.45f));
			}
			for (int side = -1; side <= 1; side += 2) {
				draw.solid("spike", side * 4.5f * fit, -6 * fit, 0, 0.9f * fit, new Matrix4f().rotationZ(side * 0.8f));
			}
			pose.popPose();

			pose.pushPose();
			model.body.translateAndRotate(pose);
			for (int side = -1; side <= 1; side += 2) {
				draw.solid("plate", side * 5.5f * fit, 0, 0, fit, new Matrix4f().rotationZ(side * 0.35f));
				draw.solid("spike", side * 6.5f * fit, -0.5f, 0, 0.7f * fit, new Matrix4f().rotationZ(side * 0.6f));
			}
			draw.solid("rock", 0, 4 * fit, 3, fit, new Matrix4f().rotationZ(TURN / 8));
			draw.glow("mote", 0, 4 * fit, 4.3f, 2 * fit, new Matrix4f().rotationZ(TURN / 8));
			pose.popPose();
		}
	}

	private static void embers(Draw draw, float age, int count, float round, float from) {
		for (int i = 0; i < count; i++) {
			float up = (age * (0.015f + (i % 3) * 0.005f) + i * 0.19f) % 1;
			float a = i * 2.4f + age * 0.02f;
			draw.glow("mote", (float) Math.cos(a) * round, from - up * 16, (float) Math.sin(a) * round,
				1.3f * (1 - up), new Matrix4f().rotationY(-a));
		}
	}

	private record Draw(PoseStack pose, SubmitNodeCollector nodes, int light) {

		void solid(String name, float x, float y, float z, float scale, Matrix4f turn) {
			place(name, x, y, z, scale, turn, false);
		}

		void glow(String name, float x, float y, float z, float scale, Matrix4f turn) {
			place(name, x, y, z, scale, turn, true);
		}

		private void place(String name, float x, float y, float z, float scale, Matrix4f turn, boolean glow) {
			ModelPart part = pieces().getChild(name);
			pose.pushPose();
			pose.translate(x / 16, y / 16, z / 16);
			pose.mulPose(turn);
			pose.scale(scale, scale, scale);
			Nudge.apart(pose);
			nodes.submitModelPart(part, pose, Glow.now(SOLID), glow ? FULL : light, OverlayTexture.NO_OVERLAY, null);
			if (glow) nodes.order(1).submitModelPart(part, pose, Glow.now(GLOW), FULL, OverlayTexture.NO_OVERLAY, null);
			pose.popPose();
		}
	}

	private static Identifier id(String name) {
		return Identifier.fromNamespaceAndPath("sbbs", "textures/entity/" + name + ".png");
	}
}
