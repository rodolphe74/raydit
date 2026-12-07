package rodoco.raydit.ui;

import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Objects;

import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JTabbedPane;

import rodoco.raydit.controller.ActionManager;

public class EditorUiBuilder {

	private final ActionManager actionManager;

	public EditorUiBuilder(ActionManager actionManager) {
		this.actionManager = Objects.requireNonNull(actionManager, "actionManager requis");
	}

	public JMenuBar buildMenuBar() {
		JMenuBar menuBar = new JMenuBar();
		menuBar.add(buildFileMenu());
		menuBar.add(buildEditMenu());
		menuBar.add(buildViewMenu());
		menuBar.add(buildPovRayMenu());
		return menuBar;
	}

	public StatusBar buildStatusBar() {
		StatusBar statusBar = new StatusBar();
		if (actionManager.hasAction("view.language")) {
			Action action = actionManager.getAction("view.language");
			statusBar.setOnLanguageSelected(lang -> {
				ActionEvent actionEvent = new ActionEvent(statusBar, ActionEvent.ACTION_PERFORMED, lang.name());
				action.actionPerformed(actionEvent);
			});
		}
		return statusBar;
	}

	/**
	 * Construit le menu « Fichier » avec les actions de création, d'ouverture,
	 * d'enregistrement et de fermeture de l'application.
	 *
	 * @return le {@link JMenu} Fichier configuré
	 */
	public JMenu buildFileMenu() {
		JMenu menu = new JMenu("Fichier");
		addIfPresent(menu, "file.new");
		addIfPresent(menu, "file.open");
		addSeparatorIfNeeded(menu);
		addIfPresent(menu, "file.save");
		addIfPresent(menu, "file.saveAs");
		addSeparatorIfNeeded(menu);
		addIfPresent(menu, "file.exit");
		return menu;
	}

	public JMenu buildEditMenu() {
		JMenu menu = new JMenu("Édition");
		addIfPresent(menu, "edit.undo");
		addIfPresent(menu, "edit.redo");
		addSeparatorIfNeeded(menu);
		addIfPresent(menu, "edit.cut");
		addIfPresent(menu, "edit.copy");
		addIfPresent(menu, "edit.paste");
		addSeparatorIfNeeded(menu);
		addIfPresent(menu, "edit.selectAll");
		addSeparatorIfNeeded(menu);
		addIfPresent(menu, "edit.format");
		addSeparatorIfNeeded(menu);
		addIfPresent(menu, "edit.settings");
		return menu;
	}

	public JMenu buildViewMenu() {
		JMenu menu = new JMenu("Affichage");
		addToggleIfPresent(menu, "view.folding");
		addToggleIfPresent(menu, "view.wordWrap");
		return menu;
	}

	public JMenu buildPovRayMenu() {
		JMenu menu = new JMenu("POV-Ray");
		addIfPresent(menu, "povray.render");
		return menu;
	}

	public JTabbedPane createTabbedPane() {
		JTabbedPane tabbedPane = new JTabbedPane(JTabbedPane.TOP);
		tabbedPane.setTabLayoutPolicy(JTabbedPane.SCROLL_TAB_LAYOUT);
		return tabbedPane;
	}

	public JButton createAddTabButton() {
		JButton addTabButton = new JButton("+");
		addTabButton.setToolTipText("Nouvel onglet");
		addTabButton.setFocusable(false);
		addTabButton.setMargin(new Insets(1, 7, 1, 7));
		bindAddTabAction(addTabButton);
		return addTabButton;
	}

	public void bindAddTabAction(JButton addTabButton) {
		if (addTabButton == null) {
			return;
		}
		for (ActionListener listener : addTabButton.getActionListeners()) {
			addTabButton.removeActionListener(listener);
		}
		if (actionManager.hasAction("tab.new")) {
			Action action = actionManager.getAction("tab.new");
			Object shortDesc = action.getValue(Action.SHORT_DESCRIPTION);
			if (shortDesc instanceof String desc && !desc.isBlank()) {
				addTabButton.setToolTipText(desc);
			}
			addTabButton.addActionListener(e -> action.actionPerformed(e));
		}
	}

	public JComponent buildTabsContainer(JTabbedPane tabbedPane, JButton addTabButton) {
		if (addTabButton != null) {
			tabbedPane.putClientProperty("JTabbedPane.trailingComponent", addTabButton);
		}
		return tabbedPane;
	}

	public JPanel createTabHeaderComponent(String title, boolean dirty, Runnable onClose) {
		JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
		panel.setOpaque(false);

		String display = dirty ? "*" + title : title;
		JLabel titleLabel = new JLabel(display);
		titleLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 4));

		JButton closeButton = new JButton("×");
		closeButton.setMargin(new Insets(0, 3, 0, 3));
		closeButton.setPreferredSize(new Dimension(18, 18));
		closeButton.setBorderPainted(false);
		closeButton.setContentAreaFilled(false);
		closeButton.setFocusable(false);
		closeButton.setToolTipText("Fermer l'onglet");
		if (onClose != null) {
			closeButton.addActionListener(e -> onClose.run());
		}

		panel.add(titleLabel);
		panel.add(closeButton);
		return panel;
	}

	private void addIfPresent(JMenu menu, String actionId) {
		if (actionManager.hasAction(actionId)) {
			menu.add(actionManager.createMenuItem(actionId));
		}
	}

	private void addToggleIfPresent(JMenu menu, String actionId) {
		if (actionManager.hasAction(actionId)) {
			menu.add(actionManager.createCheckBoxMenuItem(actionId));
		}
	}

	private void addSeparatorIfNeeded(JMenu menu) {
		int count = menu.getMenuComponentCount();
		if (count > 0 && !(menu.getMenuComponent(count - 1) instanceof JPopupMenu.Separator)) {
			menu.addSeparator();
		}
	}
}