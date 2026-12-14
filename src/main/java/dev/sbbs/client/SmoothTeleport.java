package dev.sbbs.client;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/**
 * Turns the jump of a SkyBlock teleport item into a short glide of the view, timed and
 * triggered as NotEnoughUpdates does it.
 *
 * <p>Only the picture is affected, and only after the server has moved the player: nothing is
 * predicted, nothing is sent, and the player is already where Hypixel put them while the view
 * is still catching up.
 */
public final class SmoothTeleport {

	private static final Set<String> ASPECTS = Set.of(
		"ASPECT_OF_THE_END", "ASPECT_OF_THE_VOID",
		"ASPECT_OF_THE_LEECH_1", "ASPECT_OF_THE_LEECH_2", "ASPECT_OF_THE_LEECH_3");
	private static final Set<String> WITHER_BLADES = Set.of("HYPERION", "VALKYRIE", "SCYLLA", "ASTRAEA");

	/** A move from the server this long after using an item is taken to be its doing. */
	private static final long ANSWER_MILLIS = 1000;
	/** Further than any of these items reaches: a warp to somewhere else, which should not glide. */
	private static final double MAX_BLOCKS = 75;

	private static long usedAt;
	/** How long one teleport with the item last used takes to glide. */
	private static int perTeleport;
	private static Vec3 before;
	/** From where the player now is to where the view still is. */
	private static Vec3 offset = Vec3.ZERO;
	private static long millisLeft;
	private static long movedAt;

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
		if (hand != InteractionHand.MAIN_HAND) return;
		SbbsConfig.ItemsConfig config = ConfigManager.get().items;
		ItemStack stack = player.getItemInHand(hand);
		CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
		if (custom == null) return;
		var data = custom.copyTag();
		String id = data.getStringOr("id", "");

		boolean aspect = ASPECTS.contains(id);
		boolean etherwarp = player.isShiftKeyDown()
			&& (id.equals("ETHERWARP_CONDUIT") || aspect && data.getIntOr("ethermerge", 0) == 1);
		// A Wither blade only moves you once it carries Shadow Warp.
		boolean blade = WITHER_BLADES.contains(id)
			&& data.getListOrEmpty("ability_scroll").toString().contains("SHADOW_WARP_SCROLL");

		int millis = etherwarp ? config.etherwarpMillis
			: aspect && config.smoothTeleport || blade && config.smoothWither ? config.smoothTeleportMillis : 0;
		if (etherwarp && !config.smoothTeleport) millis = 0;
		if (millis <= 0) return;
		perTeleport = millis;
		usedAt = System.currentTimeMillis();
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
		Vec3 jump = from.subtract(player.position());
		if (jump.length() > MAX_BLOCKS) return;
		// Teleports in quick succession add up, to no more than the time of two.
		offset = remaining(now).equals(Vec3.ZERO) ? jump : offset.add(jump);
		millisLeft = Math.min(millisLeft + perTeleport, perTeleport * 2L);
		movedAt = now;
	}

	/** How far behind the player the view still is. It closes the gap at a steady pace. */
	public static Vec3 remaining(long now) {
		if (millisLeft <= 0) return Vec3.ZERO;
		long passed = Math.min(Math.max(0, now - movedAt), millisLeft);
		if (passed > 0) {
			offset = offset.scale(1 - passed / (double) millisLeft);
			millisLeft -= passed;
			movedAt = now;
		}
		if (millisLeft <= 0) {
			offset = Vec3.ZERO;
			return Vec3.ZERO;
		}
		Player player = Minecraft.getInstance().player;
		if (player == null) return offset;
		// Rather over the block than through it, when the straight line runs into one.
		Vec3 feet = player.position().add(offset);
		if (player.level().getBlockState(BlockPos.containing(feet)).isAir()) return offset;
		return new Vec3(offset.x, offset.y + Math.ceil(feet.y) - feet.y, offset.z);
	}

	/** A new world: nothing to glide from. */
	public static void reset() {
		usedAt = 0;
		before = null;
		offset = Vec3.ZERO;
		millisLeft = 0;
	}
}
