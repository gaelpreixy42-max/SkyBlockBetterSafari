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

/**
 * The Voidling Extremist's own look: the enderman's model with horns and a crest on the head,
 * crystals on the shoulders, blades down the spine, a core in the chest and shards turning behind
 * its back. All of it, and the textures, made for SBBS.
 */
public class VoidlingModel extends RenderLayer<EndermanRenderState, EndermanModel<EndermanRenderState>> {

	public static final Identifier SKIN = id("voidling");
	private static final RenderType EYES = RenderTypes.eyes(id("voidling_eyes"));
	private static final RenderType HORN = RenderTypes.entityCutout(id("voidling_parts"));
	private static final RenderType GLOW = RenderTypes.eyes(id("voidling_parts"));
	/** The frames of its living light, and how many ticks each one stays. */
	private static final int FRAMES = 24;
	private static final float FRAME_TICKS = 1.6f;
	private static final RenderType[] EYE_FRAMES = frames("voidling_eyes_");
	private static final RenderType[] GLOW_FRAMES = frames("voidling_glow_");
	/** The light of something that lights itself. */
	private static final int FULL = 0xF000F0;
	private static final int SHARDS = 5;

	private final ModelPart horns;
	private final ModelPart crown;
	private final ModelPart shoulders;
	private final ModelPart spine;
	private final ModelPart core;
	private final ModelPart shard;

	public VoidlingModel(RenderLayerParent<EndermanRenderState, EndermanModel<EndermanRenderState>> parent) {
		super(parent);
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		// Horns: three pieces each side, sweeping out, up and back.
		PartDefinition horns = root.addOrReplaceChild("horns", CubeListBuilder.create(), PartPose.ZERO);
		for (int side = -1; side <= 1; side += 2) {
			PartDefinition first = horns.addOrReplaceChild("base" + side, box(0, -1.5f, -5, -1.5f, 3, 5, 3),
				PartPose.offsetAndRotation(side * 3.5f, -6.5f, 0, -0.15f, 0, side * 0.95f));
			PartDefinition second = first.addOrReplaceChild("mid", box(0, -1, -5, -1, 2, 5, 2),
				PartPose.offsetAndRotation(0, -4.5f, 0, -0.35f, 0, -side * 0.6f));
			second.addOrReplaceChild("tip", box(0, -0.5f, -5, -0.5f, 1, 5, 1),
				PartPose.offsetAndRotation(0, -4.5f, 0, -0.35f, 0, -side * 0.45f));
		}

		PartDefinition crown = root.addOrReplaceChild("crown", CubeListBuilder.create(), PartPose.ZERO);
		for (int i = -1; i <= 1; i++) {
			int tall = i == 0 ? 5 : 3;
			crown.addOrReplaceChild("spike" + i, box(32, -0.5f, -tall, -0.5f, 1, tall, 1),
				PartPose.offsetAndRotation(i * 2.2f, -8, -2.5f, 0.2f, 0, i * 0.35f));
		}

		PartDefinition shoulders = root.addOrReplaceChild("shoulders", CubeListBuilder.create(), PartPose.ZERO);
		for (int side = -1; side <= 1; side += 2) {
			shoulders.addOrReplaceChild("plate" + side, box(0, -2.5f, -1, -2.5f, 5, 2, 5),
				PartPose.offsetAndRotation(side * 5, 0.5f, 0, 0, 0, side * 0.25f));
			shoulders.addOrReplaceChild("big" + side, box(32, -1, -6, -1, 2, 6, 2),
				PartPose.offsetAndRotation(side * 5.5f, 0, 0, 0.1f, 0.8f, side * 0.45f));
			shoulders.addOrReplaceChild("small" + side, box(32, -0.5f, -4, -0.5f, 1, 4, 1),
				PartPose.offsetAndRotation(side * 6.8f, 0.5f, 1, -0.2f, 0.8f, side * 0.95f));
		}

		PartDefinition spine = root.addOrReplaceChild("spine", CubeListBuilder.create(), PartPose.ZERO);
		for (int i = 0; i < 4; i++) {
			int tall = 6 - i;
			spine.addOrReplaceChild("blade" + i, box(i % 2 == 0 ? 0 : 32, -0.5f, -tall, -1, 1, tall, 2),
				PartPose.offsetAndRotation(0, 2 + i * 2.8f, 2, -1.05f, 0, 0));
		}

		// Centred on itself, so that it can beat.
		root.addOrReplaceChild("core", box(32, -1.5f, -1.5f, -1.5f, 3, 3, 3), PartPose.ZERO);
		PartDefinition shard = root.addOrReplaceChild("shard", CubeListBuilder.create(), PartPose.ZERO);
		shard.addOrReplaceChild("gem", box(32, -1, -1, -1, 2, 2, 2),
			PartPose.offsetAndRotation(0, 0, 0, 0.615f, 0, 0.785f));
		shard.addOrReplaceChild("point", box(32, -0.5f, -3, -0.5f, 1, 6, 1), PartPose.ZERO);

		ModelPart baked = LayerDefinition.create(mesh, 64, 32).bakeRoot();
		this.horns = baked.getChild("horns");
		this.crown = baked.getChild("crown");
		this.shoulders = baked.getChild("shoulders");
		this.spine = baked.getChild("spine");
		this.core = baked.getChild("core");
		this.shard = baked.getChild("shard");
	}

	private static CubeListBuilder box(int u, float x, float y, float z, float w, float h, float d) {
		return CubeListBuilder.create().texOffs(u, 0).addBox(x, y, z, w, h, d);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, EndermanRenderState state,
			float yRot, float xRot) {
		Nudge.start();
		if (!(state instanceof VoidlingFlag flag) || flag.sbbs$voidling() != VoidlingFlag.EXTREMIST || state.isInvisible) return;
		EndermanModel<EndermanRenderState> model = getParentModel();
		int overlay = OverlayTexture.NO_OVERLAY;
		float age = state.ageInTicks;
		float beat = (float) Math.sin(age * 0.18f);

		pose.pushPose();
		model.head.translateAndRotate(pose);
		Nudge.apart(pose);
		nodes.submitModelPart(horns, pose, HORN, light, overlay, null);
		nodes.submitModelPart(crown, pose, HORN, FULL, overlay, null);
		nodes.order(1).submitModelPart(crown, pose, glow(age), FULL, overlay, null);
		pose.popPose();

		pose.pushPose();
		model.body.translateAndRotate(pose);
		Nudge.apart(pose);
		nodes.submitModelPart(shoulders, pose, HORN, light, overlay, null);
		nodes.submitModelPart(spine, pose, HORN, light, overlay, null);

		pose.pushPose();
		pose.translate(0, 4.5f / 16, -2.2f / 16);
		pose.scale(1 + beat * 0.18f, 1 + beat * 0.18f, 0.6f);
		nodes.submitModelPart(core, pose, HORN, FULL, overlay, null);
		nodes.order(1).submitModelPart(core, pose, glow(age), FULL, overlay, null);
		pose.popPose();

		// A wheel of shards turning behind the back.
		for (int i = 0; i < SHARDS; i++) {
			float angle = age * 0.035f + i * (float) (Math.PI * 2 / SHARDS);
			pose.pushPose();
			pose.translate(Math.cos(angle) * 8 / 16, (1 + Math.sin(angle) * 9 + Math.sin(age * 0.1f + i) * 0.6f) / 16,
				5.5f / 16);
			pose.scale(0.75f, 0.75f, 0.75f);
			// Each points outwards from the middle of the wheel.
			pose.mulPose(new org.joml.Matrix4f().rotationZ(angle + (float) (Math.PI / 2)));
			nodes.submitModelPart(shard, pose, HORN, FULL, overlay, null);
			nodes.order(1).submitModelPart(shard, pose, glow(age), FULL, overlay, null);
			pose.popPose();
		}
		pose.popPose();

		// The skin's own light: the veins and the eyes.
		nodes.order(1).submitModelPart(model.head, pose, eyes(age), FULL, overlay, null);
		nodes.order(1).submitModelPart(model.body, pose, eyes(age), FULL, overlay, null);
		nodes.order(1).submitModelPart(model.rightArm, pose, eyes(age), FULL, overlay, null);
		nodes.order(1).submitModelPart(model.leftArm, pose, eyes(age), FULL, overlay, null);
		nodes.order(1).submitModelPart(model.rightLeg, pose, eyes(age), FULL, overlay, null);
		nodes.order(1).submitModelPart(model.leftLeg, pose, eyes(age), FULL, overlay, null);
	}

	private static RenderType[] frames(String name) {
		RenderType[] frames = new RenderType[FRAMES];
		for (int i = 0; i < FRAMES; i++) frames[i] = RenderTypes.eyes(id(name + i));
		return frames;
	}

	private static int frame(float age) {
		return Math.floorMod((int) (age / FRAME_TICKS), FRAMES);
	}

	/** The light over its skin at this moment: moving, unless the setting holds it still. */
	static RenderType eyes(float age) {
		return ConfigManager.get().mobs.animatedTextures ? EYE_FRAMES[frame(age)] : EYES;
	}

	private static RenderType glow(float age) {
		return ConfigManager.get().mobs.animatedTextures ? GLOW_FRAMES[frame(age)] : GLOW;
	}

	private static Identifier id(String name) {
		return Identifier.fromNamespaceAndPath("sbbs", "textures/entity/" + name + ".png");
	}
}
