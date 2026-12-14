package dev.sbbs.client.items;

import java.util.Locale;

/**
 * The search syntax NotEnoughUpdates players know.
 *
 * <p>The words typed must begin consecutive words of the name or of the description:
 * {@code ench po} finds "Enchanted Pork". A single word is also read as initials, so
 * {@code aotv} finds "Aspect of the Void". {@code |} means or, {@code &} and, {@code !} not,
 * and {@code title:}, {@code desc:} or {@code id:} look in one place only.
 */
final class Search {

	private Search() {
	}

	static String[] words(String text) {
		return text.toLowerCase(Locale.ROOT).replaceAll("[^0-9a-z ]", "").trim().split(" +");
	}

	/** Whether something with these words and this id answers the query. */
	static boolean matches(String query, String[] title, String[] lore, String id) {
		boolean result = false;
		char operator = '|';
		int from = 0;
		for (int i = 0; i <= query.length(); i++) {
			if (i < query.length() && query.charAt(i) != '|' && query.charAt(i) != '&') continue;
			boolean here = term(query.substring(from, i), title, lore, id);
			result = operator == '|' ? result || here : result && here;
			if (i < query.length()) operator = query.charAt(i);
			from = i + 1;
		}
		return result;
	}

	private static boolean term(String term, String[] title, String[] lore, String id) {
		String text = term.trim().toLowerCase(Locale.ROOT);
		boolean not = text.startsWith("!");
		if (not) text = text.substring(1);
		boolean found;
		if (text.startsWith("title:")) {
			found = run(words(text.substring(6)), title);
		} else if (text.startsWith("desc:")) {
			found = run(words(text.substring(5)), lore);
		} else if (text.startsWith("id:")) {
			found = id.toLowerCase(Locale.ROOT).startsWith(text.substring(3));
		} else {
			String[] words = words(text);
			found = run(words, title) || run(words, lore)
				|| words.length == 1 && words[0].length() > 1 && run(words[0].split(""), title);
		}
		return found != not;
	}

	/** Whether the wanted words begin consecutive words of the text. */
	private static boolean run(String[] wanted, String[] text) {
		for (int start = 0; start + wanted.length <= text.length; start++) {
			int i = 0;
			while (i < wanted.length && text[start + i].startsWith(wanted[i])) i++;
			if (i == wanted.length) return true;
		}
		return false;
	}
}
