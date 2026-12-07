package rodoco.raydit.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JMenuItem;
import javax.swing.JSeparator;
import javax.swing.SwingConstants;

import rodoco.raydit.model.SyntaxLanguage;

public class StatusBar extends JPanel {

	private static final long serialVersionUID = 1L;

	private final JLabel typeLabel = createSegmentLabel(SyntaxLanguage.PLAIN_TEXT.name());
	private final JLabel statsLabel = createSegmentLabel("longueur : 0   lignes : 1");
	private final JLabel caretLabel = createSegmentLabel("Ln : 1   Col : 1   Pos : 1");
	private final JLabel eolLabel = createSegmentLabel("LF");
	private final JLabel encodingLabel = createSegmentLabel(StandardCharsets.UTF_16.name());
	private final JLabel modeLabel = createSegmentLabel("INS");

	private Charset currentCharset = StandardCharsets.UTF_16;
	private SyntaxLanguage currentLanguage = SyntaxLanguage.PLAIN_TEXT;
	private Consumer<SyntaxLanguage> onLanguageSelected;

	public StatusBar() {
		setLayout(new BorderLayout());
		setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(0x3C, 0x3F, 0x41)));

		JPanel leftPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
		leftPanel.setOpaque(false);
		leftPanel.add(typeLabel);

		JPanel rightPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
		rightPanel.setOpaque(false);
		rightPanel.add(createVerticalSeparator());
		rightPanel.add(statsLabel);
		rightPanel.add(createVerticalSeparator());
		rightPanel.add(caretLabel);
		rightPanel.add(createVerticalSeparator());
		rightPanel.add(eolLabel);
		rightPanel.add(createVerticalSeparator());
		rightPanel.add(encodingLabel);
		rightPanel.add(createVerticalSeparator());
		rightPanel.add(modeLabel);

		add(leftPanel, BorderLayout.WEST);
		add(rightPanel, BorderLayout.EAST);

		configureFileTypePopup();
	}

	public void setOnLanguageSelected(Consumer<SyntaxLanguage> onLanguageSelected) {
		this.onLanguageSelected = onLanguageSelected;
	}

	public Charset getCharset() {
		return currentCharset;
	}

	/**
	 * Fixe l'affichage d'encodage de la zone d'édition sur {@code UTF-16}.
	 */
	public void setCharset(Charset charset) {
		this.currentCharset = charset;
		encodingLabel.setText(charset.name());
	}

	public SyntaxLanguage getLanguage() {
		return currentLanguage;
	}

	public void setLanguage(SyntaxLanguage language) {
		this.currentLanguage = (language != null) ? language : SyntaxLanguage.PLAIN_TEXT;
		typeLabel.setText(this.currentLanguage.name());
	}

	public void setDocumentStats(int length, int lines) {
		statsLabel.setText("longueur : " + length + "   lignes : " + Math.max(1, lines));
	}

	public void setCaretPosition(int line, int col, int pos) {
		caretLabel.setText("Ln : " + line + "   Col : " + col + "   Pos : " + pos);
	}

	public void setEolStyle(String eol) {
		eolLabel.setText(eol != null ? eol : "LF");
	}

	public void setOverwriteMode(boolean overwrite) {
		modeLabel.setText(overwrite ? "OVR" : "INS");
	}

	private void configureFileTypePopup() {
		typeLabel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		typeLabel.setToolTipText("Cliquer pour changer le langage");

		typeLabel.addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				if (e.isPopupTrigger() || e.getButton() == MouseEvent.BUTTON1) {
					showFileTypeMenu();
				}
			}

			@Override
			public void mouseReleased(MouseEvent e) {
				if (e.isPopupTrigger()) {
					showFileTypeMenu();
				}
			}
		});
	}

	private void showFileTypeMenu() {
		JPopupMenu popup = new JPopupMenu();
		for (SyntaxLanguage lang : SyntaxLanguage.values()) {
			popup.add(createFileTypeMenuItem(lang));
		}
		popup.show(typeLabel, 0, -popup.getPreferredSize().height);
	}

	private JMenuItem createFileTypeMenuItem(SyntaxLanguage language) {
		boolean selected = language == currentLanguage;
		String label = selected ? "✓ " + language.name() : "   " + language.name();
		JMenuItem item = new JMenuItem(label);
		item.addActionListener(ev -> {
			setLanguage(language);
			if (onLanguageSelected != null) {
				onLanguageSelected.accept(language);
			}
		});
		return item;
	}

	private static JLabel createSegmentLabel(String text) {
		JLabel label = new JLabel(text);
		label.setBorder(BorderFactory.createEmptyBorder(3, 10, 3, 10));
		return label;
	}

	private static JSeparator createVerticalSeparator() {
		JSeparator sep = new JSeparator(SwingConstants.VERTICAL);
		sep.setPreferredSize(new Dimension(2, 16));
		return sep;
	}
}