package dev.sbbs.client;

import com.mojang.blaze3d.vertex.PoseStack;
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
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

/**
 * Two of the End: the Obsidian Defender, bristling with its stone and with slabs of it turning as
 * shields, and the Seer, horned, ringed with light and watched over by two eyes. Made for SBBS.
 *
 * <p>The server gives both a block for a head and black armor, so the pieces stand clear of them,
 * and none goes near the Seer's bow.
 */
public class EndGuardModel<S extends HumanoidRenderState, M extends HumanoidModel<S>> extends RenderLayer<S, M> {

	public static final int KINDS = 2;
	private static final String[] FILES = {"obsidian_defender", "seer"};
	private static final int FULL = 0xF000F0;
	private static final float TURN = (float) (Math.PI * 2);

	private record Skin(RenderType eyes, RenderType solid, RenderType glow) {
	}

	private final Skin[] skins = new Skin[KINDS];
	private final ModelPart root;

	public EndGuardModel(RenderLayerParent<S, M> parent) {
		super(parent);
		for (int i = 0; i < KINDS; i++) {
			skins[i] = new Skin(Glow.eyes(id(FILES[i] + "_eyes")), RenderTypes.entityCutout(id(FILES[i] + "_parts")),
				Glow.eyes(id(FILES[i] + "_parts")));
		}
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition top = mesh.getRoot();
		// The body of the pieces, then their trim, then what glows: the three bands of the texture.
		box(top, "shard", 0, -1, -5, -1, 2, 5, 2);
		box(top, "slab", 0, -2.5f, -3.5f, -0.6f, 5, 7, 1.2f);
		box(top, "rim", 16, -2.8f, -0.4f, -0.8f, 5.6f, 0.8f, 1.6f);
		box(top, "horn", 16, -0.6f, -4, -0.6f, 1.2f, 4, 1.2f);
		box(top, "orb", 32, -1.3f, -1.3f, -1.3f, 2.6f, 2.6f, 2.6f);
		box(top, "pupil", 0, -0.5f, -0.9f, -0.3f, 1, 1.8f, 0.6f);
		box(top, "mote", 32, -0.4f, -0.4f, -0.4f, 0.8f, 0.8f, 0.8f);
		this.root = LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	private static void box(PartDefinition parent, String name, int band, float x, float y, float z,
			float w, float h, float d) {
		parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(0, band).addBox(x, y, z, w, h, d),
			PartPose.ZERO);
	}

	public static Identifier skin(int kind) {
		return id(FILES[kind - 1]);
	}

	/** 1 for the Defender, 2 for the Seer, 0 for any other. */
	public static int kind(Object state) {
		if (!(state instanceof VoidlingFlag flag)) return 0;
		int kind = flag.sbbs$voidling() - VoidlingFlag.DEFENDER + 1;
		return kind >= 1 && kind <= KINDS ? kind : 0;
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, S state, float yRot, float xRot) {
		Nudge.start();
		int kind = kind(state);
		if (kind == 0 || state.isInvisible) return;
		Skin skin = skins[kind - 1];
		M model = getParentModel();
		float age = state.ageInTicks;
		Draw draw = new Draw(pose, nodes, root, skin, light);

		for (ModelPart part : new ModelPart[] {model.head, model.body}) {
			nodes.order(1).submitModelPart(part, pose, Glow.now(skin.eyes), FULL, OverlayTexture.NO_OVERLAY, null);
		}
		if (kind == 1) defender(model, pose, draw, age);
		else seer(model, pose, draw, age);
	}

	private void defender(M model, PoseStack pose, Draw draw, float age) {
		pose.pushPose();
		model.head.translateAndRotate(pose);
		// A crest of its stone over the block on its head, each point lit at its tip.
		spike(draw, 0, -11.8f, 0, 1.3f, 0);
		for (int side = -1; side <= 1; side += 2) {
			spike(draw, side * 4.5f, -11, 0, 1, side * 0.6f);
		}
		pose.popPose();

		pose.pushPose();
		model.body.translateAndRotate(pose);
		for (int side = -1; side <= 1; side += 2) {
			spike(draw, side * 6.5f, -0.5f, 0, 1.7f, side * 0.6f);
			spike(draw, side * 7.5f, 1.5f, 1, 1.2f, side * 1.2f);
			draw.solid("shard", side * 2, 3, 3.4f, 1, new Matrix4f().rotationZ(side * 0.4f).rotateX(-1.1f));
		}
		draw.glow("mote", 0, 5, 3.6f, 3, new Matrix4f().rotationZ(TURN / 8));
		pose.popPose();

		// Three shields of obsidian going round it.
		for (int i = 0; i < 3; i++) {
			float a = age * 0.045f + i * TURN / 3;
			float x = (float) Math.sin(a) * 13;
			float z = (float) Math.cos(a) * 13;
			float y = 8 + (float) Math.sin(age * 0.1f + i * 2) * 1.5f;
			Matrix4f face = new Matrix4f().rotationY(a);
			draw.solid("slab", x, y, z, 1, face);
			draw.solid("rim", x, y - 3.5f, z, 1, face);
			draw.solid("rim", x, y + 3.5f, z, 1, face);
			draw.glow("mote", x * 1.06f, y, z * 1.06f, 1.6f, new Matrix4f().rotationY(a).rotateZ(TURN / 8));
		}
	}

	/** A point of obsidian leaning by the angle given, with its light at the tip. */
	private void spike(Draw draw, float x, float y, float z, float scale, float lean) {
		draw.solid("shard", x, y, z, scale, new Matrix4f().rotationZ(lean));
		float reach = 5.4f * scale;
		draw.glow("mote", x + (float) Math.sin(lean) * reach, y - (float) Math.cos(lean) * reach, z, 1.3f,
			new Matrix4f().rotationZ(lean));
	}

	private void seer(M model, PoseStack pose, Draw draw, float age) {
		pose.pushPose();
		model.head.translateAndRotate(pose);
		// Tall horns and a ring of light.
		for (int side = -1; side <= 1; side += 2) {
			draw.solid("horn", side * 4.6f, -8, 0, 1.2f, new Matrix4f().rotationZ(side * 0.55f));
			draw.solid("horn", side * 6.9f, -11.2f, 0, 1, new Matrix4f().rotationZ(side * -0.15f));
		}
		for (int i = 0; i < 10; i++) {
			float a = i * TURN / 10 + age * 0.06f;
			draw.glow("mote", (float) Math.sin(a) * 4.5f, -12.5f, (float) Math.cos(a) * 4.5f, 1.2f,
				new Matrix4f().rotationY(a));
		}
		pose.popPose();

		// A portal's mark on its back.
		pose.pushPose();
		model.body.translateAndRotate(pose);
		for (int i = 0; i < 6; i++) {
			float a = i * TURN / 6 + age * 0.03f;
			draw.glow("mote", (float) Math.cos(a) * 3, 5 + (float) Math.sin(a) * 3, 3.6f, 1.1f,
				new Matrix4f().rotationZ(a));
		}
		pose.popPose();

		// Two eyes that watch from either side of it, looking where it looks.
		for (int side = -1; side <= 1; side += 2) {
			float y = 1 + (float) Math.sin(age * 0.09f + side) * 1.5f;
			draw.glow("orb", side * 11, y, 2, 1.2f, new Matrix4f());
			draw.solid("pupil", side * 11, y, 0.3f, 1.2f, new Matrix4f());
			for (int k = 1; k <= 2; k++) {
				draw.glow("mote", side * 11, y + k * 2.4f, 2, 1.2f - k * 0.3f, new Matrix4f().rotationZ(TURN / 8));
			}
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
