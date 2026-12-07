package rodoco.raydit.main;

import javax.swing.SwingUtilities;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.formdev.flatlaf.FlatDarkLaf;

import rodoco.raydit.controller.ActionManager;
import rodoco.raydit.controller.EditorController;
import rodoco.raydit.model.EditorModel;
import rodoco.raydit.ui.EditorFrame;
import rodoco.raydit.ui.EditorUiBuilder;

public class Raydit {

	private static final Logger LOGGER = LoggerFactory.getLogger(Raydit.class);

	public static void main(String[] args) {
		SwingUtilities.invokeLater(() -> {
			LOGGER.debug("Démarrage de l'application");
			FlatDarkLaf.setup();

			EditorModel model = new EditorModel();
			ActionManager actionManager = new ActionManager();
			EditorUiBuilder uiBuilder = new EditorUiBuilder(actionManager);
			EditorFrame frame = new EditorFrame(actionManager, uiBuilder);

			new EditorController(model, actionManager, frame, uiBuilder);

			frame.setVisible(true);
		});
	}
}