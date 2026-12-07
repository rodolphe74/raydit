package rodoco.raydit.syntax;

import org.fife.ui.rsyntaxtextarea.Token;

import rodoco.redit.raydit.generated.PovrayLexer;

public class PovRayTokenMaker extends LexerTokenMaker {
	public PovRayTokenMaker() {
		super(PovrayLexer::new, true, true);
	}

	@Override
	public String getBracketPairs() {
		return "{}()[]<>";
	}

	@Override
	public boolean getCurlyBracesDenoteCodeBlocks(int languageIndex) {
		return true;
	}

	@Override
	public boolean getShouldIndentNextLineAfter(Token token) {
		return token != null && (token.isLeftCurly() || "{".equals(token.getLexeme()));
	}
}