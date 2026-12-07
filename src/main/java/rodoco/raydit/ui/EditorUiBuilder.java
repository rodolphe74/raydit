package rodoco.raydit.ui;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.KeyboardFocusManager;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.Objects;

import javax.imageio.ImageIO;
import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;

import rodoco.raydit.controller.ActionManager;

public class EditorUiBuilder {

	private static final int DEFAULT_TAB_SIZE = 4;
	private final ActionManager actionManager;
	private static final String DEFAULT_ICON_RESOURCE = "/images/typewriter_round.png";
	private static final int[] TAB_SIZES = { 2, 4, 8 };

	public EditorUiBuilder(ActionManager actionManager) {
		this.actionManager = Objects.requireNonNull(actionManager, "actionManager requis");
	}

	public Image loadApplicationIcon() {
		URL url = EditorFrame.class.getResource(DEFAULT_ICON_RESOURCE);
		if (url != null) {
			return new ImageIcon(url).getImage();
		}

		try (InputStream in = EditorFrame.class.getResourceAsStream(DEFAULT_ICON_RESOURCE)) {
			if (in != null) {
				return ImageIO.read(in);
			}
		} catch (IOException ignored) {
			// Icône optionnelle : ne bloque pas l'ouverture de l'éditeur
		}
		return null;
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
		menu.add(buildIndentationMenu());
		addSeparatorIfNeeded(menu);
		addIfPresent(menu, "edit.settings");
		return menu;
	}

	public JMenu buildIndentationMenu() {
		JMenu menu = new JMenu("Indentation");

		JCheckBoxMenuItem spacesItem = new JCheckBoxMenuItem("Espaces au lieu de tabulations");
		spacesItem.setSelected(false);
		ButtonGroup sizeGroup = new ButtonGroup();
		JRadioButtonMenuItem[] sizeItems = new JRadioButtonMenuItem[TAB_SIZES.length];

		if (actionManager.hasAction("indent.tabsEmulated")) {
			spacesItem.setAction(actionManager.getAction("indent.tabsEmulated"));
			if (spacesItem.getText() == null || spacesItem.getText().isBlank()) {
				spacesItem.setText("Espaces au lieu de tabulations");
			}
			spacesItem.setSelected(false);
		} else {
			spacesItem.addActionListener(e -> {
				RSyntaxTextArea area = findFocusedTextArea();
				if (area != null) {
					area.setTabsEmulated(spacesItem.isSelected());
				}
			});
		}
		menu.add(spacesItem);
		menu.addSeparator();

		for (int i = 0; i < TAB_SIZES.length; i++) {
			int size = TAB_SIZES[i];
			String actionId = "indent.tabSize." + size;
			JRadioButtonMenuItem item = new JRadioButtonMenuItem(size + " espaces");
			if (actionManager.hasAction(actionId)) {
				item.setAction(actionManager.getAction(actionId));
				if (item.getText() == null || item.getText().isBlank()) {
					item.setText(size + " espaces");
				}
			} else {
				item.addActionListener(e -> {
					RSyntaxTextArea area = findFocusedTextArea();
					if (area != null) {
						area.setTabSize(size);
					}
				});
			}
			if (size == DEFAULT_TAB_SIZE) {
				item.setSelected(true);
			}
			sizeGroup.add(item);
			sizeItems[i] = item;
			menu.add(item);
		}

		menu.addMenuListener(new javax.swing.event.MenuListener() {
			@Override
			public void menuSelected(javax.swing.event.MenuEvent e) {
				RSyntaxTextArea area = findFocusedTextArea();
				if (area != null) {
					spacesItem.setSelected(area.getTabsEmulated());
					int currentSize = area.getTabSize();
					for (int i = 0; i < TAB_SIZES.length; i++) {
						if (TAB_SIZES[i] == currentSize) {
							sizeItems[i].setSelected(true);
						}
					}
				}
			}

			@Override
			public void menuDeselected(javax.swing.event.MenuEvent e) {
			}

			@Override
			public void menuCanceled(javax.swing.event.MenuEvent e) {
			}
		});

		return menu;
	}

	private RSyntaxTextArea findFocusedTextArea() {
		Component focusOwner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
		if (focusOwner instanceof RSyntaxTextArea area) {
			return area;
		}
		if (focusOwner != null) {
			return (RSyntaxTextArea) SwingUtilities.getAncestorOfClass(RSyntaxTextArea.class, focusOwner);
		}
		return null;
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