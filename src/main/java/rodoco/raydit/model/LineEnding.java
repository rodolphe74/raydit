package rodoco.raydit.model;

public enum LineEnding {
	LF("\n", "LF"), CRLF("\r\n", "CRLF"), CR("\r", "CR");

	private final String sequence;
	private final String label;

	LineEnding(String sequence, String label) {
		this.sequence = sequence;
		this.label = label;
	}

	public String sequence() {
		return sequence;
	}

	public String label() {
		return label;
	}

	/**
	 * Détecte le style de fin de ligne dominant d'un texte brut.
	 */
	public static LineEnding detect(String text) {
		if (text == null || text.isEmpty()) {
			return LF;
		}
		int crlfCount = 0;
		int lfCount = 0;
		int crOnlyCount = 0;

		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (c == '\r') {
				if (i + 1 < text.length() && text.charAt(i + 1) == '\n') {
					crlfCount++;
					i++;
				} else {
					crOnlyCount++;
				}
			} else if (c == '\n') {
				lfCount++;
			}
		}

		if (crlfCount >= lfCount && crlfCount >= crOnlyCount && crlfCount > 0) {
			return CRLF;
		}
		if (crOnlyCount > lfCount && crOnlyCount > 0) {
			return CR;
		}
		return LF;
	}

	/**
	 * Normalise toutes les fins de ligne vers {@code \n} pour l'édition en mémoire.
	 */
	public static String normalizeToLf(String text) {
		if (text == null) {
			return "";
		}
		return text.replace("\r\n", "\n").replace('\r', '\n');
	}

	/**
	 * Applique la séquence de fin de ligne cible à un texte normalisé en
	 * {@code \n}.
	 */
	public static String applyToText(String lfText, LineEnding lineEnding) {
		String normalized = normalizeToLf(lfText);
		LineEnding target = (lineEnding != null) ? lineEnding : LF;
		return switch (target) {
		case LF -> normalized;
		case CRLF -> normalized.replace("\n", "\r\n");
		case CR -> normalized.replace("\n", "\r");
		};
	}
}