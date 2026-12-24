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

import java.util.HashMap;
import java.util.Map;

/**
 * The jointed arms and legs that stand in for an enderman's own, in the skin of its kind. The
 * pieces never change: each is turned on the stack, so that one set serves every mob in a frame.
 */
public class EndermanLimbs extends RenderLayer<EndermanRenderState, EndermanModel<EndermanRenderState>> {

	private static final int FULL = 0xF000F0;
	/** The forearm's length, to where the fingers start. */
	private static final float HAND = 14.5f;

	private record Skin(RenderType body, RenderType eyes) {
	}

	private final Map<Integer, Skin> skins = new HashMap<>();
	private final ModelPart upperArm;
	private final ModelPart forearm;
	private final ModelPart thigh;
	private final ModelPart shin;
	private final ModelPart finger;

	public EndermanLimbs(RenderLayerParent<EndermanRenderState, EndermanModel<EndermanRenderState>> parent) {
		super(parent);
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		// On the strip of the skin that the enderman's own limbs use.
		piece(root, "upper_arm", 0, -2, 15);
		piece(root, "forearm", 15, 0, 15);
		piece(root, "thigh", 0, 0, 15);
		piece(root, "shin", 16, 0, 14);
		root.addOrReplaceChild("finger", CubeListBuilder.create().texOffs(56, 26).addBox(-0.35f, 0, -0.35f, 0.7f, 4, 0.7f),
			PartPose.ZERO);
		ModelPart baked = LayerDefinition.create(mesh, 64, 32).bakeRoot();
		this.upperArm = baked.getChild("upper_arm");
		this.forearm = baked.getChild("forearm");
		this.thigh = baked.getChild("thigh");
		this.shin = baked.getChild("shin");
		this.finger = baked.getChild("finger");
	}

	private static void piece(PartDefinition root, String name, int v, float from, float length) {
		root.addOrReplaceChild(name, CubeListBuilder.create().texOffs(56, v).addBox(-1, from, -1, 2, length, 2), PartPose.ZERO);
	}

	private static Skin skinOf(int kind) {
		Identifier skin;
		if (kind == VoidlingFlag.EXTREMIST) skin = VoidlingModel.SKIN;
		else if (kind == VoidlingFlag.FANATIC) skin = FanaticModel.SKIN;
		else if (kind == VoidlingFlag.DEVOTEE) skin = MinibossModel.skin(kind);
		else if (kind == VoidlingFlag.MANIAC) skin = ManiacModel.SKIN;
		else if (kind == VoidlingFlag.RADICAL) skin = RadicalModel.SKIN;
		else if (kind >= VoidlingFlag.ZEALOT) skin = ZealotModel.skin(kind - VoidlingFlag.ZEALOT + 1);
		else skin = SeraphModel.skin(kind - VoidlingFlag.SERAPH + 1);
		Identifier eyes = Identifier.fromNamespaceAndPath(skin.getNamespace(), skin.getPath().replace(".png", "_eyes.png"));
		return new Skin(RenderTypes.entityCutout(skin), Glow.eyes(eyes));
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, EndermanRenderState state,
			float yRot, float xRot) {
		if (!EndermanPose.applies(state)) return;
		Skin skin = skins.computeIfAbsent(((VoidlingFlag) state).sbbs$voidling(), EndermanLimbs::skinOf);
		EndermanPose.Pose held = EndermanPose.of(state);
		EndermanModel<EndermanRenderState> model = getParentModel();
		if (((VoidlingFlag) state).sbbs$voidling() == VoidlingFlag.EXTREMIST) {
			skin = new Skin(skin.body, VoidlingModel.eyes(state.ageInTicks));
		}
		int hurt = OverlayTexture.pack(OverlayTexture.u(0), OverlayTexture.v(state.hasRedOverlay));
		limb(pose, nodes, skin, light, hurt, model.rightArm, held.rightArm(), upperArm, forearm, 13, held.claws());
		limb(pose, nodes, skin, light, hurt, model.leftArm, held.leftArm(), upperArm, forearm, 13, held.claws());
		limb(pose, nodes, skin, light, hurt, model.rightLeg, held.rightLeg(), thigh, shin, EndermanPose.THIGH, -1);
		limb(pose, nodes, skin, light, hurt, model.leftLeg, held.leftLeg(), thigh, shin, EndermanPose.THIGH, -1);
	}

	/** An upper half hanging from where the model's limb does, the lower half from its end, and fingers. */
	private void limb(PoseStack pose, SubmitNodeCollector nodes, Skin skin, int light, int overlay, ModelPart from,
			EndermanPose.Limb limb, ModelPart upper, ModelPart lower, float length, float claws) {
		pose.pushPose();
		pose.translate(from.x / 16, from.y / 16, from.z / 16);
		pose.mulPose(new Matrix4f().rotationZYX(limb.spread(), 0, limb.swing()));
		draw(pose, nodes, skin, light, overlay, upper);
		pose.translate(0, length / 16, 0);
		pose.mulPose(new Matrix4f().rotationX(limb.bend()));
		draw(pose, nodes, skin, light, overlay, lower);
		if (claws >= 0) {
			pose.translate(0, HAND / 16, 0);
			for (int i = -1; i <= 1; i++) {
				pose.pushPose();
				pose.translate(i * 0.7f / 16, 0, 0);
				pose.mulPose(new Matrix4f().rotationZYX(-i * claws, 0, -claws * (i == 0 ? 1.3f : 0.6f)));
				draw(pose, nodes, skin, light, overlay, finger);
				pose.popPose();
			}
		}
		pose.popPose();
	}

	private static void draw(PoseStack pose, SubmitNodeCollector nodes, Skin skin, int light, int overlay, ModelPart part) {
		nodes.submitModelPart(part, pose, Glow.now(skin.body), light, overlay, null);
		nodes.order(1).submitModelPart(part, pose, Glow.now(skin.eyes), FULL, overlay, null);
	}
}
