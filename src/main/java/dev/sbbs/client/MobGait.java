package dev.sbbs.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.SkeletonRenderState;
import net.minecraft.client.renderer.entity.state.WolfRenderState;
import net.minecraft.util.Mth;

/**
 * The postures and gaits of the mobs that are not endermen. Their limbs keep their shape, so that
 * the armour they wear follows; only the drawing changes, never a hitbox.
 */
public final class MobGait {

	/**
	 * A way of standing and walking. Arms are negative ahead; {@code limp} shortens the left step;
	 * {@code roll} sways the body from side to side at each step.
	 */
	private record Gait(float lean, float head, float tilt, float rightArm, float leftArm, float arms, float armSwing,
			float legs, float stride, float leftStride, float pace, float roll, float sway, boolean keepArms) {
	}

	private static final Gait REVENANT = new Gait(0.26f, 0.08f, 0.14f, -0.4f, -0.12f, 0.08f, 0.2f, 0.04f, 0.8f, 0.4f,
		0.55f, 0.08f, 0.09f, false);
	/** The higher Revenants stand taller, arms wide. */
	private static final Gait HORROR = new Gait(0.16f, 0.1f, 0, -0.3f, -0.3f, 0.22f, 0.25f, 0.08f, 0.8f, 0.8f,
		0.55f, 0.06f, 0.06f, false);
	private static final Gait GHOUL = new Gait(0.42f, -0.12f, 0.08f, -0.75f, -0.6f, 0.12f, 0.45f, 0.06f, 0.95f, 0.95f,
		0.9f, 0.05f, 0.18f, false);
	private static final Gait LAPIS = new Gait(0.08f, 0.04f, 0, -0.1f, -0.1f, 0.16f, 0.25f, 0.07f, 0.65f, 0.65f,
		0.45f, 0.1f, 0.03f, false);
	private static final Gait MINER = new Gait(0.2f, 0.1f, 0, -0.35f, -0.05f, 0.08f, 0.35f, 0.04f, 0.75f, 0.75f,
		0.6f, 0.04f, 0.05f, false);
	private static final Gait REDSTONE = new Gait(0.15f, 0.12f, 0, -0.75f, -0.2f, 0.18f, 0.3f, 0.08f, 0.9f, 0.9f,
		0.7f, 0.05f, 0.07f, false);
	private static final Gait DEFENDER = new Gait(0.02f, 0, 0, -0.25f, -0.25f, 0.2f, 0.12f, 0.13f, 0.6f, 0.6f,
		0.45f, 0.07f, 0.02f, false);
	private static final Gait SEER = new Gait(-0.03f, 0.06f, 0.1f, -0.8f, -0.8f, 0.2f, 0.08f, 0.03f, 0.55f, 0.55f,
		0.55f, 0.02f, 0.2f, false);
	/** The Bloodfiend carries itself like a lord: chest out, one hand across it, the other behind. */
	private static final Gait BLOODFIEND = new Gait(-0.04f, -0.06f, 0.04f, -0.55f, 0.3f, -0.1f, 0.1f, 0.03f, 0.7f, 0.7f,
		0.6f, 0.02f, 0.03f, false);

	/** The Mage Outlaw stands light, a hand raised to its magic. */
	private static final Gait MAGE = new Gait(-0.02f, 0.05f, 0.07f, -0.9f, -0.15f, 0.2f, 0.12f, 0.03f, 0.6f, 0.6f,
		0.55f, 0.02f, 0.12f, false);
	/** The Duke plants itself wide and swaggers. */
	private static final Gait DUKE = new Gait(0.06f, -0.08f, 0.03f, -0.25f, -0.25f, 0.28f, 0.3f, 0.14f, 0.7f, 0.7f,
		0.45f, 0.11f, 0.04f, false);

	/** The Wither Spectre drifts, arms held out before it. */
	private static final Gait SPECTRE = new Gait(0.14f, 0.12f, 0.12f, -1.1f, -1.1f, 0.14f, 0.05f, 0.03f, 0.25f, 0.25f,
		0.4f, 0.03f, 0.18f, false);

	/** How far through a blow, from 0 to 1. The field is named one way on 26.2 and another since. */
	private static final java.lang.reflect.Field SWING = swingField();

	private MobGait() {
	}

	private static java.lang.reflect.Field swingField() {
		for (String name : new String[] {"swingAnimation", "attackTime"}) {
			try {
				return HumanoidRenderState.class.getField(name);
			} catch (NoSuchFieldException e) {
				// The other version's name.
			}
		}
		return null;
	}

	/** Rises from 0 to 1 and back over a blow. */
	static float strike(HumanoidRenderState state) {
		try {
			float swing = SWING == null ? 0 : Math.clamp(SWING.getFloat(state), 0f, 1f);
			return Mth.sin(Mth.sqrt(swing) * (float) Math.PI);
		} catch (IllegalAccessException e) {
			return 0;
		}
	}

	private static int kindOf(LivingEntityRenderState state) {
		return ConfigManager.get().mobs.mobAnimations && !state.isInvisible && state instanceof VoidlingFlag flag
			? VoidlingFlag.base(flag.sbbs$voidling()) : VoidlingFlag.NONE;
	}

	private static Gait gait(int kind) {
		if (kind >= VoidlingFlag.REVENANT + 2 && kind < VoidlingFlag.TARANTULA) return HORROR;
		if (kind >= VoidlingFlag.REVENANT && kind < VoidlingFlag.TARANTULA) return REVENANT;
		if (kind >= VoidlingFlag.BLOODFIEND && kind < VoidlingFlag.GHOUL) return BLOODFIEND;
		if (kind >= VoidlingFlag.GHOUL && kind < VoidlingFlag.ZEALOT) return GHOUL;
		if (kind == VoidlingFlag.LAPIS) return LAPIS;
		if (kind == VoidlingFlag.REDSTONE) return REDSTONE;
		if (kind == VoidlingFlag.MINER) return MINER;
		if (kind == VoidlingFlag.DEFENDER) return DEFENDER;
		if (kind == VoidlingFlag.SEER) return SEER;
		if (kind == VoidlingFlag.MAGE_OUTLAW) return MAGE;
		if (kind == VoidlingFlag.BLADESOUL) return DEFENDER;
		if (kind == VoidlingFlag.SPECTRE) return SPECTRE;
		if (kind == VoidlingFlag.KADA_KNIGHT) return REDSTONE;
		if (kind == VoidlingFlag.BARBARIAN_DUKE) return DUKE;
		return null;
	}

	/**
	 * Zombies, skeletons, piglins, players and the armour on them. Every part is placed from where
	 * it starts, not from where it is, so that doing it twice in one frame changes nothing.
	 */
	public static void humanoid(HumanoidModel<?> model, HumanoidRenderState state) {
		int kind = kindOf(state);
		Gait g = gait(kind);
		if (g == null || state.isBaby || state.isPassenger) return;
		float age = state.ageInTicks;
		float walk = Math.clamp(state.walkAnimationSpeed * 2.5f, 0f, 1f);
		float still = 1 - walk;
		float phase = state.walkAnimationPos * g.pace;
		float step = Mth.cos(phase);
		float breath = Mth.sin(age * 0.09f);
		float strike = strike(state);
		float hurt = state.hasRedOverlay ? 1 : 0;

		float lean = g.lean + breath * 0.025f + walk * 0.06f + strike * 0.18f - hurt * 0.14f;
		float bob = walk * Math.abs(Mth.sin(phase)) * 0.8f;
		float roll = step * g.roll * walk;
		float twist = Mth.sin(phase) * 0.08f * walk - strike * 0.35f;
		// The shoulders go ahead and the hips back by the same, so that the bent body stays centred.
		float half = Mth.sin(lean) * 6;

		place(model.body, 0, -bob, -half);
		model.body.xRot = lean;
		model.body.yRot = twist;
		model.body.zRot = roll;
		place(model.head, 0, -bob + breath * 0.15f * still, -half);
		model.head.xRot = state.xRot * Mth.DEG_TO_RAD + g.head - hurt * 0.2f;
		model.head.yRot = state.yRot * Mth.DEG_TO_RAD + Mth.sin(age * 0.025f) * 0.2f * still;
		model.head.zRot = (g.tilt * Mth.sin(age * 0.035f) + roll * 0.5f) * (walk * 0.5f + still);

		place(model.rightLeg, 0, 0, half);
		place(model.leftLeg, 0, 0, half);
		model.rightLeg.xRot = step * g.stride * walk - 0.05f * still;
		model.leftLeg.xRot = -step * g.leftStride * walk + 0.05f * still;
		model.rightLeg.zRot = g.legs;
		model.leftLeg.zRot = -g.legs;

		place(model.rightArm, 0, -bob, -half * 0.8f);
		place(model.leftArm, 0, -bob, -half * 0.8f);
		// A skeleton taking aim keeps the game's own arms.
		if (state instanceof SkeletonRenderState skeleton && skeleton.isAggressive) return;
		float drift = Mth.sin(age * 0.07f);
		float other = Mth.sin(age * 0.07f + 2.2f);
		float swing = Mth.sin(phase) * g.armSwing * walk;
		float right = g.rightArm + drift * g.sway + swing;
		float left = g.leftArm + other * g.sway - swing;
		float rightSpread = g.arms + breath * 0.02f;
		float leftSpread = -g.arms - breath * 0.02f;
		if (kind == VoidlingFlag.SEER) {
			// Hands circling as over an orb.
			right += Mth.cos(age * 0.09f) * 0.18f;
			left += Mth.cos(age * 0.09f + 3.14f) * 0.18f;
			rightSpread += Mth.sin(age * 0.09f) * 0.14f;
			leftSpread += Mth.sin(age * 0.09f) * 0.14f;
		}
		if (kind == VoidlingFlag.MINER && !(state instanceof SkeletonRenderState)) {
			// Every few seconds, standing, a swing of the pick.
			float cycle = Mth.frac(age / 90) * 4;
			if (cycle < 1) right = Mth.lerp(still, right, cycle < 0.7f ? Mth.lerp(cycle / 0.7f, right, -2.3f)
				: Mth.lerp((cycle - 0.7f) / 0.3f, -2.3f, right));
		}
		model.rightArm.xRot = Mth.lerp(strike, right, -1.9f);
		model.leftArm.xRot = left + strike * 0.35f;
		model.rightArm.yRot = 0;
		model.leftArm.yRot = 0;
		model.rightArm.zRot = rightSpread;
		model.leftArm.zRot = leftSpread;
	}

	private static void place(ModelPart part, float x, float y, float z) {
		PartPose start = part.getInitialPose();
		part.x = start.x() + x;
		part.y = start.y() + y;
		part.z = start.z() + z;
	}

	/** A spider of ours stalks: body low and breathing, and now and then its front legs raised. */
	public static void spider(ModelPart root, LivingEntityRenderState state) {
		int kind = kindOf(state);
		if (kind != VoidlingFlag.FLAMING_SPIDER && (kind < VoidlingFlag.TARANTULA || kind >= VoidlingFlag.DEMONLORD)) return;
		float age = state.ageInTicks;
		float walk = Math.clamp(state.walkAnimationSpeed * 2.5f, 0f, 1f);
		float still = 1 - walk;
		float breath = Mth.sin(age * 0.1f);
		float bob = breath * 0.35f * still + Math.abs(Mth.sin(state.walkAnimationPos * 0.7f)) * 0.7f * walk;
		for (String name : new String[] {"head", "body0", "body1"}) root.getChild(name).y -= bob;
		// The abdomen lifts and pulses.
		root.getChild("body1").xRot += 0.12f + breath * 0.05f;
		root.getChild("head").zRot += Mth.sin(age * 0.05f) * 0.09f * still;

		// Standing: the front pair comes up in a threat every few seconds, the others shift.
		float cycle = Mth.frac(age / 110);
		float threat = cycle < 0.22f ? Mth.sin(cycle / 0.22f * (float) Math.PI) * still : 0;
		ModelPart right = root.getChild("right_front_leg");
		ModelPart left = root.getChild("left_front_leg");
		right.zRot += threat * 0.55f + Mth.sin(age * 0.6f) * 0.07f * threat;
		left.zRot -= threat * 0.55f + Mth.sin(age * 0.6f) * 0.07f * threat;
		right.yRot += threat * 0.25f;
		left.yRot -= threat * 0.25f;
		root.getChild("head").xRot -= threat * 0.2f;
		int i = 0;
		for (String name : new String[] {"hind", "middle_hind", "middle_front"}) {
			float lift = Math.max(0, Mth.sin(age * 0.13f + i++ * 2.1f) - 0.75f) * 0.6f * still
				+ Math.max(0, Mth.sin(state.walkAnimationPos * 0.7f + i * 2.1f)) * 0.18f * walk;
			root.getChild("right_" + name + "_leg").zRot += lift;
			root.getChild("left_" + name + "_leg").zRot -= lift;
		}
	}

	/** The Mushroom Bull: head down to charge, and pawing the ground while it waits. */
	public static void bull(ModelPart root, LivingEntityRenderState state) {
		if (kindOf(state) != VoidlingFlag.MUSHROOM_BULL || state.isBaby) return;
		float age = state.ageInTicks;
		float still = 1 - Math.clamp(state.walkAnimationSpeed * 2.5f, 0f, 1f);
		float breath = Mth.sin(age * 0.1f);
		ModelPart head = root.getChild("head");
		head.y += 2.2f + breath * 0.3f;
		head.z += 0.5f;
		head.xRot += 0.3f + breath * 0.04f;
		float cycle = Mth.frac(age / 120);
		if (cycle < 0.3f) {
			float paw = Math.max(0, Mth.sin(cycle / 0.3f * 3 * (float) Math.PI * 2)) * still;
			ModelPart leg = root.getChild("right_front_leg");
			leg.xRot -= paw * 0.7f;
			leg.y -= paw * 0.8f;
		}
	}

	/** A Sven wolf prowls head low, tail lashing, and howls now and then when it stands. */
	public static void wolf(ModelPart root, WolfRenderState state) {
		int kind = kindOf(state);
		boolean old = kind == VoidlingFlag.OLD_WOLF;
		if (!old && (kind < VoidlingFlag.SVEN || kind >= VoidlingFlag.BLOODFIEND) || state.isSitting || state.isBaby) return;
		float age = state.ageInTicks;
		float walk = Math.clamp(state.walkAnimationSpeed * 2.5f, 0f, 1f);
		float still = 1 - walk;
		ModelPart head = root.getChild("head");
		ModelPart tail = root.getChild("tail");
		if (old) {
			// Stiff and tired: head hung, tail down, slow heavy breaths, a shake of the coat now and then.
			float slow = Mth.sin(age * 0.07f);
			float shiver = Mth.frac(age / 220) < 0.08f ? Mth.sin(age * 1.7f) * 0.09f * still : 0;
			head.y += 2.2f + slow * 0.5f;
			head.xRot += 0.2f;
			head.zRot += shiver * 1.5f;
			tail.xRot -= 0.35f;
			root.getChild("upper_body").y += 0.2f + slow * 0.2f;
			root.getChild("upper_body").zRot += shiver;
			root.getChild("body").y -= slow * 0.2f;
			return;
		}
		float cycle = Mth.frac(age / 160);
		float howl = cycle < 0.2f ? Mth.sin(Math.min(1, cycle / 0.2f * 1.6f) * (float) Math.PI / 2)
			* Math.min(1, (0.2f - cycle) / 0.04f) * still : 0;
		float breath = Mth.sin(age * 0.12f);
		head.y += (1.6f + breath * 0.3f) * (1 - howl) - howl;
		head.xRot += 0.12f * (1 - howl) - howl * 0.75f;
		tail.yRot += Mth.sin(age * 0.16f) * (0.35f * still + 0.15f);
		float hackles = Mth.sin(age * 0.45f) * 0.012f;
		root.getChild("upper_body").y -= 0.4f + breath * 0.2f;
		root.getChild("upper_body").zRot += hackles;
		root.getChild("body").y -= breath * 0.15f;
	}
}
