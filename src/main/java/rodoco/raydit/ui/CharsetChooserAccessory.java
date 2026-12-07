package rodoco.raydit.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.FlowLayout;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTextField;

public final class CharsetChooserAccessory extends JPanel {

	private static final long serialVersionUID = 1L;

	private static final List<Charset> COMMON_CHARSETS = List.of(StandardCharsets.UTF_8,
			Charset.forName("windows-1252"), StandardCharsets.ISO_8859_1, StandardCharsets.UTF_16LE,
			StandardCharsets.UTF_16BE, StandardCharsets.US_ASCII);

	private final DefaultComboBoxModel<Charset> comboModel = new DefaultComboBoxModel<>();
	private final JComboBox<Charset> charsetCombo = new JComboBox<>(comboModel);

	public CharsetChooserAccessory(Charset initialCharset, boolean inlineBar) {
		setOpaque(false);
		if (inlineBar) {
			setLayout(new FlowLayout(FlowLayout.LEFT, 0, 4));
		} else {
			setLayout(new BorderLayout(0, 6));
			setBorder(BorderFactory.createCompoundBorder(BorderFactory.createEmptyBorder(0, 10, 0, 4),
					BorderFactory.createTitledBorder("Encodage")));
		}

		charsetCombo.setRenderer(new DefaultListCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected,
					boolean cellHasFocus) {
				super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
				if (value instanceof Charset cs) {
					setText(cs.name());
				}
				return this;
			}
		});

		Charset target = (initialCharset != null) ? initialCharset : StandardCharsets.UTF_8;
		loadCharsets(target);

		if (inlineBar) {
			add(new JLabel("Encodage : "));
			add(charsetCombo);
		} else {
			JPanel topPanel = new JPanel(new BorderLayout(0, 4));
			topPanel.add(new JLabel("Jeu de caractères :"), BorderLayout.NORTH);
			topPanel.add(charsetCombo, BorderLayout.CENTER);
			add(topPanel, BorderLayout.NORTH);
		}
	}

	private void loadCharsets(Charset preferredSelection) {
		Set<Charset> ordered = new LinkedHashSet<>(COMMON_CHARSETS);
		if (preferredSelection != null) {
			ordered.add(preferredSelection);
		}

		List<Charset> items = new ArrayList<>(ordered);
		comboModel.removeAllElements();
		for (Charset cs : items) {
			comboModel.addElement(cs);
		}

		Charset toSelect = (preferredSelection != null && items.contains(preferredSelection)) ? preferredSelection
				: StandardCharsets.UTF_8;
		charsetCombo.setSelectedItem(toSelect);
	}

	public Charset getSelectedCharset() {
		Object item = charsetCombo.getSelectedItem();
		if (item instanceof Charset cs) {
			return cs;
		}
		return StandardCharsets.UTF_8;
	}

	private static boolean attachAboveFileName(JFileChooser chooser, Component bar) {
		JTextField fileNameField = findFirstTextField(chooser);
		if (fileNameField == null) {
			return false;
		}

		Container parent = fileNameField.getParent();
		while (parent != null && parent != chooser) {
			Container grandParent = parent.getParent();
			if (grandParent != null && grandParent.getLayout() instanceof javax.swing.BoxLayout) {
				int idx = indexOfComponent(grandParent, parent);
				if (idx >= 0) {
					grandParent.add(bar, idx);
					grandParent.revalidate();
					return true;
				}
			}
			parent = grandParent;
		}
		return false;
	}

	private static JTextField findFirstTextField(Container root) {
		for (Component c : root.getComponents()) {
			if (c instanceof JTextField tf) {
				return tf;
			}
			if (c instanceof Container sub) {
				JTextField found = findFirstTextField(sub);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	private static int indexOfComponent(Container container, Component target) {
		Component[] comps = container.getComponents();
		for (int i = 0; i < comps.length; i++) {
			if (comps[i] == target) {
				return i;
			}
		}
		return -1;
	}

	public static Charset showOpenDialog(Component parent, Charset defaultCharset, JFileChooser chooser) {
		chooser.setAccessory(null);
		CharsetChooserAccessory inline = new CharsetChooserAccessory(defaultCharset, true);
		boolean placedInline = attachAboveFileName(chooser, inline);
		CharsetChooserAccessory accessory = placedInline ? null : new CharsetChooserAccessory(defaultCharset, false);
		if (!placedInline) {
			chooser.setAccessory(accessory);
		}

		int result = chooser.showOpenDialog(parent);
		if (result != JFileChooser.APPROVE_OPTION) {
			return null;
		}
		return placedInline ? inline.getSelectedCharset() : accessory.getSelectedCharset();
	}

	public static Charset showSaveDialog(Component parent, Charset defaultCharset, JFileChooser chooser) {
		chooser.setAccessory(null);
		CharsetChooserAccessory inline = new CharsetChooserAccessory(defaultCharset, true);
		boolean placedInline = attachAboveFileName(chooser, inline);
		CharsetChooserAccessory accessory = placedInline ? null : new CharsetChooserAccessory(defaultCharset, false);
		if (!placedInline) {
			chooser.setAccessory(accessory);
		}

		int result = chooser.showSaveDialog(parent);
		if (result != JFileChooser.APPROVE_OPTION) {
			return null;
		}
		return placedInline ? inline.getSelectedCharset() : accessory.getSelectedCharset();
	}
}