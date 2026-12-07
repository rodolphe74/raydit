package rodoco.raydit.model;

import java.nio.charset.Charset;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Modèle principal de l'état de l'éditeur dans l'architecture MVC de Raydit.
 * <p>
 * Gère la collection d'onglets ({@link DocumentTab}), l'index de l'onglet
 * actif, les préférences globales d'affichage (pliage de code et retour à la
 * ligne) ainsi que la notification des {@link EditorModelListener} lors de tout
 * changement d'état.
 */
public class EditorModel {

	private final List<DocumentTab> tabs = new ArrayList<>();
	private int activeTabIndex = -1;
	private int nextUntitledNumber = 1;
	private boolean codeFoldingEnabled = true;
	private boolean wordWrapEnabled;
	private boolean tabsEmulated = false;
	private int tabSize = 4;

	private final List<EditorModelListener> listeners = new ArrayList<>();

	/**
	 * Initialise un nouveau modèle d'éditeur et crée automatiquement un premier
	 * onglet vierge.
	 */
	public EditorModel() {
		addNewTab();
	}

	/**
	 * Retourne une vue non modifiable de la liste des onglets ouverts.
	 *
	 * @return liste immuable des {@link DocumentTab}
	 */
	public List<DocumentTab> getTabs() {
		return Collections.unmodifiableList(tabs);
	}

	/**
	 * Retourne l'index de l'onglet actuellement actif.
	 *
	 * @return index de l'onglet actif, ou {@code -1} si aucun onglet n'est actif
	 */
	public int getActiveTabIndex() {
		return activeTabIndex;
	}

	/**
	 * Retourne l'onglet {@link DocumentTab} actuellement actif, ou {@code null} si
	 * l'index actif est hors limites.
	 *
	 * @return onglet actif ou {@code null}
	 */
	public DocumentTab getActiveTab() {
		if (activeTabIndex < 0 || activeTabIndex >= tabs.size()) {
			return null;
		}
		return tabs.get(activeTabIndex);
	}

	/**
	 * Définit l'onglet actif à l'index spécifié et notifie les observateurs si
	 * l'index est valide et a changé.
	 *
	 * @param index index du nouvel onglet à activer
	 */
	public void setActiveTabIndex(int index) {
		if (index >= 0 && index < tabs.size() && index != this.activeTabIndex) {
			this.activeTabIndex = index;
			notifyListeners();
		}
	}

	/**
	 * Crée un nouvel onglet sans titre, l'ajoute à la fin de la liste, l'active et
	 * notifie les observateurs.
	 *
	 * @return le {@link DocumentTab} nouvellement créé
	 */
	public DocumentTab addNewTab() {
		String title = "Nouveau document " + nextUntitledNumber++;
		DocumentTab tab = new DocumentTab(title);
		tabs.add(tab);
		activeTabIndex = tabs.size() - 1;
		notifyListeners();
		return tab;
	}

	/**
	 * Ferme l'onglet situé à l'index indiqué, ajuste l'index actif (ou recrée un
	 * onglet si tous les onglets ont été fermés) et notifie les observateurs.
	 *
	 * @param index index de l'onglet à fermer
	 */
	public void closeTab(int index) {
		if (index < 0 || index >= tabs.size()) {
			return;
		}
		tabs.remove(index);
		if (tabs.isEmpty()) {
			addNewTab();
			return;
		}
		if (activeTabIndex >= tabs.size()) {
			activeTabIndex = tabs.size() - 1;
		} else if (index < activeTabIndex) {
			activeTabIndex--;
		}
		notifyListeners();
	}

	/**
	 * Charge un document dans l'onglet actif (s'il est vierge et non modifié) ou
	 * dans un nouvel onglet, puis notifie une seule fois les observateurs.
	 *
	 * @param filePath chemin du fichier chargé
	 * @param content  contenu texte décodé
	 * @param language langage de coloration syntaxique détecté
	 * @param charset  encodage utilisé pour la lecture
	 * @return l'onglet mis à jour ou créé
	 */
	public DocumentTab openDocumentTab(Path filePath, String content, SyntaxLanguage language, Charset charset) {
		return openDocumentTab(filePath, content, language, charset, LineEnding.LF);
	}

	/**
	 * Charge un document dans l'onglet actif (s'il est vierge et non modifié) ou
	 * dans un nouvel onglet avec son style de fin de ligne, puis notifie une seule
	 * fois les observateurs.
	 *
	 * @param filePath   chemin du fichier chargé
	 * @param content    contenu texte décodé
	 * @param language   langage de coloration syntaxique détecté
	 * @param charset    encodage utilisé pour la lecture
	 * @param lineEnding style de fin de ligne détecté
	 * @return l'onglet mis à jour ou créé
	 */
	public DocumentTab openDocumentTab(Path filePath, String content, SyntaxLanguage language, Charset charset,
			LineEnding lineEnding) {
		DocumentTab current = getActiveTab();
		boolean reuseCurrent = current != null && !current.isDirty() && current.getFilePath() == null
				&& current.getContent().isEmpty();

		DocumentTab targetTab = reuseCurrent ? current : new DocumentTab("Nouveau document");
		targetTab.setFilePath(filePath);
		targetTab.setContent(content);
		targetTab.setLanguage(language);
		targetTab.setLineEnding(lineEnding);
		targetTab.setDirty(false);

		if (!reuseCurrent) {
			tabs.add(targetTab);
			activeTabIndex = tabs.size() - 1;
		}

		notifyListeners();
		return targetTab;
	}

	/**
	 * Retourne le titre du document actif, ou un libellé par défaut s'il n'y a pas
	 * d'onglet actif.
	 *
	 * @return titre courant du document
	 */
	public String getDocumentTitle() {
		DocumentTab tab = getActiveTab();
		return tab != null ? tab.getTitle() : "Nouveau document";
	}

	/**
	 * Met à jour le titre de l'onglet actif et notifie les observateurs si le titre
	 * a changé. Une valeur {@code null} ou vide est remplacée par
	 * {@code "Nouveau document"}.
	 *
	 * @param documentTitle nouveau titre à attribuer au document actif
	 */
	public void setDocumentTitle(String documentTitle) {
		DocumentTab tab = getActiveTab();
		if (tab == null) {
			return;
		}
		String safeTitle = (documentTitle == null || documentTitle.isBlank()) ? "Nouveau document" : documentTitle;
		if (!Objects.equals(tab.getTitle(), safeTitle)) {
			tab.setTitle(safeTitle);
			notifyListeners();
		}
	}

	/**
	 * Indique si le document actif comporte des modifications non enregistrées.
	 *
	 * @return {@code true} si l'onglet actif est marqué modifié
	 */
	public boolean isDirty() {
		DocumentTab tab = getActiveTab();
		return tab != null && tab.isDirty();
	}

	/**
	 * Définit l'état de modification (« dirty ») de l'onglet actif et notifie les
	 * observateurs si l'état change.
	 *
	 * @param dirty {@code true} si le document a des modifications non enregistrées
	 */
	public void setDirty(boolean dirty) {
		DocumentTab tab = getActiveTab();
		if (tab != null && tab.isDirty() != dirty) {
			tab.setDirty(dirty);
			notifyListeners();
		}
	}

	/**
	 * Retourne le langage de coloration syntaxique associé à l'onglet actif, ou
	 * {@link SyntaxLanguage#PLAIN_TEXT} par défaut.
	 *
	 * @return langage courant du document actif
	 */
	public SyntaxLanguage getLanguage() {
		DocumentTab tab = getActiveTab();
		return tab != null ? tab.getLanguage() : SyntaxLanguage.PLAIN_TEXT;
	}

	/**
	 * Définit le langage de coloration syntaxique de l'onglet actif et notifie les
	 * observateurs si le langage change. Une valeur {@code null} correspond à
	 * {@link SyntaxLanguage#PLAIN_TEXT}.
	 *
	 * @param language langage à appliquer au document actif
	 */
	public void setLanguage(SyntaxLanguage language) {
		DocumentTab tab = getActiveTab();
		if (tab == null) {
			return;
		}
		SyntaxLanguage safeLang = (language != null) ? language : SyntaxLanguage.PLAIN_TEXT;
		if (tab.getLanguage() != safeLang) {
			tab.setLanguage(safeLang);
			notifyListeners();
		}
	}

	/**
	 * Retourne le style de fin de ligne associé à l'onglet actif, ou
	 * {@link LineEnding#LF} par défaut.
	 *
	 * @return fin de ligne courante du document actif
	 */
	public LineEnding getLineEnding() {
		DocumentTab tab = getActiveTab();
		return (tab != null && tab.getLineEnding() != null) ? tab.getLineEnding() : LineEnding.LF;
	}

	/**
	 * Définit le style de fin de ligne de l'onglet actif et notifie les
	 * observateurs s'il change. Une valeur {@code null} correspond à
	 * {@link LineEnding#LF}.
	 *
	 * @param lineEnding style de fin de ligne à appliquer au document actif
	 */
	public void setLineEnding(LineEnding lineEnding) {
		DocumentTab tab = getActiveTab();
		if (tab == null) {
			return;
		}
		LineEnding safeEnding = (lineEnding != null) ? lineEnding : LineEnding.LF;
		if (tab.getLineEnding() != safeEnding) {
			tab.setLineEnding(safeEnding);
			notifyListeners();
		}
	}

	/**
	 * Indique si le pliage de code est activé globalement dans l'éditeur.
	 *
	 * @return {@code true} si le pliage de code est actif
	 */
	public boolean isCodeFoldingEnabled() {
		return codeFoldingEnabled;
	}

	/**
	 * Active ou désactive le pliage de code et notifie les observateurs si la
	 * valeur change.
	 *
	 * @param codeFoldingEnabled {@code true} pour activer le pliage de code
	 */
	public void setCodeFoldingEnabled(boolean codeFoldingEnabled) {
		if (this.codeFoldingEnabled != codeFoldingEnabled) {
			this.codeFoldingEnabled = codeFoldingEnabled;
			notifyListeners();
		}
	}

	/**
	 * Indique si le retour à la ligne automatique est activé dans l'éditeur.
	 *
	 * @return {@code true} si le retour à la ligne est actif
	 */
	public boolean isWordWrapEnabled() {
		return wordWrapEnabled;
	}

	/**
	 * Active ou désactive le retour à la ligne automatique et notifie les
	 * observateurs si la valeur change.
	 *
	 * @param wordWrapEnabled {@code true} pour activer le retour à la ligne
	 */
	public void setWordWrapEnabled(boolean wordWrapEnabled) {
		if (this.wordWrapEnabled != wordWrapEnabled) {
			this.wordWrapEnabled = wordWrapEnabled;
			notifyListeners();
		}
	}

	public boolean isTabsEmulated() {
		return tabsEmulated;
	}

	public void setTabsEmulated(boolean tabsEmulated) {
		this.tabsEmulated = tabsEmulated;
	}

	public int getTabSize() {
		return tabSize;
	}

	public void setTabSize(int tabSize) {
		if (tabSize > 0) {
			this.tabSize = tabSize;
		}
	}
	
	/**
	 * Enregistre un observateur afin d'être averti des modifications du modèle.
	 *
	 * @param listener observateur à ajouter (ignoré si {@code null})
	 */
	public void addListener(EditorModelListener listener) {
		if (listener != null) {
			listeners.add(listener);
		}
	}

	/**
	 * Retire un observateur précédemment enregistré.
	 *
	 * @param listener observateur à supprimer
	 */
	public void removeListener(EditorModelListener listener) {
		listeners.remove(listener);
	}

	/**
	 * Notifie les observateurs après une mise à jour directe d'un ou plusieurs
	 * attributs du modèle ou de l'onglet actif.
	 */
	public void notifyChanged() {
		notifyListeners();
	}

	/**
	 * Notifie l'ensemble des observateurs enregistrés en itérant sur une copie de
	 * la liste pour éviter les modifications concurrentes pendant l'envoi.
	 */
	private void notifyListeners() {
		for (EditorModelListener listener : List.copyOf(listeners)) {
			listener.onModelChanged(this);
		}
	}
}
