package rodoco.raydit.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Image;
import java.awt.Taskbar;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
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
import rodoco.raydit.model.EditorPreferences;
import rodoco.raydit.model.LineEnding;
import rodoco.raydit.model.SyntaxLanguage;

public class EditorFrame extends JFrame {

	private static final long serialVersionUID = 5338948734963459563L;

	private static final class EditorPaneEntry {
		final RSyntaxTextArea textArea;
		final RTextScrollPane scrollPane;
		final DocumentListener documentListener;
		final CaretListener caretListener;

		EditorPaneEntry(RSyntaxTextArea textArea, RTextScrollPane scrollPane, DocumentListener documentListener,
				CaretListener caretListener) {
			this.textArea = textArea;
			this.textArea.setWhitespaceVisible(true);
			this.textArea.setEOLMarkersVisible(true);
			this.scrollPane = scrollPane;
			this.documentListener = documentListener;
			this.caretListener = caretListener;
		}
	}

	private final EditorUiBuilder uiBuilder;
	private final EditorPreferences preferences;
	private final JTabbedPane tabbedPane;
	private final JButton addTabButton;
	private final List<DocumentTab> tabs = new ArrayList<>();
	private final Map<DocumentTab, EditorPaneEntry> tabEditors = new IdentityHashMap<>();

	private StatusBar statusBar;
	private int nextUntitledNumber = 1;
	private boolean updatingProgrammatically;
	private boolean syncingSelection;

	private Runnable onDocumentModified;
	private Runnable onPreferencesChanged;
	private IntConsumer onTabSelected;
	private IntConsumer onTabClosed;

	public EditorFrame() {
		this(new ActionManager(), new EditorPreferences());
	}

	public EditorFrame(ActionManager actionManager) {
		this(actionManager, new EditorUiBuilder(Objects.requireNonNull(actionManager, "actionManager requis")),
				new EditorPreferences());
	}

	public EditorFrame(ActionManager actionManager, EditorPreferences preferences) {
		this(actionManager, new EditorUiBuilder(Objects.requireNonNull(actionManager, "actionManager requis")),
				preferences);
	}

	public EditorFrame(ActionManager actionManager, EditorUiBuilder uiBuilder, EditorPreferences preferences) {
		this.uiBuilder = Objects.requireNonNull(uiBuilder, "uiBuilder requis");
		this.preferences = (preferences != null) ? preferences : new EditorPreferences();

		setTitle("Raydit");
		setDefaultCloseOperation(EXIT_ON_CLOSE);

		tabbedPane = uiBuilder.createTabbedPane();
		tabbedPane.addChangeListener(e -> {
			if (!syncingSelection) {
				int selected = tabbedPane.getSelectedIndex();
				refreshWindowTitle();
				refreshStatusBar();
				if (selected >= 0 && onTabSelected != null) {
					onTabSelected.accept(selected);
				}
				focusActiveEditorLater();
			}
		});

		addTabButton = uiBuilder.createAddTabButton();

		JPanel contentPane = new JPanel(new BorderLayout());
		contentPane.add(uiBuilder.buildTabsContainer(tabbedPane, addTabButton), BorderLayout.CENTER);
		setContentPane(contentPane);

		setMinimumSize(new Dimension(600, 400));
		setSize(this.preferences.getWindowWidth(), this.preferences.getWindowHeight());
		setSize(this.preferences.getWindowWidth(), this.preferences.getWindowHeight());
		applySavedWindowLocation();

		addNewTab();
	}

	public EditorPreferences getPreferences() {
		preferences.setWindowWidth(getWidth());
		preferences.setWindowHeight(getHeight());
		if (isShowing()) {
			preferences.setWindowX(getX());
			preferences.setWindowY(getY());
		}
		return preferences;
	}

	public void setOnPreferencesChanged(Runnable onPreferencesChanged) {
		this.onPreferencesChanged = onPreferencesChanged;
	}

	private void notifyPreferencesChanged() {
		if (onPreferencesChanged != null) {
			onPreferencesChanged.run();
		}
	}

	public String nextUntitledTitle() {
		return "Nouveau document " + (nextUntitledNumber++);
	}

	public List<DocumentTab> getTabs() {
		return Collections.unmodifiableList(tabs);
	}

	public int getTabCount() {
		return tabs.size();
	}

	public int getActiveTabIndex() {
		return tabbedPane.getSelectedIndex();
	}

	public DocumentTab getTabAt(int index) {
		if (index < 0 || index >= tabs.size()) {
			return null;
		}
		return tabs.get(index);
	}

	public DocumentTab getActiveTab() {
		return getTabAt(getActiveTabIndex());
	}

	public DocumentTab addNewTab() {
		DocumentTab tab = new DocumentTab(nextUntitledTitle());
		return insertTab(tabs.size(), tab, true);
	}

	public DocumentTab insertTab(int index, DocumentTab tab, boolean select) {
		int targetIndex = Math.max(0, Math.min(index, tabs.size()));
		tabs.add(targetIndex, tab);

		EditorPaneEntry entry = createEditorPaneEntry(tab);
		tabEditors.put(tab, entry);

		syncingSelection = true;
		try {
			tabbedPane.insertTab(tab.getTitle(), null, entry.scrollPane, null, targetIndex);
			updateTabHeaderAt(targetIndex, tab);
			if (select) {
				tabbedPane.setSelectedIndex(targetIndex);
			}
		} finally {
			syncingSelection = false;
		}

		if (!tab.getContent().isEmpty()) {
			setTextProgrammatically(entry.textArea, tab.getContent());
			entry.textArea.discardAllEdits();
		}

		refreshWindowTitle();
		refreshStatusBar();
		focusActiveEditorLater();
		return tab;
	}

	public void removeTabAt(int index) {
		if (index < 0 || index >= tabs.size()) {
			return;
		}
		DocumentTab removed = tabs.remove(index);
		EditorPaneEntry entry = tabEditors.remove(removed);
		if (entry != null) {
			entry.textArea.getDocument().removeDocumentListener(entry.documentListener);
			entry.textArea.removeCaretListener(entry.caretListener);
		}

		syncingSelection = true;
		try {
			tabbedPane.removeTabAt(index);
			if (tabs.isEmpty()) {
				nextUntitledNumber = 1;
				DocumentTab fresh = new DocumentTab(nextUntitledTitle());
				tabs.add(fresh);
				EditorPaneEntry freshEntry = createEditorPaneEntry(fresh);
				tabEditors.put(fresh, freshEntry);
				tabbedPane.insertTab(fresh.getTitle(), null, freshEntry.scrollPane, null, 0);
				updateTabHeaderAt(0, fresh);
				tabbedPane.setSelectedIndex(0);
			} else {
				int nextIndex = Math.min(index, tabs.size() - 1);
				tabbedPane.setSelectedIndex(nextIndex);
			}
		} finally {
			syncingSelection = false;
		}

		refreshWindowTitle();
		refreshStatusBar();
		focusActiveEditorLater();
	}

	public void loadDocumentIntoTab(DocumentTab tab, Path filePath, String content, SyntaxLanguage language,
			LineEnding lineEnding, boolean dirty) {
		if (tab == null) {
			return;
		}
		EditorPaneEntry entry = tabEditors.get(tab);
		if (entry == null) {
			return;
		}

		tab.setFilePath(filePath);
		tab.setContent(content);
		tab.setLanguage(language);
		tab.setLineEnding(lineEnding);
		tab.setDirty(dirty);

		updatingProgrammatically = true;
		try {
			if (language != null
					&& !Objects.equals(entry.textArea.getSyntaxEditingStyle(), language.getSyntaxStyle())) {
				entry.textArea.setSyntaxEditingStyle(language.getSyntaxStyle());
			}
			entry.textArea.setText(tab.getContent());
			entry.textArea.setCaretPosition(0);
			entry.textArea.discardAllEdits();
		} finally {
			updatingProgrammatically = false;
		}

		int idx = tabs.indexOf(tab);
		if (idx >= 0) {
			syncingSelection = true;
			try {
				tabbedPane.setTitleAt(idx, tab.getTitle());
				updateTabHeaderAt(idx, tab);
				tabbedPane.setSelectedIndex(idx);
			} finally {
				syncingSelection = false;
			}
		}

		refreshWindowTitle();
		refreshStatusBar();
		focusActiveEditorLater();
	}

	public void updateTabMeta(DocumentTab tab) {
		if (tab == null) {
			return;
		}
		int idx = tabs.indexOf(tab);
		if (idx >= 0) {
			tabbedPane.setTitleAt(idx, tab.getTitle());
			updateTabHeaderAt(idx, tab);
		}
		refreshWindowTitle();
		refreshStatusBar();
	}

	private void updateTabHeaderAt(int index, DocumentTab tab) {
		EditorPaneEntry entry = tabEditors.get(tab);
		tabbedPane.setTabComponentAt(index, uiBuilder.createTabHeaderComponent(tab.getTitle(), tab.isDirty(), () -> {
			int currentIdx = entry != null ? tabbedPane.indexOfComponent(entry.scrollPane) : index;
			if (currentIdx >= 0 && onTabClosed != null) {
				onTabClosed.accept(currentIdx);
			}
		}));
	}

	public void refreshWindowTitle() {
		DocumentTab active = getActiveTab();
		if (active == null) {
			setTitle("Raydit");
			return;
		}
		String prefix = active.isDirty() ? "*" : "";
		setTitle("Raydit — " + prefix + active.getTitle());
	}

	public boolean isCodeFoldingEnabled() {
		return preferences.isCodeFoldingEnabled();
	}

	public void setCodeFoldingEnabled(boolean enabled) {
		preferences.setCodeFoldingEnabled(enabled);
		for (EditorPaneEntry entry : tabEditors.values()) {
			entry.textArea.setCodeFoldingEnabled(enabled);
			entry.scrollPane.setFoldIndicatorEnabled(enabled);
		}
		notifyPreferencesChanged();
	}

	public boolean isWordWrapEnabled() {
		return preferences.isWordWrapEnabled();
	}

	public void setWordWrapEnabled(boolean enabled) {
		preferences.setWordWrapEnabled(enabled);
		for (EditorPaneEntry entry : tabEditors.values()) {
			entry.textArea.setLineWrap(enabled);
		}
		notifyPreferencesChanged();
	}

	public boolean isTabsEmulated() {
		return preferences.isTabsEmulated();
	}

	public void setTabsEmulated(boolean tabsEmulated) {
		preferences.setTabsEmulated(tabsEmulated);
		for (EditorPaneEntry entry : tabEditors.values()) {
			if (entry.textArea.getTabsEmulated() != tabsEmulated) {
				entry.textArea.setTabsEmulated(tabsEmulated);
			}
		}
		notifyPreferencesChanged();
	}

	public int getTabSize() {
		return preferences.getTabSize();
	}

	public void setTabSize(int tabSize) {
		if (tabSize <= 0) {
			return;
		}
		preferences.setTabSize(tabSize);
		for (EditorPaneEntry entry : tabEditors.values()) {
			if (entry.textArea.getTabSize() != tabSize) {
				entry.textArea.setTabSize(tabSize);
			}
		}
		notifyPreferencesChanged();
	}

	public void setActiveLanguage(SyntaxLanguage lang) {
		DocumentTab active = getActiveTab();
		EditorPaneEntry entry = active != null ? tabEditors.get(active) : null;
		if (active == null || entry == null) {
			return;
		}
		SyntaxLanguage effective = (lang != null) ? lang : SyntaxLanguage.PLAIN_TEXT;
		active.setLanguage(effective);

		updatingProgrammatically = true;
		try {
			if (!Objects.equals(entry.textArea.getSyntaxEditingStyle(), effective.getSyntaxStyle())) {
				entry.textArea.setSyntaxEditingStyle(effective.getSyntaxStyle());
			}
		} finally {
			updatingProgrammatically = false;
		}
		refreshStatusBar();
	}

	private void applyTabSettings(RSyntaxTextArea area) {
		area.setTabsEmulated(preferences.isTabsEmulated());
		area.setTabSize(preferences.getTabSize());
		area.setCodeFoldingEnabled(preferences.isCodeFoldingEnabled());
		area.setLineWrap(preferences.isWordWrapEnabled());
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

	public void flushEditorContent(DocumentTab tab) {
		if (tab == null) {
			return;
		}
		EditorPaneEntry entry = tabEditors.get(tab);
		if (entry != null) {
			tab.setContent(entry.textArea.getText());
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

	public boolean isUpdatingProgrammatically() {
		return updatingProgrammatically;
	}

	private void notifyModified(DocumentTab tab) {
		if (!updatingProgrammatically && tab != null) {
			if (!tab.isDirty()) {
				tab.setDirty(true);
				updateTabHeaderAt(tabs.indexOf(tab), tab);
				refreshWindowTitle();
			}
			if (onDocumentModified != null) {
				onDocumentModified.run();
			}
		}
	}

	private EditorPaneEntry createEditorPaneEntry(DocumentTab tab) {
		RSyntaxTextArea area = new RSyntaxTextArea(24, 80);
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
		scroll.setFoldIndicatorEnabled(preferences.isCodeFoldingEnabled());

		DocumentListener docListener = new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				notifyModified(tab);
				refreshStatusBarForEditor(area);
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				notifyModified(tab);
				refreshStatusBarForEditor(area);
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				notifyModified(tab);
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

	private RSyntaxTextArea getActiveTextArea() {
		DocumentTab active = getActiveTab();
		if (active != null && tabEditors.containsKey(active)) {
			return tabEditors.get(active).textArea;
		}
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
		updatingProgrammatically = true;
		try {
			area.setText(text != null ? text : "");
		} finally {
			updatingProgrammatically = false;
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

	private void refreshStatusBarForEditor(RSyntaxTextArea editor) {
		if (statusBar == null || editor == null || editor != getActiveTextArea()) {
			return;
		}

		DocumentTab activeTab = getActiveTab();
		SyntaxLanguage lang = activeTab != null ? activeTab.getLanguage() : SyntaxLanguage.PLAIN_TEXT;
		LineEnding ending = activeTab != null ? activeTab.getLineEnding() : LineEnding.LF;

		updatingProgrammatically = true;
		try {
			statusBar.setLanguage(lang);
			statusBar.setEolStyle(ending.label());
			statusBar.setCharset(Charset.defaultCharset());
		} finally {
			updatingProgrammatically = false;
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

	private void applySavedWindowLocation() {
		if (!preferences.hasWindowLocation()) {
			setLocationRelativeTo(null);
			return;
		}
		int x = preferences.getWindowX();
		int y = preferences.getWindowY();
		if (isLocationOnScreen(x, y, getWidth(), getHeight())) {
			setLocation(x, y);
		} else {
			setLocationRelativeTo(null);
		}
	}

	private static boolean isLocationOnScreen(int x, int y, int width, int height) {
		if (java.awt.GraphicsEnvironment.isHeadless()) {
			return true;
		}
		java.awt.Rectangle windowBounds = new java.awt.Rectangle(x, y, Math.max(100, width), Math.max(100, height));
		for (java.awt.GraphicsDevice gd : java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
				.getScreenDevices()) {
			java.awt.Rectangle screenBounds = gd.getDefaultConfiguration().getBounds();
			if (screenBounds.intersects(windowBounds)) {
				return true;
			}
		}
		return false;
	}
}