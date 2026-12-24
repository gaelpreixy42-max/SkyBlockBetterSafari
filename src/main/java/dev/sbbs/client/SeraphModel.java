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
 * The Voidgloom Seraph's own looks, one a tier: wings of blades that beat behind it, more of them
 * the higher the tier, then a crown and halos. As many gems on its chest as its tier. The wings
 * and halos are behind and above it, so that what the fight shows in front stays in plain sight.
 */
public class SeraphModel extends RenderLayer<EndermanRenderState, EndermanModel<EndermanRenderState>> {

	public static final int TIERS = 4;
	private static final int FULL = 0xF000F0;
	private static final float TURN = (float) (Math.PI * 2);
	/** The lengths of a wing's blades, from the top one down. */
	private static final int[] BLADES = {16, 14, 11, 8};
	/** Height and length of each pair of wings, by tier. */
	private static final float[][][] PAIRS = {
		{{0.35f, 0.6f}},
		{{0.45f, 0.95f}},
		{{0.75f, 1.05f}, {-0.35f, 0.8f}},
		{{0.95f, 1.2f}, {0.15f, 1.05f}, {-0.75f, 0.85f}},
	};

	private record Skin(RenderType eyes, RenderType solid, RenderType glow) {
	}

	private final Skin[] skins = new Skin[TIERS];
	private final ModelPart[] blade = new ModelPart[BLADES.length];
	private final ModelPart[] edge = new ModelPart[BLADES.length];
	private final ModelPart root;

	public SeraphModel(RenderLayerParent<EndermanRenderState, EndermanModel<EndermanRenderState>> parent) {
		super(parent);
		for (int i = 0; i < TIERS; i++) {
			String file = "seraph" + (i + 1);
			skins[i] = new Skin(Glow.eyes(id(file + "_eyes")), RenderTypes.entityCutout(id(file + "_parts")),
				Glow.eyes(id(file + "_parts")));
		}
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition top = mesh.getRoot();
		for (int i = 0; i < BLADES.length; i++) {
			box(top, "blade" + i, false, 0, -1.6f, -0.3f, BLADES[i], 3, 0.6f);
			box(top, "edge" + i, true, 2, 1.4f, -0.2f, BLADES[i], 1, 0.4f);
		}
		box(top, "horn", false, -0.7f, -5, -0.7f, 1.4f, 5, 1.4f);
		box(top, "spike", true, -0.5f, -3.5f, -0.5f, 1, 3.5f, 1);
		box(top, "bead", true, -0.6f, -0.4f, -0.6f, 1.2f, 0.8f, 1.2f);
		box(top, "gem", true, -0.6f, -0.6f, -0.4f, 1.2f, 1.2f, 0.8f);
		box(top, "shard", true, -0.7f, -2.5f, -0.7f, 1.4f, 5, 1.4f);
		box(top, "pauldron", false, -2.5f, -1, -2.5f, 5, 2, 5);
		this.root = LayerDefinition.create(mesh, 64, 64).bakeRoot();
		for (int i = 0; i < BLADES.length; i++) {
			blade[i] = root.getChild("blade" + i);
			edge[i] = root.getChild("edge" + i);
		}
	}

	private static void box(PartDefinition parent, String name, boolean glow, float x, float y, float z,
			float w, float h, float d) {
		parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(0, glow ? 32 : 0).addBox(x, y, z, w, h, d),
			PartPose.ZERO);
	}

	public static Identifier skin(int tier) {
		return id("seraph" + tier);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, EndermanRenderState state,
			float yRot, float xRot) {
		Nudge.start();
		if (!(state instanceof VoidlingFlag flag) || state.isInvisible) return;
		int tier = flag.sbbs$voidling() - VoidlingFlag.SERAPH + 1;
		if (tier < 1 || tier > TIERS) return;
		Skin skin = skins[tier - 1];
		EndermanModel<EndermanRenderState> model = getParentModel();
		float age = state.ageInTicks;
		Draw draw = new Draw(pose, nodes, skin, light);

		for (ModelPart part : new ModelPart[] {model.head, model.body, model.rightArm, model.leftArm, model.rightLeg,
				model.leftLeg}) {
			nodes.order(1).submitModelPart(part, pose, Glow.now(skin.eyes), FULL, OverlayTexture.NO_OVERLAY, null);
		}

		pose.pushPose();
		model.head.translateAndRotate(pose);
		// Horns from the second tier, longer each time; a crown at the fourth.
		if (tier >= 2) {
			for (int side = -1; side <= 1; side += 2) {
				draw.solid(root.getChild("horn"), side * 3.6f, -7, 0.5f, 0.55f + tier * 0.15f,
					new Matrix4f().rotationX(-0.45f).rotateZ(side * 0.75f));
			}
		}
		if (tier == 4) {
			for (int i = -2; i <= 2; i++) {
				draw.glow(root.getChild("spike"), i * 1.7f, -8, -3.4f, i == 0 ? 1.4f : 1 - Math.abs(i) * 0.12f,
					new Matrix4f().rotationZ(i * 0.16f));
			}
		}
		// Halos: one at the third tier, two turning against each other at the fourth.
		for (int ring = 0; ring < tier - 2; ring++) {
			int beads = ring == 0 ? 12 : 18;
			float radius = ring == 0 ? 6 : 9;
			for (int i = 0; i < beads; i++) {
				float a = age * (ring == 0 ? 0.07f : -0.05f) + i * TURN / beads;
				draw.glow(root.getChild("bead"), (float) Math.cos(a) * radius, -13.5f - ring * 1.5f,
					(float) Math.sin(a) * radius, 1, new Matrix4f().rotationY(-a));
			}
		}
		pose.popPose();

		pose.pushPose();
		model.body.translateAndRotate(pose);
		for (int i = 0; i < tier; i++) {
			draw.glow(root.getChild("gem"), (i - (tier - 1) / 2f) * 1.9f, 10.5f, -2.4f, 1,
				new Matrix4f().rotationZ(TURN / 8));
		}
		for (int side = -1; side <= 1; side += 2) {
			draw.solid(root.getChild("pauldron"), side * 5, 0.5f, 0, 0.8f + tier * 0.08f,
				new Matrix4f().rotationZ(side * 0.35f));
		}
		int pair = 0;
		for (float[] shape : PAIRS[tier - 1]) {
			// Each pair beats a moment after the one above it.
			float beat = (float) Math.sin(age * 0.11f - pair * 0.8f);
			for (int side = -1; side <= 1; side += 2) {
				for (int i = 0; i < BLADES.length; i++) {
					float lift = shape[0] - i * 0.24f + beat * 0.14f;
					Matrix4f turn = new Matrix4f().rotationY(-side * (0.45f + beat * 0.2f))
						.rotateZ(side > 0 ? -lift : TURN / 2 + lift)
						// Turned round, the left blades are upside down: rolled back, they mirror the right.
						.rotateX(side > 0 ? 0 : TURN / 2);
					draw.lit(blade[i], side * 2.5f, 2.5f + pair * 1.5f, 2.6f + pair * 0.4f, shape[1], turn);
					draw.glow(edge[i], side * 2.5f, 2.5f + pair * 1.5f, 2.6f + pair * 0.4f, shape[1], turn);
				}
			}
			pair++;
		}
		if (tier == 4) {
			for (int i = 0; i < 4; i++) {
				float a = age * 0.04f + i * TURN / 4;
				draw.glow(root.getChild("shard"), (float) Math.cos(a) * 15,
					12 + (float) Math.sin(age * 0.1f + i * 2) * 3, (float) Math.sin(a) * 15, 1,
					new Matrix4f().rotationY(age * 0.1f).rotateZ(0.3f));
			}
		}
		pose.popPose();
	}

	private record Draw(PoseStack pose, SubmitNodeCollector nodes, Skin skin, int light) {

		void solid(ModelPart part, float x, float y, float z, float scale, Matrix4f turn) {
			place(part, x, y, z, scale, turn, false);
		}

		/** Plain, but seen in the dark. */
		void lit(ModelPart part, float x, float y, float z, float scale, Matrix4f turn) {
			new Draw(pose, nodes, skin, FULL).solid(part, x, y, z, scale, turn);
		}

		void glow(ModelPart part, float x, float y, float z, float scale, Matrix4f turn) {
			place(part, x, y, z, scale, turn, true);
		}

		private void place(ModelPart part, float x, float y, float z, float scale, Matrix4f turn, boolean glow) {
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
