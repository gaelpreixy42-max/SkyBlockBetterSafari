package dev.sbbs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/**
 * Draws the shapes the auras and the deaths are made of, about one point (a mob's feet), with the
 * world's own axes. Everything is gathered first and handed to the game once for each texture.
 */
final class AuraBrush {

	private static final int FULL = 0xF000F0;
	private static final Map<String, RenderType> types = new HashMap<>();

	private record Quad(float[] corners, int[] tints) {
	}

	private final SubmitNodeCollector nodes;
	/** The point everything is measured from, as seen from the camera. */
	private final float ox;
	private final float oy;
	private final float oz;
	/** Which way is "right" for something facing the camera and standing upright. */
	final float rx;
	final float rz;
	/** Multiplies every opacity. */
	float fade = 1;
	private final Map<String, List<Quad>> quads = new LinkedHashMap<>();

	AuraBrush(SubmitNodeCollector nodes, float ox, float oy, float oz) {
		this.nodes = nodes;
		this.ox = ox;
		this.oy = oy;
		this.oz = oz;
		float flat = (float) Math.hypot(ox, oz);
		rx = flat < 0.001f ? 1 : -oz / flat;
		rz = flat < 0.001f ? 0 : ox / flat;
	}

	private int argb(int colour, float alpha) {
		return (int) (Math.max(0, Math.min(1, alpha * fade)) * 255) << 24 | colour;
	}

	/** A square lying on the ground, turned about its middle. */
	void flat(String texture, float y, float radius, float turn, int colour, float alpha) {
		flat(texture, 0, y, 0, radius, turn, colour, alpha);
	}

	void flat(String texture, float x, float y, float z, float radius, float turn, int colour, float alpha) {
		float c = (float) Math.cos(turn) * radius;
		float s = (float) Math.sin(turn) * radius;
		int tint = argb(colour, alpha);
		quad(texture, new float[] {x - c + s, y, z - s - c, 0, 0}, new float[] {x - c - s, y, z - s + c, 0, 1},
			new float[] {x + c - s, y, z + s + c, 1, 1}, new float[] {x + c + s, y, z + s - c, 1, 0}, tint, tint);
	}

	/**
	 * An upright card facing the camera, tipped by "roll" in its own plane, showing the texture from
	 * "top" to "bottom". A negative width mirrors it.
	 */
	void card(String texture, float x, float y, float z, float halfWide, float halfTall, float roll, float top,
			float bottom, int colour, float alpha) {
		float c = (float) Math.cos(roll);
		float s = (float) Math.sin(roll);
		// Turned towards the camera from where the card stands, which matters when it is close.
		float away = (float) Math.hypot(ox + x, oz + z);
		float rx = away < 0.001f ? this.rx : -(oz + z) / away;
		float rz = away < 0.001f ? this.rz : (ox + x) / away;
		float[][] corners = new float[4][];
		float[][] marks = {{-1, 1, 0, top}, {-1, -1, 0, bottom}, {1, -1, 1, bottom}, {1, 1, 1, top}};
		for (int i = 0; i < 4; i++) {
			float u = marks[i][0] * halfWide;
			float v = marks[i][1] * halfTall;
			float across = u * c - v * s;
			corners[i] = new float[] {x + rx * across, y + u * s + v * c, z + rz * across, marks[i][2], marks[i][3]};
		}
		int tint = argb(colour, alpha);
		quad(texture, corners[0], corners[1], corners[2], corners[3], tint, tint);
	}

	void card(String texture, float x, float y, float z, float half, int colour, float alpha) {
		card(texture, x, y, z, half, half, 0, 0, 1, colour, alpha);
	}

	/** A length of ribbon between two points given as x, y, z, half height and opacity. */
	void strip(float[] from, float[] to, int colour, int heart, float bright) {
		boolean upright = Math.abs(to[1] - from[1]) > Math.hypot(to[0] - from[0], to[2] - from[2]);
		for (int pass = 0; pass < 2; pass++) {
			// A wide soft band, then a thin bright one along its middle.
			float size = pass == 0 ? 1 : 0.35f;
			int tint = pass == 0 ? colour : heart;
			float sx = upright ? rx : 0;
			float sy = upright ? 0 : 1;
			float sz = upright ? rz : 0;
			float a = from[3] * size;
			float b = to[3] * size;
			float lift = pass * 0.004f;
			quad("beam",
				new float[] {from[0] + sx * a, from[1] + sy * a + lift, from[2] + sz * a, 0, 0},
				new float[] {from[0] - sx * a, from[1] - sy * a + lift, from[2] - sz * a, 1, 0},
				new float[] {to[0] - sx * b, to[1] - sy * b + lift, to[2] - sz * b, 1, 1},
				new float[] {to[0] + sx * b, to[1] + sy * b + lift, to[2] + sz * b, 0, 1},
				argb(tint, from[4] * bright), argb(tint, to[4] * bright));
		}
	}

	/**
	 * A streak of light from one point to another, turned so that its width always shows: its two
	 * ends have their own half widths and opacities.
	 */
	void streak(float ax, float ay, float az, float bx, float by, float bz, float wideA, float wideB, int colour,
			int heart, float alphaA, float alphaB) {
		float dx = bx - ax;
		float dy = by - ay;
		float dz = bz - az;
		// Across the streak and across the line of sight.
		float vx = ox + (ax + bx) / 2;
		float vy = oy + (ay + by) / 2;
		float vz = oz + (az + bz) / 2;
		float sx = dy * vz - dz * vy;
		float sy = dz * vx - dx * vz;
		float sz = dx * vy - dy * vx;
		float length = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
		if (length < 0.00001f) return;
		sx /= length;
		sy /= length;
		sz /= length;
		for (int pass = 0; pass < 2; pass++) {
			float a = wideA * (pass == 0 ? 1 : 0.35f);
			float b = wideB * (pass == 0 ? 1 : 0.35f);
			int tint = pass == 0 ? colour : heart;
			quad("beam",
				new float[] {ax + sx * a, ay + sy * a, az + sz * a, 0, 0},
				new float[] {ax - sx * a, ay - sy * a, az - sz * a, 1, 0},
				new float[] {bx - sx * b, by - sy * b, bz - sz * b, 1, 1},
				new float[] {bx + sx * b, by + sy * b, bz + sz * b, 0, 1},
				argb(tint, alphaA), argb(tint, alphaB));
		}
	}

	/** Four corners as x, y, z, u, v: drawn from both sides; the first two take the first colour. */
	private void quad(String texture, float[] a, float[] b, float[] c, float[] d, int first, int second) {
		if ((first >>> 24) == 0 && (second >>> 24) == 0) return;
		float[] corners = new float[20];
		float[][] given = {a, b, c, d};
		for (int i = 0; i < 4; i++) System.arraycopy(given[i], 0, corners, i * 5, 5);
		quads.computeIfAbsent(texture, t -> new ArrayList<>()).add(new Quad(corners, new int[] {first, first, second, second}));
	}

	private static RenderType type(String name) {
		return types.computeIfAbsent(name,
			n -> RenderTypes.eyes(Identifier.fromNamespaceAndPath("sbbs", "textures/effect/aura/" + n + ".png")));
	}

	/** Hands everything drawn so far to the game. */
	void flush() {
		PoseStack world = new PoseStack();
		world.translate(ox, oy, oz);
		for (var entry : quads.entrySet()) {
			List<Quad> list = List.copyOf(entry.getValue());
			nodes.order(1).submitCustomGeometry(world, type(entry.getKey()), (last, buffer) -> {
				for (Quad quad : list) {
					for (int i = 0; i < 4; i++) point(buffer, last, quad, i);
					for (int i = 3; i >= 0; i--) point(buffer, last, quad, i);
				}
			});
		}
		quads.clear();
	}

	private static void point(VertexConsumer buffer, PoseStack.Pose pose, Quad quad, int i) {
		float[] at = quad.corners;
		int k = i * 5;
		buffer.addVertex(pose, at[k], at[k + 1], at[k + 2]).setColor(quad.tints[i]).setUv(at[k + 3], at[k + 4])
			.setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL).setNormal(pose, 0, 1, 0);
	}
}
