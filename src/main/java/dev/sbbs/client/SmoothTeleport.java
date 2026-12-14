package dev.sbbs.client;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/**
 * Turns the jump of a SkyBlock teleport item into a short glide of the view.
 *
 * <p>Only the picture is affected, and only after the server has moved the player: nothing is
 * predicted, nothing is sent, and the player is already where Hypixel put them while the view
 * is still catching up.
 */
public final class SmoothTeleport {

	private static final Set<String> ITEMS = Set.of(
		"ASPECT_OF_THE_END", "ASPECT_OF_THE_VOID",
		"ASPECT_OF_THE_LEECH_1", "ASPECT_OF_THE_LEECH_2", "ASPECT_OF_THE_LEECH_3",
		"HYPERION", "VALKYRIE", "SCYLLA", "ASTRAEA", "NECRON_BLADE");

	/** A move from the server this long after using an item is taken to be its doing. */
	private static final long ANSWER_MILLIS = 1500;
	/** Further than any of these items reaches: a warp to somewhere else, which should not glide. */
	private static final double MAX_BLOCKS = 75;

	private static long usedAt;
	private static Vec3 before;
	/** From where the player now is back to where the view was when the glide began. */
	private static Vec3 offset = Vec3.ZERO;
	private static long startedAt;

	private SmoothTeleport() {
	}

	public static void register() {
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (level.isClientSide()) used(player, hand);
			return InteractionResult.PASS;
		});
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide()) used(player, hand);
			return InteractionResult.PASS;
		});
	}

	private static void used(Player player, InteractionHand hand) {
		if (hand == InteractionHand.MAIN_HAND && ITEMS.contains(skyblockId(player.getItemInHand(hand)))) {
			usedAt = System.currentTimeMillis();
		}
	}

	private static String skyblockId(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return data == null ? "" : data.copyTag().getStringOr("id", "");
	}

	/** Just before the server moves the player. */
	public static void beforeServerMove() {
		Player player = Minecraft.getInstance().player;
		before = player == null ? null : player.position();
	}

	/** Just after. */
	public static void afterServerMove() {
		Player player = Minecraft.getInstance().player;
		Vec3 from = before;
		before = null;
		long now = System.currentTimeMillis();
		if (player == null || from == null || now - usedAt > ANSWER_MILLIS) return;
		if (!ConfigManager.get().items.smoothTeleport) return;
		Vec3 jump = from.subtract(player.position());
		if (jump.length() > MAX_BLOCKS) return;
		// Starting from wherever the view is now, so quick teleports chain without a snap.
		offset = jump.add(remaining(now));
		startedAt = now;
	}

	/** How far behind the player the view still is. */
	public static Vec3 remaining(long now) {
		if (offset == Vec3.ZERO) return Vec3.ZERO;
		double t = (now - startedAt) / (double) Math.max(1, ConfigManager.get().items.smoothTeleportMillis);
		if (t >= 1) {
			offset = Vec3.ZERO;
			return Vec3.ZERO;
		}
		// Fast at first, settling at the end.
		double left = Math.pow(1 - Math.max(0, t), 3);
		return offset.scale(left);
	}

	/** A new world: nothing to glide from. */
	public static void reset() {
		usedAt = 0;
		before = null;
		offset = Vec3.ZERO;
	}
}
