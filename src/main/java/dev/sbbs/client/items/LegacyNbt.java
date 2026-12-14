package dev.sbbs.client.items;

/**
 * The item data in NEU-REPO is written the way Minecraft 1.8 wrote it, where a list numbers
 * its elements: {@code [0:"a",1:"b"]}. Today's parser takes {@code ["a","b"]}.
 */
final class LegacyNbt {

	private LegacyNbt() {
	}

	static String modernise(String text) {
		StringBuilder out = new StringBuilder(text.length());
		StringBuilder open = new StringBuilder();
		char quote = 0;
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			out.append(c);
			if (quote != 0) {
				if (c == '\\' && i + 1 < text.length()) out.append(text.charAt(++i));
				else if (c == quote) quote = 0;
				continue;
			}
			if (c == '"') quote = c;
			else if (c == '{' || c == '[') open.append(c);
			else if ((c == '}' || c == ']') && !open.isEmpty()) open.setLength(open.length() - 1);
			if ((c == '[' || c == ',') && !open.isEmpty() && open.charAt(open.length() - 1) == '[') {
				int end = i + 1;
				while (end < text.length() && Character.isDigit(text.charAt(end))) end++;
				if (end > i + 1 && end < text.length() && text.charAt(end) == ':') i = end;
			}
		}
		return out.toString();
	}
}
