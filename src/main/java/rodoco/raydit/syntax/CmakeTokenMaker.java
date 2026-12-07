package rodoco.raydit.syntax;

import rodoco.redit.raydit.generated.CmakeLexer;

public class CmakeTokenMaker extends LexerTokenMaker {
	public CmakeTokenMaker() {
		super(CmakeLexer::new, false, false);
	}
}