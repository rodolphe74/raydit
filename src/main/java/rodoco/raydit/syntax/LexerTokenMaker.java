package rodoco.raydit.syntax;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import javax.swing.text.Segment;

import org.fife.ui.rsyntaxtextarea.AbstractTokenMaker;
import org.fife.ui.rsyntaxtextarea.Token;
import org.fife.ui.rsyntaxtextarea.TokenMap;

public class LexerTokenMaker extends AbstractTokenMaker {

	private final Function<Reader, SyntaxLexer> lexerFactory;
	private final boolean supportsBlockComment;

	public LexerTokenMaker(Function<Reader, SyntaxLexer> lexerFactory, boolean supportsBlockComment) {
		this.lexerFactory = Objects.requireNonNull(lexerFactory, "lexerFactory requis");
		this.supportsBlockComment = supportsBlockComment;
	}

	@Override
	public TokenMap getWordsToHighlight() {
		return new TokenMap();
	}

	@Override
	public Token getTokenList(Segment text, int initialTokenType, int startOffset) {
		resetTokenList();

		char[] array = text.array;
		int offset = text.offset;
		int count = text.count;
		int end = offset + count;

		if (count <= 0) {
			addNullToken();
			return firstToken;
		}

		int newStartOffset = startOffset - offset;
		String lineText = new String(array, offset, count);
		int relCursor = 0;

		if (supportsBlockComment && initialTokenType == Token.COMMENT_MULTILINE) {
			int closeIdx = lineText.indexOf("*/");
			if (closeIdx < 0) {
				int tokenStart = offset;
				int tokenEnd = end - 1;
				addToken(array, tokenStart, tokenEnd, Token.COMMENT_MULTILINE, newStartOffset + tokenStart);
				addNullToken();
				return firstToken;
			}
			int endInLine = closeIdx + 2;
			int tokenStart = offset;
			int tokenEnd = offset + endInLine - 1;
			addToken(array, tokenStart, tokenEnd, Token.COMMENT_MULTILINE, newStartOffset + tokenStart);
			relCursor = endInLine;
		}

		if (relCursor < count) {
			List<TokenSpan> spans = tokenizeLine(lineText);

			for (TokenSpan span : spans) {
				if (span == null || span.length() <= 0) {
					continue;
				}

				int sStart = Math.max(relCursor, Math.min(count, span.offset()));
				int sEnd = Math.max(sStart, Math.min(count, span.offset() + span.length()));
				if (sEnd <= sStart) {
					continue;
				}

				if (sStart > relCursor) {
					int wsStart = offset + relCursor;
					int wsEnd = offset + sStart - 1;
					addToken(array, wsStart, wsEnd, Token.WHITESPACE, newStartOffset + wsStart);
					relCursor = sStart;
				}

				int tokStart = offset + sStart;
				int tokEnd = offset + sEnd - 1;
				int rstaType = RstaTokenTypes.fromTokenType(span.type());
				addToken(array, tokStart, tokEnd, rstaType, newStartOffset + tokStart);
				relCursor = sEnd;
			}

			if (relCursor < count) {
				int tailStart = offset + relCursor;
				int tailEnd = end - 1;
				addToken(array, tailStart, tailEnd, Token.WHITESPACE, newStartOffset + tailStart);
			}
		}

		addNullToken();
		return firstToken;
	}

	private List<TokenSpan> tokenizeLine(String lineText) {
		List<TokenSpan> result = new ArrayList<>();
		SyntaxLexer lexer = lexerFactory.apply(new StringReader(lineText));
		try {
			TokenSpan span;
			while ((span = lexer.nextToken()) != null) {
				result.add(span);
			}
		} catch (IOException ignored) {
			// Repli silencieux sur les tokens déjà collectés
		}
		return result;
	}
}
