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
 * The Old Wolf of the Ruins: white about the muzzle, a ragged beard and ruff, one good eye, a
 * rusted shackle with what is left of its chain, and an arrow it never got rid of.
 */
public class OldWolfModel extends RenderLayer<WolfRenderState, WolfModel> {

	private static final int FULL = 0xF000F0;
	private static final float TURN = (float) (Math.PI * 2);
	private static final String[] PARTS = {"head", "body", "upper_body", "right_hind_leg", "left_hind_leg",
		"right_front_leg", "left_front_leg", "tail"};

	private final RenderType eyes;
	private final RenderType solid;
	private final RenderType glow;
	private final ModelPart root;

	public OldWolfModel(RenderLayerParent<WolfRenderState, WolfModel> parent) {
		super(parent);
		eyes = Glow.eyes(id("old_wolf_eyes"));
		solid = RenderTypes.entityCutout(id("old_wolf_parts"));
		glow = Glow.eyes(id("old_wolf_parts"));
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition top = mesh.getRoot();
		// Hair, then iron and wood, then what glows: the three bands of the parts texture.
		box(top, "tuft", 0, -0.5f, 0, -0.5f, 1, 3, 1);
		box(top, "fang", 0, -0.3f, 0, -0.3f, 0.6f, 1.6f, 0.6f);
		box(top, "feather", 0, -0.8f, -1, -0.15f, 1.6f, 2, 0.3f);
		box(top, "shaft", 16, -0.3f, -5, -0.3f, 0.6f, 5, 0.6f);
		box(top, "band", 16, -4.4f, -0.6f, -0.6f, 8.8f, 1.2f, 1.2f);
		box(top, "link", 16, -0.6f, -0.3f, -0.3f, 1.2f, 0.6f, 0.6f);
		box(top, "mote", 32, -0.4f, -0.4f, -0.4f, 0.8f, 0.8f, 0.8f);
		this.root = LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	private static void box(PartDefinition parent, String name, int band, float x, float y, float z,
			float w, float h, float d) {
		parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(0, band).addBox(x, y, z, w, h, d),
			PartPose.ZERO);
	}

	public static Identifier skin() {
		return id("old_wolf");
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, WolfRenderState state,
			float yRot, float xRot) {
		Nudge.start();
		if (!(state instanceof VoidlingFlag flag) || state.isInvisible || state.isBaby) return;
		if (flag.sbbs$voidling() != VoidlingFlag.OLD_WOLF) return;
		ModelPart wolf = getParentModel().root();
		float age = state.ageInTicks;

		for (String part : PARTS) {
			nodes.order(1).submitModelPart(wolf.getChild(part), pose, Glow.now(eyes), FULL, OverlayTexture.NO_OVERLAY, null);
		}

		pose.pushPose();
		wolf.getChild("head").translateAndRotate(pose);
		// The head's pivot is a pixel off its middle, which is at x 1. Its beard swings a little.
		for (int i = -2; i <= 2; i++) {
			float sway = (float) Math.sin(age * 0.09f + i) * 0.08f;
			solid(pose, nodes, light, "tuft", 1 + i * 0.8f, 2.6f, -2.6f + Math.abs(i) * 0.5f, 0.9f - Math.abs(i) * 0.12f,
				new Matrix4f().rotationZ(-i * 0.12f + sway));
		}
		for (int side = -1; side <= 1; side += 2) {
			// Drooping brows and whiskers at the jaw; one fang long, the other broken.
			solid(pose, nodes, light, "tuft", 1 + side * 2.6f, -1.8f, -2.4f, 0.55f, new Matrix4f().rotationZ(-side * 1.0f));
			solid(pose, nodes, light, "tuft", 1 + side * 2.9f, 1.0f, -0.6f, 0.6f, new Matrix4f().rotationZ(-side * 0.55f));
		}
		solid(pose, nodes, light, "fang", 0, 2.6f, -4.4f, 1.1f, new Matrix4f());
		solid(pose, nodes, light, "fang", 2, 2.6f, -4.4f, 0.5f, new Matrix4f());
		pose.popPose();

		// A shaggy ruff hanging about its neck and chest.
		for (int side = -1; side <= 1; side += 2) {
			for (int i = 0; i < 3; i++) {
				solid(pose, nodes, light, "tuft", side * 3.7f, 13.4f + i * 1.6f, -3.6f + i * 0.9f, 0.75f,
					new Matrix4f().rotationZ(-side * 0.45f).rotateX(0.3f));
			}
		}
		for (int i = -1; i <= 1; i++) {
			solid(pose, nodes, light, "tuft", i * 2, 16.6f, -4.6f, 1.2f - Math.abs(i) * 0.25f, new Matrix4f().rotationX(0.25f));
		}

		// The shackle, and the last of its chain.
		solid(pose, nodes, light, "band", 0, 10, -5.8f, 1, new Matrix4f());
		solid(pose, nodes, light, "band", 0, 17, -5.8f, 1, new Matrix4f());
		for (int side = -1; side <= 1; side += 2) {
			solid(pose, nodes, light, "band", side * 4.1f, 13.5f, -5.8f, 0.82f, new Matrix4f().rotationZ(TURN / 4));
		}
		for (int i = 0; i < 4; i++) {
			float sway = (float) Math.sin(age * 0.08f + i * 0.6f) * i * 0.25f;
			solid(pose, nodes, light, "link", sway, 18.2f + i * 1.05f, -6, 1,
				new Matrix4f().rotationZ(TURN / 4).rotateX(i % 2 * TURN / 4));
		}

		// The arrow in its flank.
		Matrix4f arrow = new Matrix4f().rotationZ(0.75f).rotateX(-0.45f);
		solid(pose, nodes, light, "shaft", 2.2f, 12.2f, 3.5f, 1, arrow);
		for (int i = 0; i < 2; i++) {
			pose.pushPose();
			pose.translate(2.2f / 16, 12.2f / 16, 3.5f / 16);
			pose.mulPose(arrow);
			solid(pose, nodes, light, "feather", 0, -4.4f, 0, 1, new Matrix4f().rotationY(i * TURN / 4));
			pose.popPose();
		}

		// A little dust of the Ruins about its paws.
		for (int i = 0; i < 4; i++) {
			float up = (age * (0.008f + (i % 2) * 0.003f) + i * 0.261f) % 1;
			float a = i * 2.4f + age * 0.012f;
			place(pose, nodes, FULL, "mote", (float) Math.cos(a) * 6, 23 - up * 8, (float) Math.sin(a) * 7, 0.8f * (1 - up),
				new Matrix4f().rotationY(-a), true);
		}
	}

	private void solid(PoseStack pose, SubmitNodeCollector nodes, int light, String name, float x, float y, float z,
			float scale, Matrix4f turn) {
		place(pose, nodes, light, name, x, y, z, scale, turn, false);
	}

	private void place(PoseStack pose, SubmitNodeCollector nodes, int light, String name, float x, float y, float z,
			float scale, Matrix4f turn, boolean shines) {
		ModelPart part = root.getChild(name);
		pose.pushPose();
		pose.translate(x / 16, y / 16, z / 16);
		pose.mulPose(turn);
		pose.scale(scale, scale, scale);
		Nudge.apart(pose);
		nodes.submitModelPart(part, pose, Glow.now(solid), light, OverlayTexture.NO_OVERLAY, null);
		if (shines) nodes.order(1).submitModelPart(part, pose, Glow.now(glow), FULL, OverlayTexture.NO_OVERLAY, null);
		pose.popPose();
	}

	private static Identifier id(String name) {
		return Identifier.fromNamespaceAndPath("sbbs", "textures/entity/" + name + ".png");
	}
}
