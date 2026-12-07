package rodoco.raydit.model;

@FunctionalInterface
public interface EditorModelListener {
	void onModelChanged(EditorModel model);
}