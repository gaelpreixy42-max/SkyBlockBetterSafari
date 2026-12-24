package dev.sbbs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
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
 * The pieces of the Crimson Isle's other mobs: Bladesoul, the Wither Spectre, the Kada Knight and
 * its bird, the Pack Magma Cube, the Magma Boss and Flare. One layer on every living renderer,
 * since what a mob of the server's is made of is not always known: it goes by the look the mob was
 * given, and finds a head and a body where there are some.
 */
public class NetherModel extends RenderLayer<LivingEntityRenderState, EntityModel<LivingEntityRenderState>> {

	private static final int FULL = 0xF000F0;
	private static final float TURN = (float) (Math.PI * 2);

	private record Skin(RenderType eyes, RenderType solid, RenderType glow) {
	}

	private static Skin skinOf(String eyes, String parts) {
		return new Skin(eyes == null ? null : Glow.eyes(id(eyes + "_eyes")),
			RenderTypes.entityCutout(id(parts + "_parts")), Glow.eyes(id(parts + "_parts")));
	}

	private final Skin bladesoul = skinOf("bladesoul", "bladesoul");
	private final Skin soulfire = skinOf("bladesoul_flame", "bladesoul_flame");
	private final Skin spectre = skinOf(null, "spectre");
	private final Skin knight = skinOf("kada", "kada");
	private final Skin steed = skinOf(null, "kada");
	private final Skin cube = skinOf("pack_cube", "pack_cube");
	private final Skin boss = skinOf("magma_boss", "magma_boss");
	private final Skin flare = skinOf("flare", "flare");
	private final Skin bull = skinOf("mushroom_bull", "mushroom_bull");
	private final ModelPart root;

	public NetherModel(RenderLayerParent<LivingEntityRenderState, EntityModel<LivingEntityRenderState>> parent) {
		super(parent);
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition top = mesh.getRoot();
		// The dark of each, then its pale, then what glows: the three bands of the parts textures.
		box(top, "hood", 0, -4.8f, -4.8f, -4.8f, 9.6f, 1.4f, 9.6f);
		box(top, "side", 0, -0.6f, -4, -4, 1.2f, 8, 8.8f);
		box(top, "back", 0, -4.8f, -4, -0.6f, 9.6f, 8, 1.2f);
		box(top, "rag", 0, -1.3f, 0, -0.3f, 2.6f, 7, 0.6f);
		box(top, "cloth", 0, -3.6f, 0, -0.3f, 7.2f, 6, 0.6f);
		box(top, "rock", 0, -1.5f, -1.5f, -1.5f, 3, 3, 3);
		box(top, "spire", 0, -0.7f, -3.5f, -0.7f, 1.4f, 3.5f, 1.4f);
		box(top, "mask", 16, -3.4f, -3.4f, -0.4f, 6.8f, 6.8f, 0.8f);
		box(top, "jaw", 16, -2.4f, -1, -0.5f, 4.8f, 2, 1);
		box(top, "blade", 16, -0.8f, -10, -0.3f, 1.6f, 11, 0.6f);
		box(top, "guard", 16, -2.2f, -0.5f, -0.6f, 4.4f, 1, 1.2f);
		box(top, "fang", 16, -0.5f, 0, -0.5f, 1, 2.4f, 1);
		box(top, "plate", 16, -2.4f, -1, -2.4f, 4.8f, 2, 4.8f);
		box(top, "lance", 16, -0.5f, -0.5f, -12, 1, 1, 20);
		box(top, "eye", 32, -0.8f, -0.5f, -0.3f, 1.6f, 1, 0.6f);
		box(top, "shard", 32, -0.5f, -2, -0.5f, 1, 4, 1);
		box(top, "gem", 32, -0.8f, -0.8f, -0.8f, 1.6f, 1.6f, 1.6f);
		box(top, "cap", 0, -3, -1.6f, -3, 6, 1.8f, 6);
		box(top, "stalk", 16, -0.8f, 0, -0.8f, 1.6f, 2.6f, 1.6f);
		box(top, "horn", 16, -1, -4, -1, 2, 4, 2);
		box(top, "mote", 32, -0.4f, -0.4f, -0.4f, 0.8f, 0.8f, 0.8f);
		this.root = LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	private static void box(PartDefinition parent, String name, int band, float x, float y, float z,
			float w, float h, float d) {
		parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(0, band).addBox(x, y, z, w, h, d),
			PartPose.ZERO);
	}

	/** The skin of ours a mob of this kind wears, for the renderers that have one to give. */
	public static Identifier skin(int kind) {
		String name = kind == VoidlingFlag.BLADESOUL ? "bladesoul" : kind == VoidlingFlag.BLADESOUL_FLAME ? "bladesoul_flame"
			: kind == VoidlingFlag.KADA_KNIGHT ? "kada" : kind == VoidlingFlag.PACK_CUBE ? "pack_cube"
			: kind == VoidlingFlag.MAGMA_BOSS ? "magma_boss" : kind == VoidlingFlag.MUSHROOM_BULL ? "mushroom_bull"
			: kind == VoidlingFlag.FLARE || kind == VoidlingFlag.FLARE_CROWN ? "flare" : null;
		return name == null ? null : id(name);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, LivingEntityRenderState state,
			float yRot, float xRot) {
		Nudge.start();
		if (!(state instanceof VoidlingFlag flag)) return;
		int kind = flag.sbbs$voidling();
		if (kind < VoidlingFlag.BLADESOUL || kind > VoidlingFlag.MUSHROOM_BULL || state.isBaby) return;
		// A spectre may well be an unseen body in seen clothes.
		if (state.isInvisible && kind != VoidlingFlag.SPECTRE) return;
		Skin skin = switch (kind) {
			case VoidlingFlag.BLADESOUL -> bladesoul;
			case VoidlingFlag.BLADESOUL_FLAME -> soulfire;
			case VoidlingFlag.SPECTRE -> spectre;
			case VoidlingFlag.KADA_KNIGHT -> knight;
			case VoidlingFlag.KADA_STEED -> steed;
			case VoidlingFlag.PACK_CUBE -> cube;
			case VoidlingFlag.MAGMA_BOSS -> boss;
			case VoidlingFlag.MUSHROOM_BULL -> bull;
			default -> flare;
		};
		EntityModel<LivingEntityRenderState> model = getParentModel();
		Object shape = model;
		float age = state.ageInTicks;
		Draw draw = new Draw(pose, nodes, root, skin, light);
		if (skin.eyes != null) {
			nodes.order(1).submitModelPart(model.root(), pose, Glow.now(skin.eyes), FULL, OverlayTexture.NO_OVERLAY, null);
		}
		ModelPart head = shape instanceof HumanoidModel<?> person ? person.head : null;
		ModelPart body = shape instanceof HumanoidModel<?> person ? person.body : null;
		switch (kind) {
			case VoidlingFlag.BLADESOUL -> bladesoul(pose, draw, body, age);
			case VoidlingFlag.BLADESOUL_FLAME -> motes(draw, age, 8, 8);
			case VoidlingFlag.SPECTRE -> spectre(pose, draw, head, body, age);
			case VoidlingFlag.KADA_KNIGHT -> knight(pose, draw, head, body, age);
			case VoidlingFlag.KADA_STEED -> steed(draw, age);
			case VoidlingFlag.PACK_CUBE -> crust(draw, age);
			case VoidlingFlag.MAGMA_BOSS -> lord(draw, age);
			case VoidlingFlag.MUSHROOM_BULL -> {
				into(pose, model.root().hasChild("head") ? model.root().getChild("head") : null);
				bullHead(draw, age);
				pose.popPose();
				bullBack(draw, age);
			}
			default -> flare(pose, draw, model.root(), kind == VoidlingFlag.FLARE_CROWN, age);
		}
	}

	private static void into(PoseStack pose, ModelPart part) {
		pose.pushPose();
		if (part != null) part.translateAndRotate(pose);
	}

	private static void motes(Draw draw, float age, int count, float radius) {
		for (int i = 0; i < count; i++) {
			float up = (age * (0.012f + (i % 3) * 0.004f) + i * 0.173f) % 1;
			float a = i * 2.4f + age * 0.02f;
			draw.glow("mote", (float) Math.cos(a) * radius, 22 - up * 26, (float) Math.sin(a) * radius, 1.4f * (1 - up),
				new Matrix4f().rotationY(-a));
		}
	}

	/** Spirit swords standing about it, turning, and two crossed on its back. */
	private void bladesoul(PoseStack pose, Draw draw, ModelPart body, float age) {
		into(pose, body);
		for (int side = -1; side <= 1; side += 2) {
			draw.solid("blade", -side * 4, 11, 3, 1.2f, new Matrix4f().rotationZ(side * 0.7f));
			draw.solid("guard", -side * 4, 11, 3, 1.2f, new Matrix4f().rotationZ(side * 0.7f));
			draw.solid("plate", side * 5.5f, 0.5f, 0, 0.9f, new Matrix4f().rotationZ(side * 0.4f));
		}
		pose.popPose();
		for (int i = 0; i < 4; i++) {
			float a = age * 0.05f + i * TURN / 4;
			float x = (float) Math.cos(a) * 13;
			float z = (float) Math.sin(a) * 13;
			float y = 14 + (float) Math.sin(age * 0.09f + i * 1.6f) * 2;
			draw.glow("shard", x, y - 3, z, 2.2f, new Matrix4f().rotationY(-a));
			draw.solid("guard", x, y + 1.6f, z, 0.8f, new Matrix4f().rotationY(-a + TURN / 4));
		}
		motes(draw, age, 6, 7);
	}

	/** A deep hood, a pale mask with red eyes, rags that trail, and violet wisps. */
	private void spectre(PoseStack pose, Draw draw, ModelPart head, ModelPart body, float age) {
		into(pose, head);
		draw.solid("hood", 0, -4.2f, 0, 1, new Matrix4f());
		draw.solid("back", 0, -4.2f, 4.6f, 1, new Matrix4f());
		for (int side = -1; side <= 1; side += 2) draw.solid("side", side * 4.6f, -4.2f, -0.2f, 1, new Matrix4f());
		draw.solid("mask", 0, -4, -4.4f, 1, new Matrix4f());
		draw.solid("jaw", 0, -0.2f, -4.4f, 1, new Matrix4f().rotationX(0.12f + (float) Math.sin(age * 0.1f) * 0.1f));
		for (int side = -1; side <= 1; side += 2) draw.glow("eye", side * 1.6f, -4.6f, -4.9f, 1, new Matrix4f().rotationZ(side * 0.2f));
		pose.popPose();
		into(pose, body);
		for (int i = 0; i < 8; i++) {
			float a = i * TURN / 8;
			float swing = 0.25f + (float) Math.sin(age * 0.09f + i * 1.3f) * 0.12f;
			draw.solid("rag", (float) Math.sin(a) * 3.4f, 9, (float) Math.cos(a) * 2.6f, 0.9f + (i % 3) * 0.2f,
				new Matrix4f().rotationY(a).rotateX(swing));
		}
		pose.popPose();
		for (int i = 0; i < 3; i++) {
			float a = -age * 0.06f + i * TURN / 3;
			for (int k = 0; k < 4; k++) {
				float b = a + k * 0.22f;
				draw.glow("gem", (float) Math.cos(b) * 10, 14 + (float) Math.sin(age * 0.1f + i * 2) * 3,
					(float) Math.sin(b) * 10, 0.9f - k * 0.18f, new Matrix4f().rotationY(-b));
			}
		}
	}

	/** A plumed helm, pauldrons and a lance. */
	private void knight(PoseStack pose, Draw draw, ModelPart head, ModelPart body, float age) {
		into(pose, head);
		draw.solid("plate", 0, -8.6f, 0, 2.15f, new Matrix4f());
		for (int side = -1; side <= 1; side += 2) draw.solid("spire", side * 5, -8, 0, 1, new Matrix4f().rotationZ(side * 0.7f));
		for (int i = 0; i < 3; i++) {
			draw.solid("rag", 0, -11.5f + i * 0.3f, 0.5f + i * 1.8f, 0.6f,
				new Matrix4f().rotationX(1.1f + i * 0.35f + (float) Math.sin(age * 0.14f + i) * 0.12f));
			draw.glow("gem", 0, -11.4f, -1 + i * 1.4f, 0.8f, new Matrix4f());
		}
		pose.popPose();
		into(pose, body);
		for (int side = -1; side <= 1; side += 2) draw.solid("plate", side * 5.6f, 0.4f, 0, 1.05f, new Matrix4f().rotationZ(side * 0.3f));
		draw.solid("cloth", 0, 1, 2.6f, 1.2f, new Matrix4f().rotationX(0.3f + (float) Math.sin(age * 0.1f) * 0.1f));
		draw.solid("lance", -7, 8, -3, 1, new Matrix4f().rotationX(-0.12f));
		draw.glow("shard", -7, 6.8f, -16, 1.2f, new Matrix4f().rotationX(TURN / 4));
		pose.popPose();
	}

	/** The bird it rides, in a knight's colours: a chanfron, a saddle cloth and its flaps. */
	private void steed(Draw draw, float age) {
		draw.solid("plate", 0, 8.6f, -5, 0.9f, new Matrix4f());
		draw.glow("shard", 0, 6.4f, -5.6f, 0.8f, new Matrix4f().rotationX(-0.4f));
		draw.solid("plate", 0, 12.6f, 0, 1.3f, new Matrix4f());
		for (int side = -1; side <= 1; side += 2) {
			draw.solid("cloth", side * 4.4f, 13, 0, 1, new Matrix4f().rotationY(TURN / 4)
				.rotateX(-side * (0.12f + (float) Math.sin(age * 0.3f) * 0.05f)));
			draw.glow("gem", side * 4.9f, 15.5f, 0, 0.9f, new Matrix4f().rotationX(TURN / 8));
		}
	}

	/** A crust of black stone on the cube, with spikes and brows. */
	private void crust(Draw draw, float age) {
		for (int i = 0; i < 4; i++) {
			float a = i * TURN / 4 + TURN / 8;
			draw.solid("spire", (float) Math.sin(a) * 3, 16.2f, (float) Math.cos(a) * 3, i % 2 == 0 ? 1.1f : 0.8f,
				new Matrix4f().rotationZ((float) Math.sin(a) * 0.45f).rotateX(-(float) Math.cos(a) * 0.45f));
		}
		draw.solid("jaw", 0, 16.5f, -4.2f, 1, new Matrix4f().rotationX(0.15f));
		for (int side = -1; side <= 1; side += 2) {
			draw.solid("rock", side * 4.3f, 21, side * 1.5f, 0.8f, new Matrix4f().rotationY(0.6f));
		}
		motes(draw, age, 5, 6);
	}

	/** The Magma Boss: a crown of obsidian, great horns and fangs, and rocks that circle it. */
	private void lord(Draw draw, float age) {
		for (int i = 0; i < 8; i++) {
			float a = i * TURN / 8;
			float x = (float) Math.sin(a) * 3.6f;
			float z = (float) Math.cos(a) * 3.6f;
			draw.solid("spire", x, 16.2f, z, i % 2 == 0 ? 0.85f : 0.55f,
				new Matrix4f().rotationZ((float) Math.sin(a) * 0.3f).rotateX(-(float) Math.cos(a) * 0.3f));
			if (i % 2 == 0) draw.glow("gem", x, 15.9f, z, 0.6f, new Matrix4f().rotationY(a));
		}
		for (int side = -1; side <= 1; side += 2) {
			draw.solid("spire", side * 4.8f, 18, -1, 1.2f, new Matrix4f().rotationZ(side * 1.1f));
			draw.solid("spire", side * 7.6f, 16.2f, -1, 0.9f, new Matrix4f().rotationZ(side * 0.3f));
			draw.solid("fang", side * 2.4f, 21, -4.4f, 0.8f, new Matrix4f());
			draw.solid("fang", side * 0.9f, 22.8f, -4.4f, 0.8f, new Matrix4f().rotationZ(TURN / 2));
		}
		for (int i = 0; i < 5; i++) {
			float a = age * 0.025f + i * TURN / 5;
			float y = 19 + (float) Math.sin(age * 0.06f + i * 2) * 3;
			draw.solid("rock", (float) Math.cos(a) * 8, y, (float) Math.sin(a) * 8, 0.55f,
				new Matrix4f().rotationY(age * 0.05f + i).rotateX(age * 0.04f));
			draw.glow("mote", (float) Math.cos(a - 0.2f) * 8, y, (float) Math.sin(a - 0.2f) * 8, 1.2f, new Matrix4f());
		}
		motes(draw, age, 8, 6);
	}

	/** Great horns sweeping up, and a golden ring through its nose. */
	private void bullHead(Draw draw, float age) {
		for (int side = -1; side <= 1; side += 2) {
			draw.solid("horn", side * 4, -3, -3, 1.3f, new Matrix4f().rotationZ(side * 1.35f));
			draw.solid("horn", side * 8.4f, -4, -3, 1, new Matrix4f().rotationZ(side * 0.45f));
			draw.solid("horn", side * 9.6f, -7.4f, -3.4f, 0.6f, new Matrix4f().rotationX(0.4f).rotateZ(-side * 0.1f));
			draw.solid("stalk", side * 1.2f, 3.2f, -7.4f, 0.55f, new Matrix4f());
		}
		draw.glow("gem", 0, 4.8f, -7.4f, 0.6f, new Matrix4f().rotationZ(TURN / 8));
		// A breath of spores from its nostrils.
		float out = (age * 0.03f) % 1;
		for (int side = -1; side <= 1; side += 2) {
			draw.glow("mote", side * (1.6f + out * 3), 2.6f + out * 2, -8 - out * 6, 1.5f * (1 - out), new Matrix4f());
		}
	}

	/** Toadstools grown along its spine, and their spores rising. */
	private void bullBack(Draw draw, float age) {
		float[][] grown = {{-3, -5, 1.1f}, {2.5f, -1, 0.8f}, {-1.5f, 4, 0.65f}, {3, 7, 1}};
		for (float[] one : grown) {
			float size = one[2];
			draw.solid("stalk", one[0], 2 - 2.6f * size, one[1], size, new Matrix4f().rotationZ(one[0] * 0.05f));
			draw.solid("cap", one[0], 2 - 2.4f * size, one[1], size, new Matrix4f().rotationZ(one[0] * 0.05f));
		}
		for (int i = 0; i < 8; i++) {
			float up = (age * (0.008f + (i % 3) * 0.003f) + i * 0.137f) % 1;
			float a = i * 2.4f + age * 0.015f;
			draw.glow("mote", (float) Math.cos(a) * 7, 4 - up * 16, (float) Math.sin(a) * 9, 1.3f * (1 - up),
				new Matrix4f().rotationY(-a));
		}
	}

	/** Tongues of flame circling each blaze of it, and a sunburst behind the topmost. */
	private void flare(PoseStack pose, Draw draw, ModelPart blaze, boolean crown, float age) {
		for (int i = 0; i < 6; i++) {
			float a = age * 0.09f + i * TURN / 6;
			draw.glow("shard", (float) Math.cos(a) * 11, 12 + (float) Math.sin(a * 2) * 3, (float) Math.sin(a) * 11,
				0.9f, new Matrix4f().rotationY(-a).rotateZ(0.5f));
		}
		if (crown) {
			into(pose, blaze.hasChild("head") ? blaze.getChild("head") : null);
			for (int i = 0; i < 10; i++) {
				float a = age * 0.03f + i * TURN / 10;
				draw.glow("shard", (float) Math.sin(a) * 8, -(float) Math.cos(a) * 8, 4.6f, i % 2 == 0 ? 1.4f : 0.8f,
					new Matrix4f().rotationZ(a));
			}
			pose.popPose();
		}
		motes(draw, age, 6, 9);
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
