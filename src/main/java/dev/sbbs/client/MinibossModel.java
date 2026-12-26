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
 * The minibosses of the slayer quests: each wears its boss's skin in colours of its own, and
 * pieces that tell it from its fellows.
 */
public class MinibossModel extends RenderLayer<LivingEntityRenderState, EntityModel<LivingEntityRenderState>> {

	private static final String[] NAMES = {"sycophant", "champion", "deformed", "atchampion", "atrevenant",
		"vermin", "beast", "mutant", "jockey", "viscount", "enforcer", "follower", "alpha", "devotee",
		"flaredemon", "kindleheart", "burningsoul"};
	private static final int FULL = 0xF000F0;
	private static final float TURN = (float) (Math.PI * 2);

	private record Skin(RenderType eyes, RenderType solid, RenderType glow) {
	}

	/** Where the head and the back of a shape are, in its own measures. */
	private record Shape(float cx, float top, float front, float backY, float backZ, float size) {
	}

	private final Skin[] skins = new Skin[NAMES.length];
	private final ModelPart root;

	public MinibossModel(RenderLayerParent<LivingEntityRenderState, EntityModel<LivingEntityRenderState>> parent) {
		super(parent);
		for (int i = 0; i < NAMES.length; i++) {
			String name = "mini_" + NAMES[i];
			skins[i] = new Skin(Glow.eyes(id(name + "_eyes")), RenderTypes.entityCutout(id(name + "_parts")),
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
		return kind >= VoidlingFlag.MINI && kind < VoidlingFlag.MINI + NAMES.length;
	}

	/** The skin of this miniboss, or null if the mob is none. */
	public static Identifier skin(int kind) {
		if (is(kind) && SculptModel.has(kind)) return SculptModel.skin(kind);
		return is(kind) ? id("mini_" + NAMES[kind - VoidlingFlag.MINI]) : null;
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector nodes, int light, LivingEntityRenderState state,
			float yRot, float xRot) {
		Nudge.start();
		if (!(state instanceof VoidlingFlag flag) || !is(flag.sbbs$voidling()) || SculptModel.has(flag.sbbs$voidling())
			|| state.isInvisible || state.isBaby) return;
		int kind = flag.sbbs$voidling();
		int which = kind - VoidlingFlag.MINI;
		EntityModel<LivingEntityRenderState> model = getParentModel();
		Object shape = model;
		float age = state.ageInTicks;
		Skin skin = skins[which];
		Draw draw = new Draw(pose, nodes, root, skin, light);
		nodes.order(1).submitModelPart(model.root(), pose, Glow.now(skin.eyes), FULL, OverlayTexture.NO_OVERLAY, null);

		int family = VoidlingFlag.base(kind);
		Shape at;
		ModelPart head = null;
		ModelPart body = null;
		if (shape instanceof HumanoidModel<?> person) {
			at = new Shape(0, -8, -4, 2, 2.4f, 1);
			head = person.head;
			body = person.body;
		} else {
			if (model.root().hasChild("head")) head = model.root().getChild("head");
			at = family >= VoidlingFlag.SVEN && family < VoidlingFlag.BLOODFIEND ? new Shape(1, -3, -2, 10.5f, 1, 0.75f)
				: family >= VoidlingFlag.TARANTULA && family < VoidlingFlag.DEMONLORD ? new Shape(0, -4, -8, 11, 8, 0.85f)
				: new Shape(0, -4, -4, 6, 4, 1);
		}
		into(pose, head);
		onHead(draw, which, at, age);
		pose.popPose();
		into(pose, body);
		onBack(draw, which, at, age);
		pose.popPose();
		around(draw, which, age);
	}

	private static void into(PoseStack pose, ModelPart part) {
		pose.pushPose();
		if (part != null) part.translateAndRotate(pose);
	}

	private static void horns(Draw draw, Shape at, float scale, float spread, float back) {
		for (int side = -1; side <= 1; side += 2) {
			draw.solid("horn", at.cx + side * 3.2f * at.size, at.top + 1, 0, scale * at.size,
				new Matrix4f().rotationZ(side * spread).rotateX(-back));
		}
	}

	private static void crown(Draw draw, Shape at, int points, float tall) {
		for (int i = 0; i < points; i++) {
			float a = i * TURN / points;
			float x = at.cx + (float) Math.sin(a) * 3.2f * at.size;
			float z = (float) Math.cos(a) * 3.2f * at.size;
			draw.solid("horn", x, at.top + 0.2f, z, tall * at.size * (i % 2 == 0 ? 0.8f : 0.55f), new Matrix4f());
			draw.glow("gem", x, at.top + 0.4f, z, 0.45f * at.size, new Matrix4f());
		}
	}

	private void onHead(Draw draw, int which, Shape at, float age) {
		float cx = at.cx;
		switch (which) {
			case 0 -> {
				draw.solid("hood", cx, at.top, 0, 1, new Matrix4f());
				draw.glow("gem", cx, at.top + 1.6f, at.front - 0.6f, 0.7f, new Matrix4f().rotationZ(TURN / 8));
			}
			case 1 -> {
				draw.solid("hood", cx, at.top, 0, 1.04f, new Matrix4f());
				for (int i = 0; i < 4; i++) {
					draw.solid("spike", cx, at.top - 0.4f, -3 + i * 2.2f, 1 - i * 0.12f, new Matrix4f().rotationX(-0.6f));
				}
			}
			case 2 -> {
				draw.solid("horn", cx - 3, at.top + 1, 0, 1.5f, new Matrix4f().rotationZ(-0.7f));
				draw.solid("horn", cx - 6.4f, at.top - 2.6f, 0, 0.8f, new Matrix4f().rotationZ(0.5f));
				draw.solid("rock", cx + 3.6f, at.top + 1.2f, -1, 1.2f, new Matrix4f().rotationY(0.6f).rotateZ(0.5f));
				draw.glow("eye", cx + 3.6f, at.top + 1.2f, at.front - 0.4f, 1.6f, new Matrix4f());
			}
			case 3 -> horns(draw, at, 1.7f, 0.9f, 0.3f);
			case 4 -> {
				crown(draw, at, 8, 1.2f);
				horns(draw, at, 1.5f, 1.25f, 0.2f);
			}
			case 5 -> {
				for (int side = -1; side <= 1; side += 2) {
					float wave = (float) Math.sin(age * 0.2f + side) * 0.2f;
					draw.solid("spike", cx + side * 2, at.top + 0.5f, at.front + 2, 0.9f,
						new Matrix4f().rotationZ(side * 0.4f).rotateX(0.6f + wave));
					draw.glow("mote", cx + side * 3.4f, at.top - 2.4f, at.front - 0.4f, 1.3f, new Matrix4f());
				}
			}
			case 6 -> {
				for (int side = -1; side <= 1; side += 2) {
					draw.solid("horn", cx + side * 3, 1, at.front, 1.3f, new Matrix4f().rotationX(TURN / 3).rotateZ(side * 0.3f));
				}
				horns(draw, at, 0.9f, 0.7f, 0.5f);
			}
			case 7 -> {
				float[][] eyes = {{-3, -3}, {3, -3.4f}, {-1, -3.6f}, {2.2f, 2}};
				for (float[] eye : eyes) draw.glow("gem", cx + eye[0], eye[1], at.front - 0.2f, 0.75f, new Matrix4f());
				draw.solid("horn", cx + 2, at.top + 0.6f, -4, 1.3f, new Matrix4f().rotationZ(0.3f).rotateX(0.4f));
			}
			case 8 -> horns(draw, at, 1, 0.5f, 0.7f);
			case 9 -> {
				crown(draw, at, 6, 1.1f);
				draw.glow("gem", cx + 2.4f, -1, at.front - 0.3f, 1.2f, new Matrix4f().rotationZ(TURN / 8));
			}
			case 10 -> draw.solid("plate", cx, at.top, at.front + 2.6f, 1.2f * at.size, new Matrix4f());
			case 11 -> {
				horns(draw, at, 0.8f, 0.3f, 1);
				draw.glow("gem", cx, at.top - 2.5f, 0, 0.8f, new Matrix4f().rotationY(age * 0.1f).rotateZ(TURN / 8));
			}
			case 12 -> {
				crown(draw, at, 5, 1);
				horns(draw, at, 1.2f, 0.8f, 0.8f);
			}
			case 13 -> {
				draw.solid("hood", cx, at.top, 0, 1, new Matrix4f());
				for (int i = 0; i < 10; i++) {
					float a = i * TURN / 10 + age * 0.04f;
					draw.glow("mote", cx + (float) Math.cos(a) * 5.5f, at.top - 3, (float) Math.sin(a) * 5.5f, 1.3f,
						new Matrix4f().rotationY(-a));
				}
			}
			case 14 -> horns(draw, at, 1.5f, 0.6f, 0.4f);
			case 15 -> {
				horns(draw, at, 1.1f, 1.3f, 0);
				draw.glow("gem", cx, 0, at.front - 0.8f, 1.6f + Math.max(0, (float) Math.sin(age * 0.25f)) * 0.4f,
					new Matrix4f().rotationZ(TURN / 8));
			}
			default -> {
				horns(draw, at, 1.6f, 0.5f, 0.8f);
				for (int i = -2; i <= 2; i++) {
					float tall = 1.3f - Math.abs(i) * 0.25f + (float) Math.sin(age * 0.3f + i * 2) * 0.25f;
					draw.glow("shard", i * 1.8f, at.top - 2 * tall, 0, tall, new Matrix4f().rotationZ(i * 0.18f));
				}
			}
		}
	}

	private static void spikes(Draw draw, Shape at, int count, float size) {
		for (int i = 0; i < count; i++) {
			draw.solid("spike", (i % 2 == 0 ? -1 : 1) * 1.2f, at.backY + i * (at.size < 1 ? 0 : 1.9f),
				at.backZ + (at.size < 1 ? -3 + i * 2.2f : 0), size * at.size,
				new Matrix4f().rotationX(at.size < 1 ? -0.4f : -1));
		}
	}

	private static void shoulders(Draw draw, float scale) {
		for (int side = -1; side <= 1; side += 2) {
			draw.solid("plate", side * 5.4f, 0.4f, 0, scale, new Matrix4f().rotationZ(side * 0.3f));
			draw.solid("horn", side * 6.2f, -0.4f, 0, 0.7f * scale, new Matrix4f().rotationZ(side * 0.7f));
		}
	}

	private static void sword(Draw draw, float lean, float scale) {
		float x = (float) Math.sin(lean) * 4;
		draw.solid("blade", x, 10, 3.2f, scale, new Matrix4f().rotationZ(-lean));
		draw.solid("guard", x, 10, 3.2f, scale, new Matrix4f().rotationZ(-lean));
	}

	/** Wings of bare blades, three a side, slowly beating. */
	private static void wings(Draw draw, Shape at, float age, String feather) {
		for (int side = -1; side <= 1; side += 2) {
			float beat = (float) Math.sin(age * 0.09f) * 0.2f;
			for (int i = 0; i < 3; i++) {
				draw.place(feather, side * 2, at.backY + i * 1.5f, at.backZ + 0.6f, 1.2f - i * 0.18f,
					new Matrix4f().rotationY(-side * (0.35f + beat)).rotateZ(side * (0.7f + i * 0.45f)),
					feather.equals("shard"));
			}
		}
	}

	private void onBack(Draw draw, int which, Shape at, float age) {
		float y = at.backY;
		float z = at.backZ;
		switch (which) {
			case 0 -> {
				shoulders(draw, 0.75f);
				heart(draw, age, 0.9f);
				tatter(draw, age);
				for (int side = -1; side <= 1; side += 2) {
					for (int i = 0; i < 5; i++) {
						draw.solid("link", side * (4.4f - i * 0.9f), 1 + i * 1.6f, -2.6f, 1.2f,
							new Matrix4f().rotationZ(side * 1.05f + i % 2 * TURN / 4));
					}
				}
			}
			case 1 -> {
				shoulders(draw, 1.25f);
				sword(draw, 0.6f, 1.2f);
				// Its hilt stands up over the shoulder, to be seen from in front.
				hilt(draw, 1);
				breastplate(draw);
				heart(draw, age, 1);
				tatter(draw, age);
			}
			case 2 -> {
				draw.solid("rock", 5.4f, 0, 0, 1.9f, new Matrix4f().rotationY(0.5f).rotateZ(0.4f));
				draw.solid("rock", 6.8f, 2.6f, 0.6f, 1.1f, new Matrix4f().rotationX(0.6f));
				draw.glow("gem", 5.8f, -1.6f, -1.8f, 1.3f, new Matrix4f());
				spikes(draw, at, 3, 1.3f);
				// Lumps of the same growth breaking out elsewhere.
				draw.solid("rock", -5, 0.2f, 0, 1.1f, new Matrix4f().rotationY(-0.7f).rotateZ(-0.3f));
				draw.glow("shard", -5.6f, -2, 0, 0.9f, new Matrix4f().rotationZ(-0.5f));
				draw.glow("gem", 1.6f, 4.5f, -2.5f, 1.1f + 0.2f * (float) Math.sin(age * 0.2f), new Matrix4f().rotationZ(0.6f));
				draw.glow("gem", -2.2f, 8, -2.4f, 0.8f, new Matrix4f().rotationZ(TURN / 8));
				tatter(draw, age);
			}
			case 3 -> {
				shoulders(draw, 1.3f);
				sword(draw, 0.65f, 1.3f);
				sword(draw, -0.65f, 1.3f);
				hilt(draw, 1);
				hilt(draw, -1);
				breastplate(draw);
				heart(draw, age, 1.3f);
				tatter(draw, age);
			}
			case 4 -> {
				shoulders(draw, 1.3f);
				spikes(draw, at, 5, 1);
				wings(draw, at, age, "blade");
				breastplate(draw);
				heart(draw, age, 1.7f);
				tatter(draw, age);
			}
			case 5 -> {
				for (int i = 0; i < 6; i++) {
					draw.glow("gem", (i % 3 - 1) * 2.8f, y - 0.6f, z - 2 + i / 3 * 3.4f,
						1.3f + (float) Math.sin(age * 0.12f + i) * 0.2f, new Matrix4f().rotationY(i));
				}
			}
			case 6 -> spikes(draw, at, 5, 1.6f);
			case 7 -> {
				draw.solid("rock", -2, y - 1, z, 1.7f, new Matrix4f().rotationY(0.7f));
				draw.glow("gem", -2.4f, y - 3.6f, z, 1.6f, new Matrix4f().rotationY(age * 0.05f));
				draw.solid("horn", 3, y, z + 2, 2, new Matrix4f().rotationZ(0.7f).rotateX(-0.5f));
				draw.glow("gem", 2.6f, y - 0.6f, z - 3, 1, new Matrix4f());
			}
			case 8 -> {
				draw.solid("plate", 0, y - 0.6f, z - 2, 1.6f, new Matrix4f());
				draw.solid("pole", 0, y, z + 3, 1, new Matrix4f().rotationX(-0.2f));
				draw.solid("cloth", 3.4f, y - 13.4f, z + 5.6f, 0.9f,
					new Matrix4f().rotationY((float) Math.sin(age * 0.12f) * 0.3f));
			}
			case 9 -> {
				draw.solid("cloth", 0, y - 0.6f, z - 4, 1.4f,
					new Matrix4f().rotationX(TURN / 4 + (float) Math.sin(age * 0.09f) * 0.08f));
				for (int side = -1; side <= 1; side += 2) {
					draw.solid("horn", side * 4, y, z + 3, 1.6f, new Matrix4f().rotationZ(side * 0.6f).rotateX(-0.7f));
					draw.glow("gem", side * 2.4f, y - 1, z - 2, 1.1f, new Matrix4f());
				}
			}
			case 10 -> {
				for (int i = 0; i < 4; i++) {
					draw.solid("spike", -3 + i * 2, y + 0.4f, z - 4.4f, 0.8f, new Matrix4f().rotationX(-0.3f));
				}
				draw.solid("plate", 0, y + 0.8f, z - 4.4f, 1.4f, new Matrix4f());
			}
			case 11 -> {
				for (int i = 0; i < 7; i++) {
					float up = (age * 0.02f + i * 0.14f) % 1;
					draw.glow("mote", (float) Math.sin(age * 0.1f + i * 2) * 2.5f, y - up * 9, z - 4 + i * 1.5f,
						2 * (1 - up), new Matrix4f());
				}
			}
			case 12 -> {
				for (int i = 0; i < 9; i++) {
					draw.solid("spike", (i % 3 - 1) * 2, y + 0.6f, z - 5 + i / 3 * 2.4f, 1.3f - i / 3 * 0.25f,
						new Matrix4f().rotationX(-0.7f).rotateZ((i % 3 - 1) * 0.4f));
				}
			}
			case 13 -> {
				draw.solid("cloth", 0, 0.4f, 2.6f, 1.1f,
					new Matrix4f().rotationX(0.16f + (float) Math.sin(age * 0.09f) * 0.08f));
				draw.glow("gem", 0, 3, -2.6f, 1.1f, new Matrix4f().rotationZ(TURN / 8));
			}
			case 14 -> spikes(draw, at, 3, 1.1f);
			case 15 -> {
				for (int side = -1; side <= 1; side += 2) {
					draw.solid("plate", side * 4.5f, y, z, 1, new Matrix4f().rotationZ(side * 0.8f));
				}
			}
			default -> wings(draw, at, age, "shard");
		}
	}

	/** The light beating in its chest. */
	private static void heart(Draw draw, float age, float size) {
		float beat = Math.max(0, (float) Math.sin(age * 0.22f));
		draw.glow("gem", 0, 3.6f, -2.9f, size * (1 + 0.25f * beat), new Matrix4f().rotationZ(TURN / 8));
	}

	/** Two plates of bone over the ribs, either side of the heart. */
	private static void breastplate(Draw draw) {
		for (int side = -1; side <= 1; side += 2) {
			draw.solid("plate", side * 2.3f, 1.8f, -1.6f, 0.85f, new Matrix4f().rotationZ(side * 0.35f));
		}
	}

	/** A torn cloth hanging from the belt. */
	private static void tatter(Draw draw, float age) {
		draw.solid("cloth", 0, 10.4f, -2.7f, 0.6f, new Matrix4f().rotationX(-0.08f + (float) Math.sin(age * 0.09f) * 0.04f));
	}

	/** The grip and guard of a sword worn on the back, above a shoulder. */
	private static void hilt(Draw draw, int side) {
		Matrix4f lean = new Matrix4f().rotationZ(side * 0.6f);
		draw.solid("blade", side * 5.2f, -1.4f, 3.2f, 0.55f, lean);
		draw.solid("guard", side * 5.2f, -1.4f, 3.2f, 1.1f, lean);
		draw.glow("gem", side * 7.4f, -4.6f, 3.2f, 0.9f, new Matrix4f().rotationZ(TURN / 8));
	}

	/** What circles it. */
	private void around(Draw draw, int which, float age) {
		String thing = switch (which) {
			case 3 -> "gem";
			case 4 -> "skull";
			case 12 -> "horn";
			case 13 -> "rock";
			case 14, 16 -> "mote";
			case 15 -> "plate";
			default -> null;
		};
		if (thing == null) return;
		int count = which == 16 ? 10 : which == 14 ? 7 : which == 3 ? 2 : 3;
		boolean glow = thing.equals("gem") || thing.equals("mote");
		for (int i = 0; i < count; i++) {
			float a = age * (which == 16 ? 0.1f : 0.055f) + i * TURN / count;
			float x = (float) Math.cos(a) * 12;
			float z = (float) Math.sin(a) * 12;
			float y = (which == 14 || which == 16 ? 8 : which == 12 ? 9 : 0) + (float) Math.sin(age * 0.09f + i * 2) * 3;
			float size = which == 14 || which == 16 ? 2.2f : which == 13 ? 0.6f : 0.9f;
			draw.place(thing, x, y, z, size, new Matrix4f().rotationY(-a + TURN / 4), glow);
			if (which == 4) {
				for (int side = -1; side <= 1; side += 2) {
					draw.place("eye", x + (float) Math.cos(a) * 1.8f - (float) Math.sin(a) * side * 0.8f, y - 0.4f,
						z + (float) Math.sin(a) * 1.8f + (float) Math.cos(a) * side * 0.8f, 0.8f,
						new Matrix4f().rotationY(-a + TURN / 4), true);
				}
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
