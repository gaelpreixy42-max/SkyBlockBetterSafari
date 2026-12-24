package dev.sbbs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.sbbs.client.WitherLords.Lord;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.monster.wither.WitherBossModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.WitherRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

import java.util.EnumMap;
import java.util.Map;

/**
 * The looks of the four wither lords, each on the wither's own shape: Maxor carries energy
 * crystals, Storm rods and lightning, Goldor plate and swords, Necron horns, a cloak and skulls.
 * All of it, and the textures, made for SBBS.
 */
public class WitherLordModel extends RenderLayer<WitherRenderState, WitherBossModel> {

	private static final int FULL = 0xF000F0;
	private static final float TURN = (float) (Math.PI * 2);

	private record Skin(RenderType eyes, RenderType solid, RenderType glow) {
	}

	private final Map<Lord, Skin> skins = new EnumMap<>(Lord.class);
	private final ModelPart solid;
	/** The same pieces in the same places, holding only the boxes that light themselves. */
	private final ModelPart lit;

	public WitherLordModel(RenderLayerParent<WitherRenderState, WitherBossModel> parent) {
		super(parent);
		for (Lord lord : Lord.values()) {
			skins.put(lord, new Skin(Glow.eyes(id(lord.file + "_eyes")),
				RenderTypes.entityCutout(id(lord.file + "_parts")), Glow.eyes(id(lord.file + "_parts"))));
		}
		MeshDefinition solidMesh = new MeshDefinition();
		MeshDefinition litMesh = new MeshDefinition();
		build(new Node(solidMesh.getRoot(), litMesh.getRoot()));
		this.solid = LayerDefinition.create(solidMesh, 64, 64).bakeRoot();
		this.lit = LayerDefinition.create(litMesh, 64, 64).bakeRoot();
	}

	/** The wither's own texture for this lord. */
	public static Identifier skin(Lord lord) {
		return id(lord.file);
	}

	/**
	 * The pieces, named lord_piece. Head pieces are measured
	 * from the middle head's centre, body pieces from the same point lower down the wither.
	 */
	private static void build(Node root) {
		// Maxor: a crest of crystals, two great ones on the shoulders.
		Node maxorHead = group(root, "maxor_head");
		for (int i = -1; i <= 1; i++) {
			int tall = i == 0 ? 8 : 5;
			add(maxorHead, "crest" + i, true, -1, -tall, -1, 2, tall, 2, i * 3, -3.8f, 0, -0.15f, 0.78f, i * 0.4f);
		}
		Node maxorBody = group(root, "maxor_body");
		for (int side = -1; side <= 1; side += 2) {
			add(maxorBody, "mount" + side, false, -2, -1, -2, 4, 2, 4, side * 9, 4, 1, 0, 0, 0);
			add(maxorBody, "great" + side, true, -1.5f, -9, -1.5f, 3, 9, 3, side * 9.5f, 4, 1, -0.2f, 0.78f, side * 0.35f);
			add(maxorBody, "lesser" + side, true, -1, -5, -1, 2, 5, 2, side * 11.5f, 4.5f, 2, -0.4f, 0.78f, side * 0.8f);
		}
		add(root, "maxor_gem", true, -1.5f, -1.5f, -1.5f, 3, 3, 3, 0, 0, 0, 0.615f, 0, 0.785f);

		// Storm: two bent rods on the head, pylons on the shoulders.
		Node stormHead = group(root, "storm_head");
		for (int side = -1; side <= 1; side += 2) {
			Node rod = add(stormHead, "rod" + side, false, -0.8f, -5, -0.8f, 1.6f, 5, 1.6f, side * 3, -4, 0, 0, 0, side * 0.7f);
			Node bend = add(rod, "bend", true, -0.6f, -4, -0.6f, 1.2f, 4, 1.2f, 0, -5, 0, 0, 0, -side * 1.3f);
			add(bend, "tip", true, -0.5f, -4, -0.5f, 1, 4, 1, 0, -4, 0, 0, 0, side * 1.1f);
		}
		Node stormBody = group(root, "storm_body");
		for (int side = -1; side <= 1; side += 2) {
			add(stormBody, "pylon" + side, false, -1.5f, -7, -1.5f, 3, 7, 3, side * 9, 4, 1, 0, 0, side * 0.15f);
			for (int k = 0; k < 3; k++) {
				add(stormBody, "coil" + side + k, true, -2.2f, -0.4f, -2.2f, 4.4f, 0.8f, 4.4f, side * (9 + k * 0.3f), 2.5f - k * 2, 1, 0, 0, side * 0.15f);
			}
		}
		add(root, "storm_bolt", true, -0.4f, -3, -0.4f, 0.8f, 3.4f, 0.8f, 0, 0, 0, 0, 0, 0.5f);
		add(root, "storm_bolt2", true, -0.4f, 0, -0.4f, 0.8f, 3.4f, 0.8f, 0, 0, 0, 0, 0, -0.5f);

		// Goldor: a crowned helmet, plate over the shoulders and chest.
		Node goldorHead = group(root, "goldor_head");
		add(goldorHead, "cap", false, -4.6f, -5.2f, -4.6f, 9.2f, 1.6f, 9.2f, 0, 0, 0, 0, 0, 0);
		for (int i = -2; i <= 2; i++) {
			add(goldorHead, "point" + i, i % 2 == 0, -0.7f, -(4 - Math.abs(i)), -0.7f, 1.4f, 4 - Math.abs(i), 1.4f, i * 2.1f, -5.2f, -3.6f, 0, 0, i * 0.12f);
		}
		Node goldorBody = group(root, "goldor_body");
		for (int side = -1; side <= 1; side += 2) {
			add(goldorBody, "pauldron" + side, false, -3.5f, -1.5f, -3, 7, 3, 6, side * 8, 3.6f, 1, 0, 0, side * 0.3f);
			add(goldorBody, "rim" + side, true, -3.8f, 1.3f, -3.3f, 7.6f, 0.8f, 6.6f, side * 8, 3.6f, 1, 0, 0, side * 0.3f);
			add(goldorBody, "spike" + side, false, -1, -5, -1, 2, 5, 2, side * 10, 3, 1, 0, 0, side * 0.6f);
		}
		add(goldorBody, "chest", false, -4, 7, -2.6f, 8, 7, 1.4f, 0, 0, 0, 0.15f, 0, 0);
		add(goldorBody, "emblem", true, -1.4f, 9, -3.2f, 2.8f, 2.8f, 0.8f, 0, 0, 0, 0.15f, 0, 0);
		Node sword = add(root, "goldor_sword", false, -0.8f, -9, -0.4f, 1.6f, 11, 0.8f, 0, 0, 0, 0, 0, 0);
		add(sword, "edge", true, -0.3f, -10.5f, -0.5f, 0.6f, 11, 1, 0, 0, 0, 0, 0, 0);
		add(sword, "guard", false, -2.5f, 2, -0.8f, 5, 1.2f, 1.6f, 0, 0, 0, 0, 0, 0);
		add(sword, "grip", false, -0.5f, 3.2f, -0.5f, 1, 3.5f, 1, 0, 0, 0, 0, 0, 0);

		// Necron: great horns, a crown of spikes, a torn cloak and skulls in attendance.
		Node necronHead = group(root, "necron_head");
		for (int side = -1; side <= 1; side += 2) {
			Node horn = add(necronHead, "horn" + side, false, -1.5f, -6, -1.5f, 3, 6, 3, side * 3.6f, -2.5f, 0, -0.1f, 0, side * 1.1f);
			Node mid = add(horn, "mid", false, -1.1f, -6, -1.1f, 2.2f, 6, 2.2f, 0, -5.5f, 0, -0.3f, 0, -side * 0.75f);
			add(mid, "tip", true, -0.6f, -5, -0.6f, 1.2f, 5, 1.2f, 0, -5.5f, 0, -0.3f, 0, -side * 0.55f);
		}
		for (int i = -1; i <= 1; i++) {
			add(necronHead, "crown" + i, true, -0.6f, -4, -0.6f, 1.2f, 4, 1.2f, i * 2, -4, -3.4f, 0.25f, 0, i * 0.3f);
		}
		Node necronBody = group(root, "necron_body");
		add(necronBody, "collar", false, -7, 2.6f, 1.5f, 14, 3, 2, 0, 0, 0, 0, 0, 0);
		for (int side = -1; side <= 1; side += 2) {
			add(necronBody, "fang" + side, false, -1, -6, -1, 2, 6, 2, side * 9, 4, 1, -0.3f, 0, side * 0.7f);
		}
		Node cloak = add(root, "necron_cloak", false, -7, 0, 0, 14, 15, 0.8f, 0, 0, 0, 0, 0, 0);
		int[] tatters = {7, 4, 9, 3, 6};
		for (int i = 0; i < 5; i++) {
			add(cloak, "tatter" + i, false, -7 + i * 2.9f, 15, 0, 2.2f, tatters[i], 0.8f, 0, 0, 0, 0, 0, 0);
		}
		Node skull = add(root, "necron_skull", false, -2, -2, -2, 4, 4, 4, 0, 0, 0, 0, 0, 0);
		add(skull, "eye_left", true, -1.4f, -0.6f, -2.2f, 1, 1, 0.4f, 0, 0, 0, 0, 0, 0);
		add(skull, "eye_right", true, 0.4f, -0.6f, -2.2f, 1, 1, 0.4f, 0, 0, 0, 0, 0, 0);
		add(root, "necron_core", true, -1.5f, -1.5f, -1.5f, 3, 3, 3, 0, 0, 0, 0.615f, 0, 0.785f);
	}

	/** A place in both trees. */
	private record Node(PartDefinition solid, PartDefinition lit) {
	}

	/** A piece, ready to draw. */
	private record Piece(ModelPart solid, ModelPart lit) {
	}

	private static Node group(Node parent, String name) {
		return new Node(parent.solid.addOrReplaceChild(name, CubeListBuilder.create(), PartPose.ZERO),
			parent.lit.addOrReplaceChild(name, CubeListBuilder.create(), PartPose.ZERO));
	}

	/** One box. Glowing ones take the crystal half of the texture. */
	private static Node add(Node parent, String name, boolean glow, float x, float y, float z,
			float w, float h, float d, float px, float py, float pz, float rx, float ry, float rz) {
		CubeListBuilder box = CubeListBuilder.create().texOffs(0, glow ? 32 : 0).addBox(x, y, z, w, h, d);
		PartPose pose = PartPose.offsetAndRotation(px, py, pz, rx, ry, rz);
		return new Node(parent.solid.addOrReplaceChild(name, box, pose),
			parent.lit.addOrReplaceChild(name, glow ? box : CubeListBuilder.create(), pose));
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, WitherRenderState state,
			float yRot, float xRot) {
		Nudge.start();
		if (!(state instanceof WitherLordFlag flag) || state.isInvisible) return;
		Lord lord = flag.sbbs$lord();
		if (lord == null) return;
		Skin skin = skins.get(lord);
		ModelPart wither = getParentModel().root();
		ModelPart head = wither.getChild("center_head");
		float age = state.ageInTicks;
		Draw draw = new Draw(pose, nodes, skin, light);

		// The veins and eyes of the wither's own shape.
		for (String name : new String[] {"center_head", "left_head", "right_head", "shoulders", "ribcage", "tail"}) {
			nodes.order(1).submitModelPart(wither.getChild(name), pose, Glow.now(skin.eyes), FULL, OverlayTexture.NO_OVERLAY, null);
		}

		pose.pushPose();
		head.translateAndRotate(pose);
		draw.part(piece(lord.file + "_head"));
		pose.popPose();

		switch (lord) {
			case MAXOR -> {
				draw.part(piece("maxor_body"));
				float beat = 1 + (float) Math.sin(age * 0.2f) * 0.2f;
				draw.at(0, 10, -3, beat, new Matrix4f().rotationY(age * 0.08f), piece("maxor_gem"));
				// Crystals circling the whole wither.
				for (int i = 0; i < 4; i++) {
					float a = age * 0.05f + i * TURN / 4;
					draw.at((float) Math.cos(a) * 17, 7 + (float) Math.sin(age * 0.1f + i * 2) * 3,
						(float) Math.sin(a) * 17, 0.85f, new Matrix4f().rotationY(age * 0.15f), piece("maxor_gem"));
				}
			}
			case STORM -> {
				draw.part(piece("storm_body"));
				// Bolts that jump from place to place round it, a few at a time.
				int beat = (int) (age / 2);
				for (int i = 0; i < 7; i++) {
					double seed = Math.sin((i * 31 + beat * 17) * 12.9898) * 43758.5453;
					float jump = (float) (seed - Math.floor(seed));
					if (jump < 0.35f) continue;
					float a = i * TURN / 7 + age * 0.03f;
					float x = (float) Math.cos(a) * (13 + jump * 5);
					float z = (float) Math.sin(a) * (13 + jump * 5);
					float y = jump * 18 - 4;
					draw.at(x, y, z, 1, new Matrix4f().rotationY(-a), piece("storm_bolt"));
					draw.at(x, y, z, 1, new Matrix4f().rotationY(-a), piece("storm_bolt2"));
				}
			}
			case GOLDOR -> {
				draw.part(piece("goldor_body"));
				for (int i = 0; i < 6; i++) {
					float a = age * 0.045f + i * TURN / 6;
					draw.at((float) Math.cos(a) * 18, 9 + (float) Math.sin(age * 0.09f + i) * 1.5f,
						(float) Math.sin(a) * 18, 0.9f, new Matrix4f().rotationY(-a + TURN / 4).rotateZ(TURN / 2),
						piece("goldor_sword"));
				}
			}
			case NECRON -> {
				draw.part(piece("necron_body"));
				float beat = 1 + (float) Math.sin(age * 0.15f) * 0.25f;
				draw.at(0, 10, -3, beat, new Matrix4f(), piece("necron_core"));
				draw.at(0, 4, 3.5f, 1, new Matrix4f().rotationX(0.3f + (float) Math.sin(age * 0.07f) * 0.12f),
					piece("necron_cloak"));
				for (int i = 0; i < 3; i++) {
					float a = age * 0.04f + i * TURN / 3;
					float x = (float) Math.cos(a) * 18;
					float z = (float) Math.sin(a) * 18;
					// Facing outwards.
					draw.at(x, 6 + (float) Math.sin(age * 0.11f + i * 2) * 2.5f, z, 1,
						new Matrix4f().rotationY(-a - TURN / 4), piece("necron_skull"));
				}
			}
		}
	}

	private Piece piece(String name) {
		return new Piece(solid.getChild(name), lit.getChild(name));
	}

	/** Submits a piece and everything on it, the glowing ones a second time so that they shine. */
	private record Draw(PoseStack pose, SubmitNodeCollector nodes, Skin skin, int light) {

		void at(float x, float y, float z, float scale, Matrix4f turn, Piece part) {
			pose.pushPose();
			pose.translate(x / 16, y / 16, z / 16);
			pose.mulPose(turn);
			pose.scale(scale, scale, scale);
			Nudge.apart(pose);
			part(part);
			pose.popPose();
		}

		void part(Piece part) {
			nodes.submitModelPart(part.solid, pose, Glow.now(skin.solid), light, OverlayTexture.NO_OVERLAY, null);
			nodes.order(1).submitModelPart(part.lit, pose, Glow.now(skin.glow), FULL, OverlayTexture.NO_OVERLAY, null);
		}
	}

	private static Identifier id(String name) {
		return Identifier.fromNamespaceAndPath("sbbs", "textures/entity/" + name + ".png");
	}
}
