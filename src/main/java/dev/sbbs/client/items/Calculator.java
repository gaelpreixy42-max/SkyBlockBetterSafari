package dev.sbbs.client.items;

/** The arithmetic of the search bar: {@code + - * / ( )}, and k, m, b for large numbers. */
final class Calculator {

	private final String text;
	private int at;

	private Calculator(String text) {
		this.text = text;
	}

	/** The result, or {@code null} when the text is a search rather than a sum. */
	static Double evaluate(String input) {
		String text = input.replace(" ", "").toLowerCase(java.util.Locale.ROOT);
		// A lone number is a search; a sum needs an operator or a suffix.
		if (!text.matches("[0-9.+\\-*/()kmb]+") || !text.matches(".*([0-9)kmb][+\\-*/]|[0-9][kmb]).*")) return null;
		try {
			Calculator calculator = new Calculator(text);
			double result = calculator.sum();
			return calculator.at == text.length() && Double.isFinite(result) ? result : null;
		} catch (RuntimeException unfinished) {
			return null;
		}
	}

	private double sum() {
		double value = product();
		while (at < text.length() && (text.charAt(at) == '+' || text.charAt(at) == '-')) {
			value = text.charAt(at++) == '+' ? value + product() : value - product();
		}
		return value;
	}

	private double product() {
		double value = factor();
		while (at < text.length() && (text.charAt(at) == '*' || text.charAt(at) == '/')) {
			value = text.charAt(at++) == '*' ? value * factor() : value / factor();
		}
		return value;
	}

	private double factor() {
		if (text.charAt(at) == '-') {
			at++;
			return -factor();
		}
		double value;
		if (text.charAt(at) == '(') {
			at++;
			value = sum();
			if (text.charAt(at++) != ')') throw new IllegalArgumentException("unclosed");
		} else {
			int from = at;
			while (at < text.length() && (Character.isDigit(text.charAt(at)) || text.charAt(at) == '.')) at++;
			value = Double.parseDouble(text.substring(from, at));
		}
		while (at < text.length() && "kmb".indexOf(text.charAt(at)) >= 0) {
			value *= switch (text.charAt(at++)) {
				case 'k' -> 1_000;
				case 'm' -> 1_000_000;
				default -> 1_000_000_000;
			};
		}
		return value;
	}
}
