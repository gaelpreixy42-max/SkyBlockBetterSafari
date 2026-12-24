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
 * The Zealot's own look, a keeper of the End's portal: end stone horns and shoulders, a third eye
 * and two eyes of ender circling it. The Bruiser is heavier and red; the Special one, told by the
 * portal frame it carries, is gilded and crowned. Made for SBBS.
 *
 * <p>Zealots come in crowds, so the pieces are few. Nothing stands in front of the hands: the one
 * that carries a block is told apart by it, and it must look as it always does.
 */
public class ZealotModel extends RenderLayer<EndermanRenderState, EndermanModel<EndermanRenderState>> {

	public static final int KINDS = 3;
	private static final String[] FILES = {"zealot", "zealot_bruiser", "zealot_special"};

	private record Skin(RenderType eyes, RenderType solid, RenderType glow) {
	}

	private final Skin[] skins = new Skin[KINDS];
	private static final int FULL = 0xF000F0;
	private static final float TURN = (float) (Math.PI * 2);

	private final ModelPart root;

	public ZealotModel(RenderLayerParent<EndermanRenderState, EndermanModel<EndermanRenderState>> parent) {
		super(parent);
		for (int i = 0; i < KINDS; i++) {
			skins[i] = new Skin(Glow.eyes(id(FILES[i] + "_eyes")), RenderTypes.entityCutout(id(FILES[i] + "_parts")),
				Glow.eyes(id(FILES[i] + "_parts")));
		}
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition top = mesh.getRoot();
		// End stone, then the frame's green-grey, then what glows: the three bands of the texture.
		box(top, "horn", 0, -0.7f, -4, -0.7f, 1.4f, 4, 1.4f);
		box(top, "tip", 0, -0.4f, -3, -0.4f, 0.8f, 3, 0.8f);
		box(top, "shoulder", 0, -2, -1, -2.6f, 4, 2, 5.2f);
		box(top, "guard", 16, -1.7f, -3, -1.7f, 3.4f, 6, 3.4f);
		box(top, "socket", 16, -1.5f, -1.5f, -0.4f, 3, 3, 0.8f);
		box(top, "cap", 16, -1.2f, -1.6f, -1.2f, 2.4f, 1, 2.4f);
		box(top, "eye", 32, -0.8f, -0.8f, -0.8f, 1.6f, 1.6f, 1.6f);
		box(top, "mote", 32, -0.35f, -0.35f, -0.35f, 0.7f, 0.7f, 0.7f);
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

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, EndermanRenderState state,
			float yRot, float xRot) {
		Nudge.start();
		if (!(state instanceof VoidlingFlag flag) || state.isInvisible) return;
		int kind = flag.sbbs$voidling() - VoidlingFlag.ZEALOT + 1;
		if (kind < 1 || kind > KINDS) return;
		Skin skin = skins[kind - 1];
		boolean bruiser = kind == 2;
		boolean special = kind == 3;
		EndermanModel<EndermanRenderState> model = getParentModel();
		float age = state.ageInTicks;

		for (ModelPart part : new ModelPart[] {model.head, model.body, model.rightArm, model.leftArm, model.rightLeg,
				model.leftLeg}) {
			nodes.order(1).submitModelPart(part, pose, Glow.now(skin.eyes), FULL, OverlayTexture.NO_OVERLAY, null);
		}

		pose.pushPose();
		model.head.translateAndRotate(pose);
		for (int side = -1; side <= 1; side += 2) {
			place(pose, nodes, skin, "horn", side * 4.2f, -6.5f, 0, 1, new Matrix4f().rotationZ(side * 0.75f), light, false);
			place(pose, nodes, skin, "tip", side * 6.8f, -9.2f, 0, 1.1f, new Matrix4f().rotationZ(side * 0.15f), light, false);
		}
		if (bruiser) {
			// A second, heavier pair of horns, swept forward.
			for (int side = -1; side <= 1; side += 2) {
				place(pose, nodes, skin, "horn", side * 4.6f, -3, -1, 1.3f, new Matrix4f().rotationZ(side * 1.5f), light, false);
				place(pose, nodes, skin, "tip", side * 9.6f, -3.6f, -1.6f, 1.6f,
					new Matrix4f().rotationZ(side * 0.3f).rotateX(0.5f), light, false);
			}
		}
		if (special) {
			// A crown of lights, turning.
			for (int i = 0; i < 10; i++) {
				float a = age * 0.05f + i * TURN / 10;
				place(pose, nodes, skin, i % 2 == 0 ? "tip" : "mote", (float) Math.sin(a) * 6, -10, (float) Math.cos(a) * 6,
					i % 2 == 0 ? 0.9f : 1.6f, new Matrix4f(), light, i % 2 != 0);
			}
		}
		// The eye of ender above it.
		float bob = (float) Math.sin(age * 0.1f) * 0.6f;
		place(pose, nodes, skin, "eye", 0, -12 + bob, 0, 1.3f, new Matrix4f().rotationY(age * 0.08f).rotateZ(TURN / 8),
			light, true);
		pose.popPose();

		pose.pushPose();
		model.body.translateAndRotate(pose);
		for (int side = -1; side <= 1; side += 2) {
			place(pose, nodes, skin, "shoulder", side * 5, 0.4f, 0, bruiser ? 1.5f : 1, new Matrix4f().rotationZ(side * 0.3f), light,
				false);
			if (bruiser) {
				place(pose, nodes, skin, "tip", side * 8, -1.4f, 1.5f, 1.3f, new Matrix4f().rotationZ(side * 0.4f), light, false);
				place(pose, nodes, skin, "tip", side * 8, -1.4f, -1.5f, 1.3f, new Matrix4f().rotationZ(side * 0.4f), light, false);
			}
			place(pose, nodes, skin, "tip", side * 6, -0.2f, 0, 1, new Matrix4f().rotationZ(side * 0.7f), light, false);
		}
		// A portal's eye set in its back.
		place(pose, nodes, skin, "socket", 0, 4, 2.4f, 1.2f, new Matrix4f().rotationZ(TURN / 8), light, false);
		place(pose, nodes, skin, "eye", 0, 4, 2.9f, 1, new Matrix4f(), light, true);
		pose.popPose();

		// The Bruiser's arm guards, above the hands and whatever they hold.
		if (bruiser) {
			for (ModelPart arm : new ModelPart[] {model.rightArm, model.leftArm}) {
				pose.pushPose();
				arm.translateAndRotate(pose);
				place(pose, nodes, skin, "guard", 0, 10, 0, 1, new Matrix4f(), light, false);
				pose.popPose();
			}
		}

		// Eyes circling, each under its little cap: two, or four about the Special one.
		int eyes = special ? 4 : 2;
		for (int i = 0; i < eyes; i++) {
			float a = age * 0.05f + i * TURN / eyes;
			float x = (float) Math.cos(a) * 11;
			float z = (float) Math.sin(a) * 11;
			float y = -8 + (float) Math.sin(age * 0.09f + i * 3) * 2;
			place(pose, nodes, skin, "eye", x, y, z, 1.1f, new Matrix4f().rotationY(-a), light, true);
			place(pose, nodes, skin, "cap", x, y, z, 1, new Matrix4f().rotationY(-a), light, false);
			for (int k = 1; k <= 3; k++) {
				float behind = a - k * 0.22f;
				place(pose, nodes, skin, "mote", (float) Math.cos(behind) * 11, y + k * 0.4f, (float) Math.sin(behind) * 11,
					1.2f - k * 0.25f, new Matrix4f().rotationY(-behind), light, true);
			}
		}
	}

	private void place(PoseStack pose, SubmitNodeCollector nodes, Skin skin, String name, float x, float y, float z, float scale,
			Matrix4f turn, int light, boolean glow) {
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

	private static Identifier id(String name) {
		return Identifier.fromNamespaceAndPath("sbbs", "textures/entity/" + name + ".png");
	}
}
