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
		this(lexerFactory, supportsBlockComment, false);
	}

	public LexerTokenMaker(Function<Reader, SyntaxLexer> lexerFactory, boolean supportsBlockComment,
			boolean curlyBraces) {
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
			if (supportsBlockComment && initialTokenType == Token.COMMENT_MULTILINE) {
				addToken(array, offset, offset, Token.COMMENT_MULTILINE, startOffset);
				return firstToken;
			}
			addNullToken();
			return firstToken;
		}

		int newStartOffset = startOffset - offset;
		String lineText = new String(array, offset, count);
		int relCursor = 0;

		// 1. Si on arrive sur la ligne déjà dans un bloc /* ... */
		if (supportsBlockComment && initialTokenType == Token.COMMENT_MULTILINE) {
			int closeIdx = lineText.indexOf("*/");
			if (closeIdx < 0) {
				// Toujours en commentaire bloc à la fin de la ligne -> pas de addNullToken()
				addToken(array, offset, end - 1, Token.COMMENT_MULTILINE, newStartOffset + offset);
				return firstToken;
			}
			int afterClose = closeIdx + 2;
			int tokEnd = Math.min(end - 1, offset + afterClose - 1);
			addToken(array, offset, tokEnd, Token.COMMENT_MULTILINE, newStartOffset + offset);
			relCursor = afterClose;
		}

		// 2. Analyse du reste de la ligne (ou de toute la ligne hors bloc déjà ouvert)
		if (relCursor < count) {
			String remainder = lineText.substring(relCursor);
			int remStartOffset = offset + relCursor;

			// Vérifie si un commentaire /* ... */ s'ouvre sur ce reste et ne se ferme pas
			// avant la fin de ligne
			int openIdx = supportsBlockComment ? remainder.indexOf("/*") : -1;
			boolean unclosedBlockOnLine = false;
			String lexablePart = remainder;

			if (openIdx >= 0) {
				int closeAfterOpen = remainder.indexOf("*/", openIdx + 2);
				if (closeAfterOpen < 0) {
					unclosedBlockOnLine = true;
					lexablePart = remainder.substring(0, openIdx);
				}
			}

			int lexCursor = 0;
			if (!lexablePart.isEmpty()) {
				List<TokenSpan> spans = tokenizeLine(lexablePart);
				for (TokenSpan span : spans) {
					if (span == null || span.length() <= 0) {
						continue;
					}
					int sStart = Math.max(lexCursor, Math.min(lexablePart.length(), span.offset()));
					int sEnd = Math.max(sStart, Math.min(lexablePart.length(), span.offset() + span.length()));
					if (sEnd <= sStart) {
						continue;
					}

					if (sStart > lexCursor) {
						int wsStart = remStartOffset + lexCursor;
						int wsEnd = remStartOffset + sStart - 1;
						addToken(array, wsStart, wsEnd, Token.WHITESPACE, newStartOffset + wsStart);
						lexCursor = sStart;
					}

					int tokStart = remStartOffset + sStart;
					int tokEnd = remStartOffset + sEnd - 1;
					int rstaType = RstaTokenTypes.fromTokenType(span.type());
					addToken(array, tokStart, tokEnd, rstaType, newStartOffset + tokStart);
					lexCursor = sEnd;
				}
			}

			if (unclosedBlockOnLine) {
				int commentStart = remStartOffset + openIdx;
				if (commentStart > remStartOffset + lexCursor) {
					int wsStart = remStartOffset + lexCursor;
					int wsEnd = commentStart - 1;
					addToken(array, wsStart, wsEnd, Token.WHITESPACE, newStartOffset + wsStart);
				}
				// Fin de ligne en commentaire multi-ligne : on ne met pas addNullToken()
				addToken(array, commentStart, end - 1, Token.COMMENT_MULTILINE, newStartOffset + commentStart);
				return firstToken;
			}

			int finalLexEnd = remStartOffset + lexCursor;
			if (finalLexEnd < end) {
				addToken(array, finalLexEnd, end - 1, Token.WHITESPACE, newStartOffset + finalLexEnd);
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