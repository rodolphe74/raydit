package rodoco.raydit.controller;

import java.awt.event.ActionEvent;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.ActionMap;
import javax.swing.Icon;
import javax.swing.InputMap;
import javax.swing.JButton;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JComponent;
import javax.swing.JMenuItem;
import javax.swing.JRootPane;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;

public class ActionManager {

	private final Map<String, Action> actions = new LinkedHashMap<>();

	public Action registerAction(String id, String label, Icon icon, String tooltip, KeyStroke shortcut,
			Consumer<ActionEvent> handler) {
		Objects.requireNonNull(id, "id requis");
		Objects.requireNonNull(handler, "handler requis");

		AbstractAction action = new AbstractAction(label, icon) {
			@Override
			public void actionPerformed(ActionEvent e) {
				handler.accept(e);
			}
		};

		if (tooltip != null) {
			action.putValue(Action.SHORT_DESCRIPTION, tooltip);
		}
		if (shortcut != null) {
			action.putValue(Action.ACCELERATOR_KEY, shortcut);
		}

		actions.put(id, action);
		return action;
	}

	public Action registerToggleAction(String id, String label, Icon icon, String tooltip, KeyStroke shortcut,
			boolean initialSelected, Consumer<Boolean> onToggle) {
		Objects.requireNonNull(onToggle, "onToggle requis");

		Action action = registerAction(id, label, icon, tooltip, shortcut, e -> {
			Object source = e.getSource();
			boolean selected;
			if (source instanceof JToggleButton) {
				JToggleButton toggleButton = (JToggleButton) source;
				selected = toggleButton.isSelected();
			} else if (source instanceof JCheckBoxMenuItem) {
				JCheckBoxMenuItem checkMenuItem = (JCheckBoxMenuItem) source;
				selected = checkMenuItem.isSelected();
			} else {
				selected = !isSelected(id);
			}
			setSelected(id, selected);
			onToggle.accept(selected);
		});

		setSelected(id, initialSelected);
		return action;
	}

	public boolean hasAction(String id) {
		return actions.containsKey(id);
	}

	public Action getAction(String id) {
		Action action = actions.get(id);
		if (action == null) {
			throw new IllegalArgumentException("Action inconnue : " + id);
		}
		return action;
	}

	public boolean isSelected(String id) {
		return Boolean.TRUE.equals(getAction(id).getValue(Action.SELECTED_KEY));
	}

	public void setEnabled(String id, boolean enabled) {
		getAction(id).setEnabled(enabled);
	}

	public void setSelected(String id, boolean selected) {
		getAction(id).putValue(Action.SELECTED_KEY, selected);
	}

	public JButton createButton(String id) {
		Action action = getAction(id);
		JButton button = new JButton(action);
		if (action.getValue(Action.SMALL_ICON) != null) {
			button.setHideActionText(true);
		}
		return button;
	}

	public JToggleButton createToggleButton(String id) {
		Action action = getAction(id);
		JToggleButton toggle = new JToggleButton(action);
		if (action.getValue(Action.SMALL_ICON) != null) {
			toggle.setHideActionText(true);
		}
		return toggle;
	}

	public JMenuItem createMenuItem(String id) {
		return new JMenuItem(getAction(id));
	}

	public JCheckBoxMenuItem createCheckBoxMenuItem(String id) {
		return new JCheckBoxMenuItem(getAction(id));
	}

	public void bindShortcuts(JRootPane rootPane) {
		InputMap inputMap = rootPane.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
		ActionMap actionMap = rootPane.getActionMap();

		for (Map.Entry<String, Action> entry : actions.entrySet()) {
			String id = entry.getKey();
			Action action = entry.getValue();
			Object keyStrokeObj = action.getValue(Action.ACCELERATOR_KEY);
			if (keyStrokeObj instanceof KeyStroke) {
				KeyStroke ks = (KeyStroke) keyStrokeObj;
				inputMap.put(ks, id);
				actionMap.put(id, action);
			}
		}
	}
}