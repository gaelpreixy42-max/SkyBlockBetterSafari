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
 * The rare mobs and bosses of the islands: Arachne and her brood, the golems, the mythological
 * creatures, the great sea creatures, the Crystal Hollows' dwellers and Kuudra.
 */
public class BeastModel extends RenderLayer<LivingEntityRenderState, EntityModel<LivingEntityRenderState>> {

	private static final String[] NAMES = {"arachne", "brood", "broodmother", "protector", "vanquisher", "horseman",
		"inquisitor", "champion", "minotaur", "gaia", "lynx", "thunder", "jawbus", "automaton", "bal", "yog",
		"sludge", "kuudra"};
	private static final int FULL = 0xF000F0;
	private static final float TURN = (float) (Math.PI * 2);

	private record Skin(RenderType eyes, RenderType solid, RenderType glow) {
	}

	/** Where the head and the back of a shape are, in its own measures. */
	private record Shape(String head, float top, float front, float backY, float backZ, float size) {
	}

	private final Skin[] skins = new Skin[NAMES.length];
	private final ModelPart root;

	public BeastModel(RenderLayerParent<LivingEntityRenderState, EntityModel<LivingEntityRenderState>> parent) {
		super(parent);
		for (int i = 0; i < NAMES.length; i++) {
			String name = "beast_" + NAMES[i];
			// Those with no skin of ours have no eyes to light either.
			boolean bare = NAMES[i].equals("horseman") || NAMES[i].equals("sludge");
			skins[i] = new Skin(bare ? null : Glow.eyes(id(name + "_eyes")), RenderTypes.entityCutout(id(name + "_parts")),
				Glow.eyes(id(name + "_parts")));
		}
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition top = mesh.getRoot();
		// Dark, then pale, then what glows: the three bands of the parts textures.
		box(top, "hood", 0, -4.8f, -0.8f, -4.8f, 9.6f, 1.6f, 9.6f);
		box(top, "plate", 0, -2.2f, -1.2f, -2.6f, 4.4f, 2.4f, 5.2f);
		box(top, "spike", 0, -0.7f, -4, -0.7f, 1.4f, 4, 1.4f);
		box(top, "rock", 0, -1.5f, -1.5f, -1.5f, 3, 3, 3);
		box(top, "cloth", 0, -3.6f, 0, -0.3f, 7.2f, 8, 0.6f);
		box(top, "horn", 16, -0.9f, -4, -0.9f, 1.8f, 4, 1.8f);
		box(top, "blade", 16, -0.8f, -10, -0.3f, 1.6f, 11, 0.6f);
		box(top, "guard", 16, -2.2f, -0.5f, -0.6f, 4.4f, 1, 1.2f);
		box(top, "link", 16, -0.6f, -0.3f, -0.3f, 1.2f, 0.6f, 0.6f);
		box(top, "skull", 16, -1.8f, -1.8f, -1.8f, 3.6f, 3.6f, 3.6f);
		box(top, "pole", 16, -0.3f, -14, -0.3f, 0.6f, 14, 0.6f);
		box(top, "gem", 32, -0.8f, -0.8f, -0.8f, 1.6f, 1.6f, 1.6f);
		box(top, "shard", 32, -0.5f, -2, -0.5f, 1, 4, 1);
		box(top, "eye", 32, -0.6f, -0.4f, -0.3f, 1.2f, 0.8f, 0.6f);
		box(top, "mote", 32, -0.4f, -0.4f, -0.4f, 0.8f, 0.8f, 0.8f);
		this.root = LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	private static void box(PartDefinition parent, String name, int band, float x, float y, float z,
			float w, float h, float d) {
		parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(0, band).addBox(x, y, z, w, h, d),
			PartPose.ZERO);
	}

	private static boolean is(int kind) {
		return kind >= VoidlingFlag.BEAST && kind < VoidlingFlag.BEAST + NAMES.length;
	}

	/** The skin of this beast, or null if the mob is none or keeps its own. */
	public static Identifier skin(int kind) {
		if (!is(kind)) return null;
		if (SculptModel.has(kind)) return SculptModel.skin(kind);
		String name = NAMES[kind - VoidlingFlag.BEAST];
		return name.equals("sludge") ? null : id("beast_" + name);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, LivingEntityRenderState state,
			float yRot, float xRot) {
		Nudge.start();
		if (!(state instanceof VoidlingFlag flag) || !is(flag.sbbs$voidling()) || SculptModel.has(flag.sbbs$voidling()) || state.isInvisible || state.isBaby) return;
		int which = flag.sbbs$voidling() - VoidlingFlag.BEAST;
		EntityModel<LivingEntityRenderState> model = getParentModel();
		Object shape = model;
		float age = state.ageInTicks;
		Skin skin = skins[which];
		Draw draw = new Draw(pose, nodes, root, skin, light);
		if (skin.eyes != null) {
			nodes.order(1).submitModelPart(model.root(), pose, Glow.now(skin.eyes), FULL, OverlayTexture.NO_OVERLAY, null);
		}
		Shape at = shapeOf(which);
		ModelPart head = null;
		if (shape instanceof HumanoidModel<?> person) head = person.head;
		else if (at.head != null && model.root().hasChild(at.head)) head = model.root().getChild(at.head);
		into(pose, head);
		onHead(draw, which, at, age);
		pose.popPose();
		onBack(draw, which, at, age);
		around(draw, which, age);
	}

	private static Shape shapeOf(int which) {
		return switch (which) {
			case 0, 1, 2 -> new Shape("head", -4, -8, 11, 9, 0.9f);
			case 3, 9, 12, 13 -> new Shape("head", -12, -5.5f, -5, 6, 1.5f);
			case 4 -> new Shape("center_head", -4, -4, 3, 2, 1.2f);
			case 5 -> new Shape(null, 2, -8, 9, 3, 1.2f);
			case 6, 7, 8 -> new Shape("head", -8, -4, 2, 2.4f, 1);
			case 10 -> new Shape("head", -2, -3, 13, 0, 0.6f);
			case 11 -> new Shape("head", 10, -8, 10, 2, 1.4f);
			default -> new Shape(null, 16, -4, 16, 3, 1);
		};
	}

	private static void into(PoseStack pose, ModelPart part) {
		pose.pushPose();
		if (part != null) part.translateAndRotate(pose);
	}

	private static void horns(Draw draw, Shape at, float scale, float out, float lean, float back) {
		for (int side = -1; side <= 1; side += 2) {
			draw.solid("horn", side * out, at.top + 1, 0, scale * at.size, new Matrix4f().rotationZ(side * lean).rotateX(-back));
		}
	}

	private static void crown(Draw draw, Shape at, int points, float radius, float tall) {
		for (int i = 0; i < points; i++) {
			float a = i * TURN / points;
			float x = (float) Math.sin(a) * radius;
			float z = (float) Math.cos(a) * radius;
			draw.solid("horn", x, at.top + 0.3f, z, tall * (i % 2 == 0 ? 1 : 0.65f), new Matrix4f());
			draw.glow("gem", x, at.top + 0.5f, z, 0.55f * at.size, new Matrix4f());
		}
	}

	private static void eyes(Draw draw, Shape at, int count, float spread, float height, float size) {
		for (int i = 0; i < count; i++) {
			float x = (i % 2 == 0 ? -1 : 1) * (1 + i / 2 * spread);
			draw.glow("gem", x, height - (i / 2) * 0.8f, at.front - 0.2f, size, new Matrix4f());
		}
	}

	private void onHead(Draw draw, int which, Shape at, float age) {
		float top = at.top;
		float front = at.front;
		switch (which) {
			case 0 -> {
				crown(draw, at, 6, 3, 0.8f);
				eyes(draw, at, 6, 1.4f, 0, 0.8f);
			}
			case 1 -> eyes(draw, at, 4, 1.6f, -1, 0.6f);
			case 2 -> {
				eyes(draw, at, 8, 1.1f, 0.6f, 0.65f);
				horns(draw, at, 1.3f, 3.5f, 0.7f, 0.5f);
			}
			case 3 -> {
				crown(draw, at, 8, 4.4f, 1.2f);
				draw.glow("gem", 0, top + 2.6f, front - 0.4f, 1.8f, new Matrix4f().rotationZ(TURN / 8));
			}
			case 4 -> {
				crown(draw, at, 7, 3.4f, 1.3f);
				horns(draw, at, 1.4f, 3.6f, 1.2f, 0.2f);
			}
			case 6 -> {
				crown(draw, at, 8, 3.8f, 1);
				horns(draw, at, 1.9f, 3.6f, 0.85f, 0.2f);
				draw.glow("gem", 0, top + 2, front - 0.4f, 0.9f, new Matrix4f().rotationZ(TURN / 8));
			}
			case 7 -> {
				draw.solid("hood", 0, top, 0, 1, new Matrix4f());
				for (int i = 0; i < 5; i++) {
					draw.solid("spike", 0, top - 0.4f, -3.4f + i * 1.8f, 1.1f - i * 0.08f, new Matrix4f().rotationX(-0.4f - i * 0.2f));
				}
			}
			case 8 -> {
				horns(draw, at, 1.8f, 4, 1.3f, -0.3f);
				horns(draw, at, 1.1f, 9.5f, 0.3f, -0.5f);
				draw.solid("plate", 0, -1.6f, front - 0.6f, 1, new Matrix4f().scaling(1, 0.9f, 0.6f));
				draw.solid("link", 0, 0.4f, front - 2.2f, 2, new Matrix4f().rotationZ(TURN / 4));
				eyes(draw, at, 2, 1, -4.5f, 0.7f);
			}
			case 9 -> {
				horns(draw, at, 1.5f, 4.4f, 0.8f, 0);
				draw.solid("rock", -2, top - 1, 1, 1.4f, new Matrix4f().rotationY(0.6f));
				draw.glow("shard", 2.4f, top - 2, 0, 1.4f, new Matrix4f().rotationZ(0.3f));
			}
			case 10 -> {
				for (int side = -1; side <= 1; side += 2) {
					draw.solid("horn", side * 2, top + 0.4f, 0, 0.9f, new Matrix4f().rotationZ(side * 0.35f));
					draw.solid("spike", side * 2.9f, top - 2.4f, 0, 0.55f, new Matrix4f().rotationZ(side * 0.2f));
				}
				draw.glow("gem", 0, top - 0.2f, front, 0.6f, new Matrix4f().rotationZ(TURN / 8));
			}
			case 11 -> {
				crown(draw, at, 6, 5, 1.6f);
				for (int side = -1; side <= 1; side += 2) {
					draw.glow("shard", side * 9, at.top + 3, 0, 2.2f, new Matrix4f().rotationZ(side * 0.7f));
					draw.glow("shard", side * 11.6f, at.top - 2, 0, 1.6f, new Matrix4f().rotationZ(-side * 0.5f));
				}
			}
			case 12 -> {
				for (int i = -2; i <= 2; i++) {
					draw.solid("horn", i * 1.7f, top + 9.2f, front - 0.6f, 0.75f, new Matrix4f().rotationZ(TURN / 2));
				}
				horns(draw, at, 1.3f, 5, 0.9f, 0.4f);
				eyes(draw, at, 4, 1.6f, top + 4, 0.8f);
			}
			case 13 -> {
				draw.solid("pole", 0, top + 1, 0, 0.7f, new Matrix4f());
				draw.glow("gem", 0, top - 9, 0, 1.3f, new Matrix4f().rotationY(age * 0.15f).rotateZ(TURN / 8));
				draw.glow("eye", 0, top + 4, front - 0.6f, 3.4f, new Matrix4f());
			}
			case 14 -> {
				horns(draw, at, 1.3f, 3, 0.6f, 0.2f);
				eyes(draw, at, 2, 1, 19, 1.1f);
			}
			case 15 -> {
				crown(draw, at, 6, 2.8f, 0.8f);
				draw.glow("gem", 0, 19.6f, front - 0.4f, 1.8f, new Matrix4f().rotationZ(TURN / 8));
			}
			case 16 -> {
				for (int i = 0; i < 5; i++) {
					float a = i * 2.4f;
					draw.solid("rock", (float) Math.cos(a) * 2.6f, top - 0.2f, (float) Math.sin(a) * 2.6f, 0.8f + i % 2 * 0.3f,
						new Matrix4f().rotationY(a));
					float up = (age * 0.02f + i * 0.2f) % 1;
					draw.glow("gem", (float) Math.cos(a) * 2, top - up * 6, (float) Math.sin(a) * 2, 1 - up, new Matrix4f());
				}
			}
			case 17 -> {
				crown(draw, at, 10, 3.8f, 0.9f);
				horns(draw, at, 2, 4, 0.9f, 0.3f);
				for (int i = -2; i <= 2; i++) {
					draw.solid("horn", i * 1.4f, 21.6f, front - 0.3f, 0.6f, new Matrix4f().rotationZ(i % 2 == 0 ? 0 : TURN / 2));
				}
				eyes(draw, at, 4, 1.4f, 18.6f, 0.8f);
			}
			default -> {
			}
		}
	}

	private void onBack(Draw draw, int which, Shape at, float age) {
		float y = at.backY;
		float z = at.backZ;
		switch (which) {
			case 0, 2 -> {
				for (int i = 0; i < (which == 0 ? 5 : 9); i++) {
					float a = i * 2.4f;
					draw.glow("gem", (float) Math.sin(a) * 3, y - 0.8f, z + (float) Math.cos(a) * 4,
						1.4f + (float) Math.sin(age * 0.12f + i) * 0.25f, new Matrix4f().rotationY(a));
				}
				if (which == 0) for (int side = -1; side <= 1; side += 2) {
					draw.solid("spike", side * 3.5f, y, z, 1.8f, new Matrix4f().rotationZ(side * 0.7f));
				}
			}
			case 1 -> draw.solid("spike", 0, y, z, 0.9f, new Matrix4f().rotationX(-0.6f));
			case 3, 9 -> {
				for (int side = -1; side <= 1; side += 2) {
					draw.solid("rock", side * 9, -7, 0, 2.2f, new Matrix4f().rotationY(side * 0.6f).rotateZ(side * 0.4f));
					draw.solid("horn", side * 10, -9.5f, 0, 1.4f, new Matrix4f().rotationZ(side * 0.6f));
				}
				draw.glow("gem", 0, -2, -6.6f, 2.4f, new Matrix4f().rotationZ(TURN / 8));
				for (int i = 0; i < 3; i++) {
					draw.solid(which == 3 ? "spike" : "rock", (i - 1) * 4, y + i % 2 * 3, z, which == 3 ? 2 : 1.3f,
						new Matrix4f().rotationX(-0.7f).rotateZ((i - 1) * 0.35f));
				}
			}
			case 4 -> {
				for (int i = 0; i < 5; i++) {
					float a = (float) Math.sin(age * 0.08f + i) * 0.15f;
					draw.solid("cloth", (i - 2) * 4.2f, 2, 2.6f, 0.9f, new Matrix4f().rotationX(0.35f + a).rotateZ((i - 2) * 0.1f));
				}
			}
			case 5 -> {
				for (int i = 0; i < 4; i++) draw.solid("plate", 0, y - 4, -4 + i * 3.4f, 1.6f - i * 0.1f, new Matrix4f());
				// The head it carries no longer on its shoulders, burning over its back.
				float bob = (float) Math.sin(age * 0.09f) * 1.2f;
				draw.solid("skull", 0, -6 + bob, 1, 2.2f, new Matrix4f().rotationY((float) Math.sin(age * 0.04f) * 0.5f));
				for (int side = -1; side <= 1; side += 2) draw.glow("gem", side * 1.6f, -7 + bob, -3.4f, 1.2f, new Matrix4f());
				draw.glow("shard", 0, -12 + bob, 1, 1.4f, new Matrix4f().rotationZ((float) Math.sin(age * 0.3f) * 0.3f));
			}
			case 6, 7, 8 -> {
				for (int side = -1; side <= 1; side += 2) {
					draw.solid("plate", side * 5.4f, 0.4f, 0, which == 8 ? 1.4f : 1.1f, new Matrix4f().rotationZ(side * 0.3f));
					draw.solid("horn", side * 6.4f, -0.6f, 0, 0.8f, new Matrix4f().rotationZ(side * 0.7f));
				}
				if (which == 8) {
					// A great axe across its back.
					draw.solid("pole", -4, 12, 3.4f, 1.1f, new Matrix4f().rotationZ(0.6f));
					draw.solid("plate", 4, 0.6f, 3.4f, 1.4f, new Matrix4f().rotationZ(0.6f).scale(1, 1.6f, 0.3f));
				} else {
					draw.solid("cloth", 0, 0.6f, z, 1.15f, new Matrix4f().rotationX(0.18f + (float) Math.sin(age * 0.09f) * 0.08f));
					draw.solid("blade", which == 6 ? -3 : 3, 11, 3.4f, 1.2f, new Matrix4f().rotationZ(which == 6 ? 0.6f : -0.6f));
					draw.solid("guard", which == 6 ? -3 : 3, 11, 3.4f, 1.2f, new Matrix4f().rotationZ(which == 6 ? 0.6f : -0.6f));
				}
			}
			case 10 -> {
				for (int i = 0; i < 4; i++) {
					draw.glow("mote", 0, y - 0.6f, -3 + i * 2.4f, 1.6f, new Matrix4f().rotationY(age * 0.05f));
				}
			}
			case 11 -> {
				for (int i = 0; i < 4; i++) draw.solid("spike", 0, y + i * 2, 6 + i * 1.5f, 2 - i * 0.3f, new Matrix4f().rotationX(-1.2f));
			}
			case 12 -> {
				for (int i = 0; i < 5; i++) {
					draw.solid("horn", 0, -9 + i * 3.2f, 6, 1.7f - i * 0.18f, new Matrix4f().rotationX(-1.2f));
				}
				for (int side = -1; side <= 1; side += 2) {
					draw.solid("plate", side * 8.5f, -7, 0, 2, new Matrix4f().rotationZ(side * 0.3f));
					draw.glow("gem", side * 8.5f, -9.6f, 0, 2, new Matrix4f().rotationY(age * 0.06f));
				}
			}
			case 13 -> {
				for (int side = -1; side <= 1; side += 2) {
					draw.solid("plate", side * 7.5f, -7, 0, 1.7f, new Matrix4f());
					draw.solid("pole", side * 4, -4, 7, 1, new Matrix4f().rotationZ(side * 0.2f));
					float puff = (age * 0.025f + (side > 0 ? 0.5f : 0)) % 1;
					draw.glow("mote", side * 6.8f, -18 - puff * 6, 7, 3 * (1 - puff), new Matrix4f());
				}
				draw.glow("gem", 0, -1, -6.6f, 2.6f, new Matrix4f().rotationZ(age * 0.1f));
			}
			case 14, 15, 17 -> {
				// Rock ridges over the top and down the back of the great cubes.
				for (int i = 0; i < 5; i++) {
					draw.solid("spike", (i - 2) * 1.7f, 16.2f, 2, 1.2f - Math.abs(i - 2) * 0.2f,
						new Matrix4f().rotationZ((i - 2) * 0.25f).rotateX(-0.4f));
					draw.solid("rock", (i % 2 * 2 - 1) * 4.2f, 17 + i * 1.3f, -1 + i, 0.7f, new Matrix4f().rotationY(i));
				}
			}
			case 16 -> {
				for (int side = -1; side <= 1; side += 2) draw.solid("rock", side * 4, 21, 1, 1, new Matrix4f().rotationY(side));
			}
			default -> {
			}
		}
	}

	/** What circles it. */
	private void around(Draw draw, int which, float age) {
		String thing;
		int count;
		float radius;
		float height;
		float size;
		switch (which) {
			case 4 -> { thing = "skull"; count = 3; radius = 18; height = 2; size = 0.9f; }
			case 6 -> { thing = "gem"; count = 6; radius = 11; height = 6; size = 0.9f; }
			case 9 -> { thing = "rock"; count = 4; radius = 17; height = 6; size = 0.9f; }
			case 11 -> { thing = "shard"; count = 6; radius = 14; height = 14; size = 1.8f; }
			case 14 -> { thing = "mote"; count = 8; radius = 8; height = 18; size = 1.6f; }
			case 15 -> { thing = "gem"; count = 5; radius = 8; height = 19; size = 0.8f; }
			case 17 -> { thing = "rock"; count = 7; radius = 9; height = 19; size = 0.6f; }
			default -> { return; }
		}
		boolean glow = !thing.equals("skull") && !thing.equals("rock");
		for (int i = 0; i < count; i++) {
			float a = age * 0.05f + i * TURN / count;
			float x = (float) Math.cos(a) * radius;
			float z = (float) Math.sin(a) * radius;
			float y = height + (float) Math.sin(age * 0.09f + i * 2) * 2;
			// Lightning jumps about rather than circling smoothly.
			float tilt = which == 11 ? (float) Math.sin((int) (age / 3) * 2.4f + i) : 0;
			draw.place(thing, x, y, z, size, new Matrix4f().rotationY(-a).rotateZ(tilt), glow);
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
