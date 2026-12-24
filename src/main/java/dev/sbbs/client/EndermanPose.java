package dev.sbbs.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;
import net.minecraft.util.Mth;

/**
 * How the endermen SBBS gives a look to hold themselves and move: each kind in its own manner. Their
 * limbs have elbows and knees: the feet are put where they should be and the knees follow, so they
 * stay on the ground. All of it is kept close to the hitbox, which does not change, so that it is
 * never in the way of aiming.
 *
 * <p>Model units are sixteenths of a block; y points down, the ground is at 24, and -z is ahead.
 */
public final class EndermanPose {

	static final float THIGH = 15;
	static final float SHIN = 14;
	private static final float GROUND = 24;
	private static final float TURN = (float) (Math.PI * 2);

	/** A leg or arm: the swing of its upper half, its spread to the side, and the bend of the lower half. */
	public record Limb(float swing, float spread, float bend) {
	}

	/**
	 * A manner: each pair is standing then walking. {@code hover} lifts the whole mob off the ground;
	 * {@code arm} and {@code elbow} swing and bend the arms, negative ahead; {@code arms} spreads them.
	 */
	private record Manner(float crouch, float walkCrouch, float lean, float walkLean, float arm, float walkArm,
			float arms, float elbow, float walkElbow, float armSwing, float legs, float reach, float pace, float hover,
			float head, float sway, float twitch, float claws) {
	}

	private static final Manner EXTREMIST = new Manner(2, 3, 0.17f, 0.3f, 0.14f, 0.34f, 0.09f, -0.55f, -0.8f, 0.16f,
		0.035f, 5.5f, 1.1f, 0, 0.06f, 0.07f, 1, 0.18f);
	/** A zealot at prayer: upright, hands joined before the chest, head bowed. */
	private static final Manner FANATIC = new Manner(0.8f, 1.5f, 0.06f, 0.14f, 0.15f, 0.15f, -0.1f, -2.7f, -2.6f, 0.04f,
		0, 3.5f, 1.2f, 0, 0.3f, 0.025f, 0, -1);
	/** A Seraph hovers, legs hanging, arms open. */
	private static final Manner SERAPH = new Manner(1, 1, -0.02f, 0.22f, -0.12f, 0.3f, 0.2f, -0.35f, -0.4f, 0.05f,
		0.03f, 2.5f, 0.6f, 3, -0.04f, 0.05f, 0, 0.12f);
	private static final Manner ZEALOT = new Manner(1.2f, 2, 0.09f, 0.2f, -0.05f, 0.1f, 0.06f, -0.35f, -0.5f, 0.2f,
		0.02f, 5, 1.1f, 0, 0.05f, 0.04f, 0.6f, -1);
	/** The Bruiser: low and wide, fists up, heavy of step. */
	private static final Manner BRUISER = new Manner(3.5f, 4, 0.22f, 0.3f, 0.05f, 0.1f, 0.17f, -0.55f, -0.6f, 0.14f,
		0.09f, 6, 0.8f, 0, 0.02f, 0.03f, 0, 0.1f);
	private static final Manner SPECIAL = new Manner(1, 2, 0.02f, 0.14f, -0.1f, 0.1f, 0.18f, -0.5f, -0.55f, 0.1f,
		0.03f, 4.5f, 1, 0, -0.03f, 0.05f, 0, -1);

	/** The Radical: coiled to spring, arms thrown back and wide, claws open, never still. */
	private static final Manner RADICAL = new Manner(2.6f, 3.4f, 0.27f, 0.4f, 0.4f, 0.55f, 0.36f, -0.45f, -0.7f, 0.18f,
		0.07f, 6, 1.25f, 0, -0.06f, 0.09f, 1.3f, 0.4f);

	/** The Maniac: bent double, arms dangling and swinging wildly, jerking all the time. */
	private static final Manner MANIAC = new Manner(3, 4, 0.36f, 0.45f, -0.25f, -0.1f, 0.3f, -0.9f, -1.1f, 0.6f,
		0.08f, 7, 1.6f, 0, -0.12f, 0.22f, 2, 0.5f);

	/** The Devotee: upright, arms held out in offering, gliding more than walking. */
	private static final Manner DEVOTEE = new Manner(1, 1.6f, 0.04f, 0.16f, -0.55f, -0.35f, 0.24f, -0.8f, -0.8f, 0.05f,
		0.01f, 4, 0.8f, 0, 0.12f, 0.04f, 0, -1);

	private static Manner manner(int kind) {
		if (kind == VoidlingFlag.DEVOTEE) return DEVOTEE;
		if (kind == VoidlingFlag.MANIAC) return MANIAC;
		if (kind == VoidlingFlag.RADICAL) return RADICAL;
		if (kind == VoidlingFlag.EXTREMIST) return EXTREMIST;
		if (kind == VoidlingFlag.FANATIC) return FANATIC;
		if (kind >= VoidlingFlag.SERAPH && kind < VoidlingFlag.REVENANT) return SERAPH;
		if (kind == VoidlingFlag.ZEALOT) return ZEALOT;
		if (kind == VoidlingFlag.ZEALOT_BRUISER) return BRUISER;
		if (kind == VoidlingFlag.ZEALOT_SPECIAL) return SPECIAL;
		return null;
	}

	public record Pose(float crouch, float lean, float twist, float claws, Limb rightArm, Limb leftArm,
			Limb rightLeg, Limb leftLeg) {
	}

	private EndermanPose() {
	}

	/** Whether this enderman is drawn with a pose of its own. */
	public static boolean applies(EndermanRenderState state) {
		return ConfigManager.get().mobs.mobAnimations && !state.isInvisible && state instanceof VoidlingFlag flag
			&& manner(flag.sbbs$voidling()) != null;
	}

	/** Worked out from the state alone: the model and its pieces ask separately and must agree. */
	static Pose of(EndermanRenderState state) {
		Manner m = manner(((VoidlingFlag) state).sbbs$voidling());
		float age = state.ageInTicks;
		float walk = Math.clamp(state.walkAnimationSpeed * 2.5f, 0f, 1f);
		float still = 1 - walk;
		float phase = state.walkAnimationPos * m.pace;
		float breath = Mth.sin(age * 0.09f);
		// Rises from 0 to 1 and back over a blow.
		float strike = MobGait.strike(state);
		float hurt = state.hasRedOverlay ? 1 : 0;
		float rage = state.isCreepy ? 1 : 0;
		// What hovers rises and falls slowly, its legs hanging.
		float hover = m.hover > 0 ? m.hover + Mth.sin(age * 0.06f) * 1.2f : 0;

		// The hips sink a little, and rise as each leg passes under them.
		float crouch = Mth.lerp(walk, m.crouch + breath * 0.5f, m.walkCrouch - Math.abs(Mth.sin(phase)) * 1.4f) + strike;
		float lean = Mth.lerp(walk, m.lean + breath * 0.02f, m.walkLean) + strike * 0.14f - hurt * 0.12f;
		float twist = Mth.sin(phase) * 0.09f * walk - strike * 0.3f;

		float drop = GROUND + 5 - crouch;
		Limb rightLeg = leg(phase, 0, walk, still, drop - hover * 0.5f, -1.5f, m.legs, m.reach);
		Limb leftLeg = leg(phase, 0.5f, walk, still, drop - hover * 0.5f, 1.5f, -m.legs, m.reach);

		float swing = Mth.sin(phase) * m.armSwing * walk;
		float drift = Mth.sin(age * 0.07f);
		float other = Mth.sin(age * 0.07f + 2.2f);
		float spread = m.arms + breath * 0.02f * still + rage * 0.05f + hurt * 0.08f;
		float bend = Mth.lerp(walk, m.elbow, m.walkElbow) - rage * 0.3f;
		float rightSwing = Mth.lerp(walk, m.arm + drift * m.sway, m.walkArm) + swing;
		float leftSwing = Mth.lerp(walk, m.arm + other * m.sway, m.walkArm) - swing;
		float rightBend = bend + drift * m.sway * 1.7f * still;
		float leftBend = bend + other * m.sway * 1.7f * still;
		float rightSpread = spread;
		float leftSpread = -spread;
		if (!state.carriedBlock.isEmpty()) {
			// Both hands under what it carries.
			rightSwing = leftSwing = -0.45f;
			rightBend = leftBend = -0.15f;
			rightSpread = 0.02f;
			leftSpread = -0.02f;
		}
		// The right hand comes down across; the left is drawn back.
		Limb rightArm = new Limb(Mth.lerp(strike, rightSwing, -1.15f), rightSpread + strike * 0.05f,
			Mth.lerp(strike, rightBend, -0.2f));
		Limb leftArm = new Limb(leftSwing + strike * 0.3f, leftSpread, leftBend - strike * 0.3f);

		// The fingers flex now and then, and open wide in anger or in a blow. Negative: none.
		float claws = m.claws < 0 ? -1
			: m.claws + Math.max(0, Mth.sin(age * 0.11f)) * 0.22f * still + rage * 0.25f + strike * 0.35f;
		return new Pose(crouch - hover, lean, twist, claws, rightArm, leftArm, rightLeg, leftLeg);
	}

	private static void turn(ModelPart part, Limb limb) {
		part.xRot = limb.swing();
		part.yRot = 0;
		part.zRot = limb.spread();
	}

	/** Half the cycle the foot stays down and goes back under the body; the other half it lifts and comes forward. */
	private static Limb leg(float phase, float offset, float walk, float still, float drop, float standing, float spread,
			float reach) {
		float cycle = Mth.frac(phase / TURN + offset);
		float z;
		float lift = 0;
		if (cycle < 0.5f) {
			z = -reach + cycle * 4 * reach;
		} else {
			float u = (cycle - 0.5f) * 2;
			z = reach - 2 * reach * u * u * (3 - 2 * u);
			lift = Mth.sin(u * (float) Math.PI) * 5;
		}
		return reach(Mth.lerp(walk, standing, z), drop - lift * walk, spread * still);
	}

	/** The two halves of a leg that put its foot at this point below the hip, the knee ahead. */
	private static Limb reach(float z, float y, float spread) {
		float far = Math.min(THIGH + SHIN - 0.01f, Mth.sqrt(z * z + y * y));
		float toFoot = (float) Math.atan2(z, y);
		float open = (float) Math.acos(Math.clamp((THIGH * THIGH + far * far - SHIN * SHIN) / (2 * THIGH * far), -1f, 1f));
		float thigh = toFoot - open;
		float shin = (float) Math.atan2(far * Mth.sin(toFoot) - THIGH * Mth.sin(thigh),
			far * Mth.cos(toFoot) - THIGH * Mth.cos(thigh));
		return new Limb(thigh, spread, shin - thigh);
	}

	/**
	 * Puts the model's own head and body and the points the limbs hang from. The hidden limbs are
	 * turned too, so that what other pieces fix to them follows.
	 */
	public static void apply(HumanoidModel<?> model, EndermanRenderState state) {
		boolean mine = applies(state);
		// The model is shared by every enderman: the limbs are put back for all the others.
		model.rightArm.visible = !mine;
		model.leftArm.visible = !mine;
		model.rightLeg.visible = !mine;
		model.leftLeg.visible = !mine;
		if (!mine) return;
		Pose pose = of(state);
		float age = state.ageInTicks;
		float walk = Math.clamp(state.walkAnimationSpeed * 2.5f, 0f, 1f);
		Manner m = manner(((VoidlingFlag) state).sbbs$voidling());

		// The shoulders go ahead and the hips back by the same, so that the bent body stays centred.
		float half = Mth.sin(pose.lean()) * 6;
		model.body.xRot = pose.lean();
		model.body.yRot = pose.twist();
		model.body.y += pose.crouch();
		model.body.z -= half;
		model.head.y += pose.crouch() + 0.8f;
		model.head.z -= half + 0.5f;
		for (ModelPart arm : new ModelPart[] {model.rightArm, model.leftArm}) {
			arm.y += pose.crouch() + 0.5f;
			arm.z -= half * 0.8f;
		}
		model.rightLeg.y += pose.crouch();
		model.leftLeg.y += pose.crouch();
		model.rightLeg.z += half;
		model.leftLeg.z += half;
		turn(model.rightArm, pose.rightArm());
		turn(model.leftArm, pose.leftArm());
		turn(model.rightLeg, pose.rightLeg());
		turn(model.leftLeg, pose.leftLeg());

		// The head watches; standing, it looks slowly about, and now and then cocks with a shudder.
		float twitch = Math.max(0, Mth.sin(age * 0.045f) - 0.9f) * 10 * m.twitch;
		model.head.yRot += Mth.sin(age * 0.023f) * 0.22f * (1 - walk) - pose.twist();
		model.head.xRot += m.head - (state.hasRedOverlay ? 0.25f : 0);
		model.head.zRot = (1 - walk) * (Mth.sin(age * 0.03f) * 0.06f + twitch * (0.3f + Mth.sin(age * 2.1f) * 0.05f))
			+ (state.isCreepy ? Mth.sin(age * 2.7f) * 0.07f : 0);
	}
}
