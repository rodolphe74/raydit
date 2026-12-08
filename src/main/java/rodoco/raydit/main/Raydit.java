package rodoco.raydit.main;

import javax.swing.SwingUtilities;

import org.fife.ui.rsyntaxtextarea.AbstractTokenMakerFactory;
import org.fife.ui.rsyntaxtextarea.TokenMakerFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.formdev.flatlaf.FlatDarkLaf;

import rodoco.raydit.controller.ActionManager;
import rodoco.raydit.controller.EditorController;
import rodoco.raydit.model.EditorPreferences;
import rodoco.raydit.syntax.CmakeTokenMaker;
import rodoco.raydit.syntax.PovRayTokenMaker;
import rodoco.raydit.ui.EditorFrame;
import rodoco.raydit.ui.EditorUiBuilder;

public class Raydit {

	private static final Logger LOGGER = LoggerFactory.getLogger(Raydit.class);

	public static void registerCustomSyntaxStyles() {
		AbstractTokenMakerFactory factory = (AbstractTokenMakerFactory) TokenMakerFactory.getDefaultInstance();
		factory.putMapping("text/cmake", CmakeTokenMaker.class.getName());
		factory.putMapping("text/povray", PovRayTokenMaker.class.getName());
	}

	public static void main(String[] args) {
		SwingUtilities.invokeLater(() -> {
			LOGGER.debug("Démarrage de l'application");
			FlatDarkLaf.setup();

			registerCustomSyntaxStyles();
			EditorPreferences preferences = EditorPreferences.loadOrDefault();
			ActionManager actionManager = new ActionManager();
			EditorUiBuilder uiBuilder = new EditorUiBuilder(actionManager);
			EditorFrame frame = new EditorFrame(actionManager, uiBuilder, preferences);

			new EditorController(actionManager, frame, uiBuilder);

			frame.setVisible(true);
		});
	}
}