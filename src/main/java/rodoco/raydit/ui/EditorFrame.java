package rodoco.raydit.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Image;
import java.awt.Taskbar;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.IntConsumer;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.event.CaretEvent;
import javax.swing.event.CaretListener;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.Theme;
import org.fife.ui.rtextarea.RTextScrollPane;

import rodoco.raydit.controller.ActionManager;
import rodoco.raydit.main.Raydit;
import rodoco.raydit.model.DocumentTab;
import rodoco.raydit.model.EditorModel;
import rodoco.raydit.model.LineEnding;
import rodoco.raydit.model.SyntaxLanguage;

public class EditorFrame extends JFrame {

	private static final long serialVersionUID = 5338948734963459563L;
	private static final int DEFAULT_TAB_SIZE = 4;

	private static final class EditorPaneEntry {
		final RSyntaxTextArea textArea;
		final RTextScrollPane scrollPane;
		final DocumentListener documentListener;
		final CaretListener caretListener;

		EditorPaneEntry(RSyntaxTextArea textArea, RTextScrollPane scrollPane, DocumentListener documentListener,
				CaretListener caretListener) {
			this.textArea = textArea;
			
			textArea.setWhitespaceVisible(true);
			textArea.setEOLMarkersVisible(true);
			
			this.scrollPane = scrollPane;
			this.documentListener = documentListener;
			this.caretListener = caretListener;
		}
	}

	private final EditorUiBuilder uiBuilder;
	private final JTabbedPane tabbedPane;
	private final JButton addTabButton;
	private final Map<DocumentTab, EditorPaneEntry> tabEditors = new IdentityHashMap<>();

	private StatusBar statusBar;
	private LineEnding activeLineEnding = LineEnding.LF;
	private boolean tabsEmulated = false;
	private int tabSize = DEFAULT_TAB_SIZE;
	private boolean updatingFromModel;
	private boolean syncingTabs;
	private boolean updatingTextProgrammatically;

	private Runnable onDocumentModified;
	private IntConsumer onTabSelected;
	private IntConsumer onTabClosed;

	public EditorFrame() {
		this(new ActionManager());
	}

	public EditorFrame(ActionManager actionManager) {
		this(actionManager, new EditorUiBuilder(Objects.requireNonNull(actionManager, "actionManager requis")));
	}

	public EditorFrame(ActionManager actionManager, EditorUiBuilder uiBuilder) {
		this.uiBuilder = Objects.requireNonNull(uiBuilder, "uiBuilder requis");

		setTitle("Raydit — Nouveau document 1");
		setDefaultCloseOperation(EXIT_ON_CLOSE);

		tabbedPane = uiBuilder.createTabbedPane();
		tabbedPane.addChangeListener(e -> {
			if (!syncingTabs && onTabSelected != null) {
				int selected = tabbedPane.getSelectedIndex();
				if (selected >= 0) {
					onTabSelected.accept(selected);
					focusActiveEditorLater();
				}
			}
		});

		addTabButton = uiBuilder.createAddTabButton();

		JPanel contentPane = new JPanel(new BorderLayout());
		contentPane.add(uiBuilder.buildTabsContainer(tabbedPane, addTabButton), BorderLayout.CENTER);
		setContentPane(contentPane);

		setMinimumSize(new Dimension(600, 400));
		setSize(1000, 700);
		setLocationRelativeTo(null);
	}

	public boolean isTabsEmulated() {
		return tabsEmulated;
	}

	public void setTabsEmulated(boolean tabsEmulated) {
		this.tabsEmulated = tabsEmulated;
		for (EditorPaneEntry entry : tabEditors.values()) {
			if (entry.textArea.getTabsEmulated() != tabsEmulated) {
				entry.textArea.setTabsEmulated(tabsEmulated);
			}
		}
	}

	public int getTabSize() {
		return tabSize;
	}

	public void setTabSize(int tabSize) {
		if (tabSize <= 0) {
			return;
		}
		this.tabSize = tabSize;
		for (EditorPaneEntry entry : tabEditors.values()) {
			if (entry.textArea.getTabSize() != tabSize) {
				entry.textArea.setTabSize(tabSize);
			}
		}
	}

	private void applyTabSettings(RSyntaxTextArea area) {
		area.setTabsEmulated(tabsEmulated);
		area.setTabSize(tabSize);
	}

	public void focusActiveEditor() {
		RSyntaxTextArea area = getActiveTextArea();
		if (area != null && area.isShowing()) {
			area.requestFocusInWindow();
		}
	}

	public void focusActiveEditorLater() {
		SwingUtilities.invokeLater(this::focusActiveEditor);
	}

	public void flushActiveEditorContent(DocumentTab activeTab) {
		if (activeTab == null) {
			return;
		}
		EditorPaneEntry entry = tabEditors.get(activeTab);
		if (entry != null) {
			activeTab.setContent(entry.textArea.getText());
		}
	}

	public void refreshTabActions() {
		uiBuilder.bindAddTabAction(addTabButton);
	}

	public void setOnDocumentModified(Runnable onDocumentModified) {
		this.onDocumentModified = onDocumentModified;
	}

	public void setOnTabSelected(IntConsumer onTabSelected) {
		this.onTabSelected = onTabSelected;
	}

	public void setOnTabClosed(IntConsumer onTabClosed) {
		this.onTabClosed = onTabClosed;
	}

	private void notifyModified() {
		if (!updatingTextProgrammatically && onDocumentModified != null) {
			onDocumentModified.run();
		}
	}

	public void applyModel(EditorModel model) {
		if (model == null) {
			return;
		}

		syncTabsWithModel(model);

		for (EditorPaneEntry entry : tabEditors.values()) {
			applyTabSettings(entry.textArea);
		}

		String prefix = model.isDirty() ? "*" : "";
		setTitle("Raydit — " + prefix + model.getDocumentTitle());

		EditorPaneEntry activeEntry = getActiveEntry(model);
		if (activeEntry == null) {
			return;
		}

		RSyntaxTextArea activeArea = activeEntry.textArea;
		RTextScrollPane activeScroll = activeEntry.scrollPane;

		activeArea.setCodeFoldingEnabled(model.isCodeFoldingEnabled());
		activeScroll.setFoldIndicatorEnabled(model.isCodeFoldingEnabled());
		activeArea.setLineWrap(model.isWordWrapEnabled());

		SyntaxLanguage lang = model.getLanguage();
		LineEnding ending = model.getLineEnding();
		this.activeLineEnding = (ending != null) ? ending : LineEnding.LF;

		if (lang != null) {
			String targetStyle = lang.getSyntaxStyle();
			if (!Objects.equals(activeArea.getSyntaxEditingStyle(), targetStyle)) {
				activeArea.setSyntaxEditingStyle(targetStyle);
			}
		}

		if (statusBar != null) {
			updatingFromModel = true;
			try {
				if (lang != null) {
					statusBar.setLanguage(lang);
				}
				statusBar.setEolStyle(this.activeLineEnding.label());
				statusBar.setCharset(Charset.defaultCharset());
			} finally {
				updatingFromModel = false;
			}
		}

		refreshStatusBar();
		focusActiveEditorLater();
	}

	private void syncTabsWithModel(EditorModel model) {
		List<DocumentTab> modelTabs = model.getTabs();

		syncingTabs = true;
		try {
			List<DocumentTab> removedTabs = new ArrayList<>();
			for (DocumentTab existingTab : tabEditors.keySet()) {
				if (!modelTabs.contains(existingTab)) {
					removedTabs.add(existingTab);
				}
			}
			for (DocumentTab removed : removedTabs) {
				EditorPaneEntry entry = tabEditors.remove(removed);
				if (entry != null) {
					entry.textArea.getDocument().removeDocumentListener(entry.documentListener);
					entry.textArea.removeCaretListener(entry.caretListener);
					int idx = tabbedPane.indexOfComponent(entry.scrollPane);
					if (idx >= 0) {
						tabbedPane.removeTabAt(idx);
					}
				}
			}

			for (int i = 0; i < modelTabs.size(); i++) {
				DocumentTab tab = modelTabs.get(i);
				EditorPaneEntry entry = tabEditors.computeIfAbsent(tab, this::createEditorPaneEntry);

				int existingIndex = tabbedPane.indexOfComponent(entry.scrollPane);
				if (existingIndex == -1) {
					tabbedPane.addTab(tab.getTitle(), entry.scrollPane);
					existingIndex = tabbedPane.indexOfComponent(entry.scrollPane);
				} else if (existingIndex != i) {
					tabbedPane.removeTabAt(existingIndex);
					tabbedPane.insertTab(tab.getTitle(), null, entry.scrollPane, null, i);
					existingIndex = i;
				} else {
					tabbedPane.setTitleAt(existingIndex, tab.getTitle());
				}

				tabbedPane.setTabComponentAt(existingIndex,
						uiBuilder.createTabHeaderComponent(tab.getTitle(), tab.isDirty(), () -> {
							int currentIdx = tabbedPane.indexOfComponent(entry.scrollPane);
							if (currentIdx >= 0 && onTabClosed != null) {
								onTabClosed.accept(currentIdx);
							}
						}));
			}

			int activeIndex = model.getActiveTabIndex();
			if (activeIndex >= 0 && activeIndex < tabbedPane.getTabCount()
					&& tabbedPane.getSelectedIndex() != activeIndex) {
				tabbedPane.setSelectedIndex(activeIndex);
			}

			DocumentTab activeTab = model.getActiveTab();
			if (activeTab != null) {
				EditorPaneEntry activeEntry = tabEditors.get(activeTab);
				if (activeEntry != null) {
					SyntaxLanguage lang = activeTab.getLanguage();
					if (lang != null) {
						String targetStyle = lang.getSyntaxStyle();
						if (!Objects.equals(activeEntry.textArea.getSyntaxEditingStyle(), targetStyle)) {
							activeEntry.textArea.setSyntaxEditingStyle(targetStyle);
						}
					}

					String targetContent = activeTab.getContent() != null ? activeTab.getContent() : "";
					if (!activeEntry.textArea.getText().equals(targetContent)) {
						int caretPos = Math.min(activeEntry.textArea.getCaretPosition(), targetContent.length());
						boolean wasEmptyBeforeLoad = activeEntry.textArea.getText().isEmpty() && !activeTab.isDirty();
						setTextProgrammatically(activeEntry.textArea, targetContent);
						activeEntry.textArea.setCaretPosition(caretPos);
						if (wasEmptyBeforeLoad) {
							activeEntry.textArea.discardAllEdits();
						}
					}
				}
			}
		} finally {
			syncingTabs = false;
		}
	}

	private EditorPaneEntry createEditorPaneEntry(DocumentTab tab) {
		RSyntaxTextArea area = new RSyntaxTextArea(24, 80);
		area.setCodeFoldingEnabled(true);
		area.setAntiAliasingEnabled(true);
		area.setSyntaxEditingStyle(tab.getLanguage().getSyntaxStyle());

		try (InputStream in = Raydit.class.getResourceAsStream("/org/fife/ui/rsyntaxtextarea/themes/monokai.xml")) {
			if (in != null) {
				Theme theme = Theme.load(in);
				theme.apply(area);
			}
		} catch (IOException e) {
			e.printStackTrace();
		}

		applyTabSettings(area);

		RTextScrollPane scroll = new RTextScrollPane(area);
		scroll.setFoldIndicatorEnabled(true);

		DocumentListener docListener = new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				notifyModified();
				refreshStatusBarForEditor(area);
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				notifyModified();
				refreshStatusBarForEditor(area);
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				notifyModified();
				refreshStatusBarForEditor(area);
			}
		};
		area.getDocument().addDocumentListener(docListener);

		CaretListener caretListener = new CaretListener() {
			@Override
			public void caretUpdate(CaretEvent e) {
				refreshStatusBarForEditor(area);
			}
		};
		area.addCaretListener(caretListener);

		return new EditorPaneEntry(area, scroll, docListener, caretListener);
	}

	private EditorPaneEntry getActiveEntry(EditorModel model) {
		DocumentTab activeTab = model.getActiveTab();
		if (activeTab != null && tabEditors.containsKey(activeTab)) {
			return tabEditors.get(activeTab);
		}
		int idx = tabbedPane.getSelectedIndex();
		if (idx >= 0 && idx < tabbedPane.getTabCount()) {
			Component comp = tabbedPane.getComponentAt(idx);
			for (EditorPaneEntry entry : tabEditors.values()) {
				if (entry.scrollPane == comp) {
					return entry;
				}
			}
		}
		return null;
	}

	private RSyntaxTextArea getActiveTextArea() {
		int idx = tabbedPane.getSelectedIndex();
		if (idx >= 0 && idx < tabbedPane.getTabCount()) {
			Component comp = tabbedPane.getComponentAt(idx);
			for (EditorPaneEntry entry : tabEditors.values()) {
				if (entry.scrollPane == comp) {
					return entry.textArea;
				}
			}
		}
		return null;
	}

	private void setTextProgrammatically(RSyntaxTextArea area, String text) {
		updatingTextProgrammatically = true;
		try {
			area.setText(text != null ? text : "");
		} finally {
			updatingTextProgrammatically = false;
		}
	}

	public String getCode() {
		RSyntaxTextArea area = getActiveTextArea();
		return area != null ? area.getText() : "";
	}

	public void setCode(String code) {
		RSyntaxTextArea area = getActiveTextArea();
		if (area != null) {
			setTextProgrammatically(area, code);
		}
	}

	public void undo() {
		RSyntaxTextArea area = getActiveTextArea();
		if (area != null && area.canUndo()) {
			area.undoLastAction();
		}
	}

	public void redo() {
		RSyntaxTextArea area = getActiveTextArea();
		if (area != null && area.canRedo()) {
			area.redoLastAction();
		}
	}

	public void cut() {
		RSyntaxTextArea area = getActiveTextArea();
		if (area != null) {
			area.cut();
		}
	}

	public void copy() {
		RSyntaxTextArea area = getActiveTextArea();
		if (area != null) {
			area.copy();
		}
	}

	public void paste() {
		RSyntaxTextArea area = getActiveTextArea();
		if (area != null) {
			area.paste();
		}
	}

	public void selectAll() {
		RSyntaxTextArea area = getActiveTextArea();
		if (area != null) {
			area.selectAll();
		}
	}

	public boolean isUpdatingFromModel() {
		return updatingFromModel;
	}

	public StatusBar getStatusBar() {
		return statusBar;
	}

	public void setStatusBar(StatusBar statusBar) {
		if (this.statusBar != null) {
			getContentPane().remove(this.statusBar);
		}
		this.statusBar = statusBar;
		if (this.statusBar != null) {
			getContentPane().add(this.statusBar, BorderLayout.SOUTH);
		}
		revalidate();
		repaint();
	}

	/**
	 * Rafraîchit statistiques, position du curseur, fin de ligne et mode INS/OVR si
	 * l'éditeur passé en paramètre est bien l'éditeur actif.
	 */
	private void refreshStatusBarForEditor(RSyntaxTextArea editor) {
		if (statusBar == null || editor == null || editor != getActiveTextArea()) {
			return;
		}

		int length = editor.getDocument().getLength();
		int lines = Math.max(1, editor.getLineCount());
		statusBar.setDocumentStats(length, lines);

		int caretPos = editor.getCaretPosition();
		int line = editor.getCaretLineNumber() + 1;
		int col = 1;
		try {
			int lineStartOffset = editor.getLineStartOffset(editor.getCaretLineNumber());
			col = Math.max(1, caretPos - lineStartOffset + 1);
		} catch (Exception ignored) {
			col = 1;
		}
		statusBar.setCaretPosition(line, col, caretPos + 1);
		statusBar.setEolStyle(activeLineEnding.label());

		boolean overwrite = false;
		try {
			var method = editor.getClass().getMethod("getOverwriteEnabled");
			Object val = method.invoke(editor);
			if (val instanceof Boolean b) {
				overwrite = b;
			}
		} catch (Exception ignored) {
			overwrite = false;
		}
		statusBar.setOverwriteMode(overwrite);
	}

	/**
	 * Force la mise à jour complète de la barre d'état à partir de l'éditeur actif.
	 */
	public void refreshStatusBar() {
		refreshStatusBarForEditor(getActiveTextArea());
	}

	public void applyApplicationIcon() {

		Image icon = uiBuilder.loadApplicationIcon();
		if (icon == null) {
			return;
		}

		setIconImage(icon);

		if (Taskbar.isTaskbarSupported()) {
			Taskbar taskbar = Taskbar.getTaskbar();
			if (taskbar.isSupported(Taskbar.Feature.ICON_IMAGE)) {
				try {
					taskbar.setIconImage(icon);
				} catch (SecurityException | UnsupportedOperationException ignored) {
					// Repli silencieux si le système hôte refuse l'icône
				}
			}
		}
	}

}