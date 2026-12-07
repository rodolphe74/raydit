package rodoco.raydit.syntax;

import rodoco.redit.raydit.generated.PovrayLexer;

public class PovRayTokenMaker extends LexerTokenMaker {
	public PovRayTokenMaker() {
		super(PovrayLexer::new, true);
	}
}