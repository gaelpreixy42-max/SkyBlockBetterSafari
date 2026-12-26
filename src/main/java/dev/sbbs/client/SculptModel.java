package dev.sbbs.client;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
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
 * Looks laid out as data: the pieces of a mob, each fixed to one of the model's own parts so that
 * it moves with it, with a sheet painted for them and another for the mob itself. Both are made by
 * the scripts in testworld/sculpt.
 */
public class SculptModel extends RenderLayer<LivingEntityRenderState, EntityModel<LivingEntityRenderState>> {

	/** In the order of the rare mobs' numbers from {@link VoidlingFlag#BEAST}. */
	private static final String[] LOOKS = {"arachne", "brood", "broodmother", "protector", "vanquisher", "horseman",
		"inquisitor", "champion", "minotaur", "gaia", "lynx", "thunder", "jawbus", "automaton", "bal", "yog",
		"sludge", "kuudra"};
	/** And the slayer minibosses, in the order of their numbers from {@link VoidlingFlag#MINI}. */
	private static final String[] MINIS = {"sycophant", "champion", "deformed", "atchampion", "atrevenant", "vermin",
		"beast", "mutant", "jockey", "viscount", "enforcer", "follower", "alpha", "devotee", "flaredemon",
		"kindleheart", "burningsoul"};
	private static final int FULL = 0xF000F0;
	private static final float DEGREES = (float) (Math.PI / 180);

	private record Sheet(int width, int height, float fine, List<Cube> cubes) {
	}

	private record Cube(String bone, int u, int v, float[] at, float[] from, float[] size, float[] rot, float grow,
			boolean glow, Anim anim) {
	}

	private record Anim(String type, float amp, float phase) {
	}

	private record Piece(Cube cube, ModelPart part) {
	}

	private record Look(List<Piece> pieces, float fine, RenderType solid, RenderType glow, RenderType skinGlow) {
	}

	private static final Map<String, Look> built = new java.util.HashMap<>();

	public SculptModel(RenderLayerParent<LivingEntityRenderState, EntityModel<LivingEntityRenderState>> parent) {
		super(parent);
	}

	public static boolean has(int kind) {
		String name = name(kind);
		return name != null && SculptModel.class.getResource("/assets/sbbs/sculpt/" + name + ".json") != null;
	}

	/** The name of the look for this kind of mob, or null if it has none. */
	private static String name(int kind) {
		if (kind == VoidlingFlag.RADICAL) return "radical";
		if (kind == VoidlingFlag.MANIAC) return "maniac";
		int beast = kind - VoidlingFlag.BEAST;
		if (beast >= 0 && beast < LOOKS.length) return LOOKS[beast];
		int mini = kind - VoidlingFlag.MINI;
		// The first five, the Revenant's, keep the pieces of MinibossModel.
		return mini >= 5 && mini < MINIS.length ? "mini_" + MINIS[mini] : null;
	}

	/** The mob's own repainted skin. */
	public static Identifier skin(int kind) {
		return id(name(kind) + "_skin");
	}

	private static Identifier id(String name) {
		return Identifier.fromNamespaceAndPath("sbbs", "textures/entity/sculpt/" + name + ".png");
	}

	private static Look load(String name) {
		List<Piece> pieces = new ArrayList<>();
		float fine = 0;
		try (InputStream in = SculptModel.class.getResourceAsStream("/assets/sbbs/sculpt/" + name + ".json")) {
			if (in != null) {
				Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8);
				Sheet sheet = new Gson().fromJson(reader, Sheet.class);
				fine = sheet.fine;
				for (Cube cube : sheet.cubes) {
					MeshDefinition mesh = new MeshDefinition();
					mesh.getRoot().addOrReplaceChild("cube", CubeListBuilder.create().texOffs(cube.u, cube.v)
						.addBox(cube.from[0], cube.from[1], cube.from[2], cube.size[0], cube.size[1], cube.size[2],
							// Each a hair larger than the last: faces in one plane would flicker.
							new CubeDeformation(cube.grow + 0.012f + 0.003f * (pieces.size() % 19))), PartPose.ZERO);
					pieces.add(new Piece(cube,
						LayerDefinition.create(mesh, sheet.width, sheet.height).bakeRoot().getChild("cube")));
				}
			}
		} catch (java.io.IOException e) {
			// Without its pieces the mob still has its skin.
		}
		return new Look(pieces, fine, RenderTypes.entityCutout(id(name)), RenderTypes.eyes(id(name + "_glow")),
			RenderTypes.eyes(id(name + "_skin_glow")));
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, LivingEntityRenderState state,
			float yRot, float xRot) {
		if (!(state instanceof VoidlingFlag flag) || !has(flag.sbbs$voidling()) || state.isInvisible || state.isBaby) return;
		Look look = built.computeIfAbsent(name(flag.sbbs$voidling()), SculptModel::load);
		ModelPart root = getParentModel().root();
		float age = state.ageInTicks;
		int overlay = OverlayTexture.pack(OverlayTexture.u(0), OverlayTexture.v(state.hasRedOverlay));
		nodes.order(1).submitModelPart(root, pose, look.skinGlow, FULL, OverlayTexture.NO_OVERLAY, null);
		for (Piece piece : look.pieces) {
			Cube cube = piece.cube;
			boolean loose = cube.bone.equals("root");
			if (!loose && !root.hasChild(cube.bone)) continue;
			pose.pushPose();
			// Some models are grown or shrunk at their root, and their pieces must be too.
			root.translateAndRotate(pose);
			if (!loose) root.getChild(cube.bone).translateAndRotate(pose);
			else if (look.fine > 0) {
				pose.translate(0, 1.5f, 0);
				pose.scale(1 / look.fine, 1 / look.fine, 1 / look.fine);
			}
			// What circles the mob turns about it before being put in its place.
			if (cube.anim != null && cube.anim.type.equals("orbit")) {
				pose.mulPose(new Matrix4f().rotationY(age * cube.anim.amp + cube.anim.phase));
			}
			pose.translate(cube.at[0] / 16, cube.at[1] / 16, cube.at[2] / 16);
			pose.mulPose(new Matrix4f().rotationZYX(cube.rot[2] * DEGREES, cube.rot[1] * DEGREES, cube.rot[0] * DEGREES));
			if (cube.anim != null && !cube.anim.type.equals("orbit")) {
				float wave = (float) Math.sin(age * 0.11f + cube.anim.phase) * cube.anim.amp;
				if (cube.anim.type.equals("sway")) pose.mulPose(new Matrix4f().rotationX(wave));
				// A wheel turns about its own pin.
				else if (cube.anim.type.equals("spin")) pose.mulPose(new Matrix4f().rotationZ(age * cube.anim.amp + cube.anim.phase));
				else pose.scale(1 + wave, 1 + wave, 1 + wave);
			}
			nodes.submitModelPart(piece.part, pose, look.solid, light, overlay, null);
			if (cube.glow) nodes.order(1).submitModelPart(piece.part, pose, look.glow, FULL, OverlayTexture.NO_OVERLAY, null);
			pose.popPose();
		}
	}
}
