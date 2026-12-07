package rodoco.raydit.syntax;

import org.fife.ui.rsyntaxtextarea.Token;

public final class RstaTokenTypes {

	private RstaTokenTypes() {
	}

	public static int fromTokenType(TokenType type) {
		if (type == null) {
			return Token.IDENTIFIER;
		}
		return switch (type) {
		case PLAIN -> Token.IDENTIFIER;
		case KEYWORD -> Token.RESERVED_WORD;
		case TYPE -> Token.DATA_TYPE;
		case STRING -> Token.LITERAL_STRING_DOUBLE_QUOTE;
		case NUMBER -> Token.LITERAL_NUMBER_DECIMAL_INT;
		case COMMENT -> Token.COMMENT_EOL;
		case PREPROCESSOR -> Token.PREPROCESSOR;
		case TAG -> Token.MARKUP_TAG_NAME;
		case ATTRIBUTE -> Token.MARKUP_TAG_ATTRIBUTE;
		case PUNCTUATION -> Token.SEPARATOR;
		case OPERATOR -> Token.OPERATOR;
		};
	}
}