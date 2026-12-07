package rodoco.raydit.syntax;

import javax.swing.text.Segment;
import org.fife.ui.rsyntaxtextarea.*;

public class MonLangageTokenMaker extends AbstractTokenMaker {

	@Override
	public TokenMap getWordsToHighlight() {
		TokenMap tokenMap = new TokenMap();
		tokenMap.put("if", Token.RESERVED_WORD);
		tokenMap.put("else", Token.RESERVED_WORD);
		tokenMap.put("int", Token.DATA_TYPE);
		return tokenMap;
	}

	@Override
	public Token getTokenList(Segment text, int initialTokenType, int startOffset) {
		resetTokenList(); // Réinitialise la liste chaînée interne

		char[] array = text.array;
		int offset = text.offset;
		int count = text.count;
		int end = offset + count;

		int newStartOffset = startOffset - offset;
		int currentTokenStart = offset;
		int currentTokenType = initialTokenType;

		for (int i = offset; i < end; i++) {
			char c = array[i];

			switch (currentTokenType) {
			case Token.NULL:
				currentTokenStart = i;
				if (Character.isDigit(c)) {
					currentTokenType = Token.LITERAL_NUMBER_DECIMAL_INT;
				} else if (Character.isLetter(c)) {
					currentTokenType = Token.IDENTIFIER;
				} else {
					currentTokenType = Token.WHITESPACE; // Simplifié pour l'exemple
				}
				break;

			case Token.LITERAL_NUMBER_DECIMAL_INT:
				if (!Character.isDigit(c)) {
					addToken(array, currentTokenStart, i - 1, currentTokenType, newStartOffset + currentTokenStart);
					currentTokenType = Token.NULL;
					i--; // On retraite le caractère courant
				}
				break;

			case Token.IDENTIFIER:
				if (!Character.isLetterOrDigit(c)) {
					// Vérifie automatiquement si l'identifiant est dans getWordsToHighlight()
					int index = wordsToHighlight.get(array, currentTokenStart, i - 1);
					int type = (index > -1) ? index : Token.IDENTIFIER;
					addToken(array, currentTokenStart, i - 1, type, newStartOffset + currentTokenStart);
					currentTokenType = Token.NULL;
					i--;
				}
				break;

			default:
				if (Character.isLetterOrDigit(c)) {
					addToken(array, currentTokenStart, i - 1, currentTokenType, newStartOffset + currentTokenStart);
					currentTokenType = Token.NULL;
					i--;
				}
				break;
			}
		}

		// Clôture du dernier token de la ligne
		if (currentTokenType != Token.NULL) {
			if (currentTokenType == Token.IDENTIFIER) {
				int index = wordsToHighlight.get(array, currentTokenStart, end - 1);
				currentTokenType = (index > -1) ? index : Token.IDENTIFIER;
			}
			addToken(array, currentTokenStart, end - 1, currentTokenType, newStartOffset + currentTokenStart);
		}

		// Termine obligatoirement la liste par un Token nul (sauf si multi-ligne en
		// cours)
		addNullToken();
		return firstToken;
	}
}
