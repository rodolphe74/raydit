package rodoco.raydit.controller;

import java.awt.Toolkit;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.KeyStroke;

import rodoco.raydit.model.DocumentTab;
import rodoco.raydit.model.EditorModel;
import rodoco.raydit.model.LineEnding;
import rodoco.raydit.model.SyntaxLanguage;
import rodoco.raydit.service.DocumentIoService;
import rodoco.raydit.ui.CharsetChooserAccessory;
import rodoco.raydit.ui.EditorFrame;
import rodoco.raydit.ui.EditorUiBuilder;
import rodoco.raydit.ui.StatusBar;

public class EditorController {

	private static final int[] TAB_SIZES = { 2, 4, 8 };

	private final EditorModel model;
	private final ActionManager actionManager;
	private final EditorFrame view;
	private final EditorUiBuilder uiBuilder;
	private final DocumentIoService ioService = new DocumentIoService();
	private final Map<Path, Charset> fileCharsets = new HashMap<>();

	public EditorController(EditorModel model, ActionManager actionManager, EditorFrame view,
			EditorUiBuilder uiBuilder) {
		this.model = Objects.requireNonNull(model, "model requis");
		this.actionManager = Objects.requireNonNull(actionManager, "actionManager requis");
		this.view = Objects.requireNonNull(view, "view requis");
		this.uiBuilder = Objects.requireNonNull(uiBuilder, "uiBuilder requis");

		registerActions();
		installChrome();
		bindModelToViewAndActions();
		syncAllFromModel();
		view.refreshStatusBar();
	}

	private void installChrome() {
		view.setJMenuBar(uiBuilder.buildMenuBar());

		StatusBar statusBar = uiBuilder.buildStatusBar();
		statusBar.setOnLanguageSelected(lang -> {
			if (!view.isUpdatingFromModel()) {
				model.setLanguage(lang);
			}
		});
		view.setStatusBar(statusBar);
		view.applyApplicationIcon();
		view.refreshTabActions();
		actionManager.bindShortcuts(view.getRootPane());
	}

	private void registerActions() {
		int menuMask = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();

		// Fichier
		actionManager.registerAction("file.new", "Nouveau", null, "Nouveau document",
				KeyStroke.getKeyStroke(KeyEvent.VK_N, menuMask), e -> newDocument());

		actionManager.registerAction("file.save", "Enregistrer", null, "Enregistrer le document",
				KeyStroke.getKeyStroke(KeyEvent.VK_S, menuMask), e -> saveDocument());

		actionManager.registerAction("file.open", "Ouvrir...", null, "Ouvrir un fichier",
				KeyStroke.getKeyStroke(KeyEvent.VK_O, menuMask), e -> openDocument());

		actionManager.registerAction("file.saveAs", "Enregistrer sous...", null, "Enregistrer sous un nouveau nom",
				KeyStroke.getKeyStroke(KeyEvent.VK_S, menuMask | InputEvent.SHIFT_DOWN_MASK), e -> saveDocumentAs());

		actionManager.registerAction("file.exit", "Quitter", null, "Quitter l'application",
				KeyStroke.getKeyStroke(KeyEvent.VK_Q, menuMask), e -> view.dispose());

		// Édition
		actionManager.registerAction("edit.undo", "Annuler", null, "Annuler la dernière modification",
				KeyStroke.getKeyStroke(KeyEvent.VK_Z, menuMask), e -> view.undo());

		actionManager.registerAction("edit.redo", "Rétablir", null, "Rétablir la modification annulée",
				KeyStroke.getKeyStroke(KeyEvent.VK_Y, menuMask), e -> view.redo());

		actionManager.registerAction("edit.cut", "Couper", null, "Couper la sélection",
				KeyStroke.getKeyStroke(KeyEvent.VK_X, menuMask), e -> view.cut());

		actionManager.registerAction("edit.copy", "Copier", null, "Copier la sélection",
				KeyStroke.getKeyStroke(KeyEvent.VK_C, menuMask), e -> view.copy());

		actionManager.registerAction("edit.paste", "Coller", null, "Coller depuis le presse-papiers",
				KeyStroke.getKeyStroke(KeyEvent.VK_V, menuMask), e -> view.paste());

		actionManager.registerAction("edit.selectAll", "Tout sélectionner", null, "Tout sélectionner",
				KeyStroke.getKeyStroke(KeyEvent.VK_A, menuMask), e -> view.selectAll());

		actionManager.registerAction("edit.format", "Formater le document", null, "Formater le document",
				KeyStroke.getKeyStroke(KeyEvent.VK_L, menuMask | InputEvent.ALT_DOWN_MASK),
				e -> JOptionPane.showMessageDialog(view, "Formatage à implémenter"));

		actionManager.registerAction("edit.settings", "Configuration...", null, "Ouvrir la configuration", null,
				e -> JOptionPane.showMessageDialog(view, "Configuration à implémenter"));

		// Indentation (Tab / Espaces & largeur)
		actionManager.registerToggleAction("indent.tabsEmulated", "Espaces au lieu de tabulations", null,
				"Insérer des espaces avec la touche Tab", null, view.isTabsEmulated(), enabled -> {
					view.setTabsEmulated(enabled);
					syncIndentationActions();
					view.focusActiveEditorLater();
				});

		for (int size : TAB_SIZES) {
			actionManager.registerAction("indent.tabSize." + size, size + " espaces", null,
					"Définir la largeur de tabulation à " + size + " espaces", null, e -> {
						view.setTabSize(size);
						syncIndentationActions();
						view.focusActiveEditorLater();
					});
		}

		// Affichage (toggle)
		actionManager.registerToggleAction("view.folding", "Pliage de code", null,
				"Activer ou désactiver le pliage de code",
				KeyStroke.getKeyStroke(KeyEvent.VK_P, menuMask | InputEvent.ALT_DOWN_MASK),
				model.isCodeFoldingEnabled(), enabled -> model.setCodeFoldingEnabled(enabled));

		actionManager.registerToggleAction("view.wordWrap", "Retour à la ligne", null,
				"Activer ou désactiver le retour à la ligne",
				KeyStroke.getKeyStroke(KeyEvent.VK_W, menuMask | InputEvent.ALT_DOWN_MASK), model.isWordWrapEnabled(),
				enabled -> model.setWordWrapEnabled(enabled));

		actionManager.registerAction("view.language", "Langage", null, "Changer la coloration syntaxique", null, e -> {
			Object source = e.getSource();
			if (source instanceof JComboBox<?>) {
				JComboBox<?> combo = (JComboBox<?>) source;
				Object selected = combo.getSelectedItem();
				if (selected instanceof SyntaxLanguage && !view.isUpdatingFromModel()) {
					model.setLanguage((SyntaxLanguage) selected);
				}
			}
		});

		// POV-Ray
		actionManager.registerAction("povray.render", "Rendu POV-Ray", null, "Lancer le rendu POV-Ray",
				KeyStroke.getKeyStroke(KeyEvent.VK_F9, 0),
				e -> JOptionPane.showMessageDialog(view, "Rendu POV-Ray à implémenter"));

		// Tabs
		actionManager.registerAction("tab.new", "Nouvel onglet", null, "Ouvrir un nouvel onglet",
				KeyStroke.getKeyStroke(KeyEvent.VK_T, menuMask), e -> {
					DocumentTab current = model.getActiveTab();
					if (current != null) {
						view.flushActiveEditorContent(current);
					}
					model.addNewTab();
				});

		actionManager.registerAction("tab.close", "Fermer l'onglet", null, "Fermer l'onglet actif",
				KeyStroke.getKeyStroke(KeyEvent.VK_W, menuMask), e -> model.closeTab(model.getActiveTabIndex()));
	}

	private void bindModelToViewAndActions() {
		model.addListener(m -> syncAllFromModel());
		view.setOnDocumentModified(() -> {
			DocumentTab current = model.getActiveTab();
			if (current != null) {
				view.flushActiveEditorContent(current);
			}
			model.setDirty(true);
		});
		view.setOnTabSelected(index -> {
			DocumentTab current = model.getActiveTab();
			if (current != null) {
				view.flushActiveEditorContent(current);
			}
			model.setActiveTabIndex(index);
		});
		view.setOnTabClosed(this::closeTabWithConfirmation);
	}

	private void syncAllFromModel() {
		view.applyModel(model);
		actionManager.setSelected("view.folding", model.isCodeFoldingEnabled());
		actionManager.setSelected("view.wordWrap", model.isWordWrapEnabled());
		actionManager.setEnabled("file.save", model.isDirty());
		syncIndentationActions();
	}

	private void syncIndentationActions() {
		actionManager.setSelected("indent.tabsEmulated", view.isTabsEmulated());
		int currentTabSize = view.getTabSize();
		for (int size : TAB_SIZES) {
			actionManager.setSelected("indent.tabSize." + size, currentTabSize == size);
		}
	}

	private void newDocument() {
		view.setCode("");
		model.setDocumentTitle("Nouveau document");
		model.setLanguage(SyntaxLanguage.PLAIN_TEXT);
		model.setDirty(false);
	}

	private void openDocument() {
		DocumentTab current = model.getActiveTab();
		if (current != null) {
			view.flushActiveEditorContent(current);
		}

		JFileChooser chooser = new JFileChooser();
		if (current != null && current.getFilePath() != null) {
			chooser.setSelectedFile(current.getFilePath().toFile());
		}

		Charset defaultCharset = (current != null && current.getFilePath() != null)
				? fileCharsets.getOrDefault(current.getFilePath(), Charset.defaultCharset())
				: Charset.defaultCharset();

		Charset selectedCharset = CharsetChooserAccessory.showOpenDialog(view, defaultCharset, chooser);
		if (selectedCharset == null || chooser.getSelectedFile() == null) {
			return;
		}

		Path target = chooser.getSelectedFile().toPath();
		try {
			DocumentIoService.LoadedDocument loaded = ioService.readDocument(target, selectedCharset);
			SyntaxLanguage detected = ioService.detectLanguage(target);

			DocumentTab tab = (current != null && !current.isDirty() && current.getFilePath() == null
					&& view.getCode().isEmpty()) ? current : model.addNewTab();

			tab.setFilePath(target);
			tab.setContent(loaded.content());
			tab.setLanguage(detected);
			tab.setLineEnding(loaded.lineEnding());
			tab.setDirty(false);
			fileCharsets.put(target, selectedCharset);

			view.setCode(loaded.content());
			model.notifyChanged();
		} catch (IOException ex) {
			JOptionPane.showMessageDialog(view, "Impossible d'ouvrir le fichier : " + ex.getMessage(),
					"Erreur d'ouverture", JOptionPane.ERROR_MESSAGE);
		}
	}

	private void saveDocumentAs() {
		DocumentTab current = model.getActiveTab();
		if (current == null) {
			return;
		}
		view.flushActiveEditorContent(current);

		JFileChooser chooser = new JFileChooser();
		if (current.getFilePath() != null) {
			chooser.setSelectedFile(current.getFilePath().toFile());
		} else if (current.getTitle() != null && !current.getTitle().isBlank()) {
			chooser.setSelectedFile(new java.io.File(current.getTitle()));
		}

		Charset defaultCharset = (current.getFilePath() != null)
				? fileCharsets.getOrDefault(current.getFilePath(), Charset.defaultCharset())
				: Charset.defaultCharset();

		Charset selectedCharset = CharsetChooserAccessory.showSaveDialog(view, defaultCharset, chooser);
		if (selectedCharset == null || chooser.getSelectedFile() == null) {
			return;
		}

		writeTabToPath(current, chooser.getSelectedFile().toPath(), selectedCharset);
	}

	private void closeTabWithConfirmation(int index) {
		if (index < 0 || index >= model.getTabs().size()) {
			return;
		}
		DocumentTab tab = model.getTabs().get(index);
		if (tab.isDirty()) {
			if (index == model.getActiveTabIndex()) {
				view.flushActiveEditorContent(tab);
			}
			int choice = JOptionPane.showConfirmDialog(view,
					"Le document « " + tab.getTitle() + " » a été modifié. Enregistrer avant de fermer ?",
					"Modifications non enregistrées", JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
			if (choice == JOptionPane.CANCEL_OPTION || choice == JOptionPane.CLOSED_OPTION) {
				return;
			}
			if (choice == JOptionPane.YES_OPTION) {
				if (tab.getFilePath() == null) {
					JFileChooser chooser = new JFileChooser();
					chooser.setSelectedFile(new java.io.File(tab.getTitle()));
					Charset selectedCharset = CharsetChooserAccessory.showSaveDialog(view, Charset.defaultCharset(),
							chooser);
					if (selectedCharset == null || chooser.getSelectedFile() == null) {
						return;
					}
					writeTabToPath(tab, chooser.getSelectedFile().toPath(), selectedCharset);
				} else {
					Charset charset = fileCharsets.getOrDefault(tab.getFilePath(), Charset.defaultCharset());
					writeTabToPath(tab, tab.getFilePath(), charset);
				}
				if (tab.isDirty()) {
					return;
				}
			}
		}
		if (tab.getFilePath() != null) {
			fileCharsets.remove(tab.getFilePath());
		}
		model.closeTab(index);
	}

	private void saveDocument() {
		DocumentTab current = model.getActiveTab();
		if (current == null) {
			return;
		}
		view.flushActiveEditorContent(current);

		if (current.getFilePath() == null) {
			saveDocumentAs();
			return;
		}

		Charset charset = fileCharsets.getOrDefault(current.getFilePath(), Charset.defaultCharset());
		writeTabToPath(current, current.getFilePath(), charset);
	}

	private void writeTabToPath(DocumentTab tab, Path target, Charset targetCharset) {
		Charset effectiveCharset = (targetCharset != null) ? targetCharset : Charset.defaultCharset();
		String content = (tab.getContent() != null) ? tab.getContent() : "";
		LineEnding ending = tab.getLineEnding();

		try {
			ioService.writeFile(target, content, effectiveCharset, ending);
			applySavedState(tab, target, effectiveCharset);
		} catch (CharacterCodingException ex) {
			int choice = JOptionPane.showConfirmDialog(view, ex.getMessage() + "\nEnregistrer quand même en UTF-8 ?",
					"Encodage incompatible", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
			if (choice == JOptionPane.YES_OPTION) {
				try {
					ioService.writeFile(target, content, StandardCharsets.UTF_8, ending);
					applySavedState(tab, target, StandardCharsets.UTF_8);
				} catch (IOException innerEx) {
					JOptionPane.showMessageDialog(view, "Erreur d'enregistrement : " + innerEx.getMessage(), "Erreur",
							JOptionPane.ERROR_MESSAGE);
				}
			}
		} catch (IOException ex) {
			JOptionPane.showMessageDialog(view, "Erreur d'enregistrement : " + ex.getMessage(), "Erreur",
					JOptionPane.ERROR_MESSAGE);
		}
	}

	private void applySavedState(DocumentTab tab, Path target, Charset usedCharset) {
		if (tab.getFilePath() != null && !tab.getFilePath().equals(target)) {
			fileCharsets.remove(tab.getFilePath());
		}
		fileCharsets.put(target, usedCharset);
		tab.setLanguage(ioService.detectLanguage(target));
		tab.setFilePath(target);
		tab.setDirty(false);
		if (tab == model.getActiveTab()) {
			model.setDocumentTitle(tab.getTitle());
			model.setDirty(false);
		}
		model.notifyChanged();
	}
}