package rodoco.raydit.model;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

public class EditorPreferences {

	private static final int DEFAULT_TAB_SIZE = 4;
	private static final int DEFAULT_WIDTH = 1000;
	private static final int DEFAULT_HEIGHT = 700;

	private static final String KEY_CODE_FOLDING = "view.codeFolding";
	private static final String KEY_WORD_WRAP = "view.wordWrap";
	private static final String KEY_TABS_EMULATED = "indent.tabsEmulated";
	private static final String KEY_TAB_SIZE = "indent.tabSize";
	private static final String KEY_WINDOW_X = "window.x";
	private static final String KEY_WINDOW_Y = "window.y";
	private static final String KEY_WINDOW_WIDTH = "window.width";
	private static final String KEY_WINDOW_HEIGHT = "window.height";

	private boolean codeFoldingEnabled = true;
	private boolean wordWrapEnabled = false;
	private boolean tabsEmulated = false;
	private int tabSize = DEFAULT_TAB_SIZE;
	private Integer windowX;
	private Integer windowY;
	private int windowWidth = DEFAULT_WIDTH;
	private int windowHeight = DEFAULT_HEIGHT;

	public boolean isCodeFoldingEnabled() {
		return codeFoldingEnabled;
	}

	public void setCodeFoldingEnabled(boolean codeFoldingEnabled) {
		this.codeFoldingEnabled = codeFoldingEnabled;
	}

	public boolean isWordWrapEnabled() {
		return wordWrapEnabled;
	}

	public void setWordWrapEnabled(boolean wordWrapEnabled) {
		this.wordWrapEnabled = wordWrapEnabled;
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

	public Integer getWindowX() {
		return windowX;
	}

	public void setWindowX(Integer windowX) {
		this.windowX = windowX;
	}

	public Integer getWindowY() {
		return windowY;
	}

	public void setWindowY(Integer windowY) {
		this.windowY = windowY;
	}

	public boolean hasWindowLocation() {
		return windowX != null && windowY != null;
	}

	public int getWindowWidth() {
		return windowWidth;
	}

	public void setWindowWidth(int windowWidth) {
		if (windowWidth >= 400) {
			this.windowWidth = windowWidth;
		}
	}

	public int getWindowHeight() {
		return windowHeight;
	}

	public void setWindowHeight(int windowHeight) {
		if (windowHeight >= 300) {
			this.windowHeight = windowHeight;
		}
	}

	public static Path defaultIniPath() {
		String home = System.getProperty("user.home");
		return Path.of(home, ".raydit", "raydit.ini");
	}

	public static EditorPreferences loadOrDefault() {
		return load(defaultIniPath());
	}

	public static EditorPreferences load(Path iniPath) {
		EditorPreferences prefs = new EditorPreferences();
		if (iniPath == null || !Files.isRegularFile(iniPath)) {
			return prefs;
		}

		Properties props = new Properties();
		try (Reader reader = Files.newBufferedReader(iniPath, StandardCharsets.UTF_8)) {
			props.load(reader);
		} catch (IOException ignored) {
			return prefs;
		}

		if (props.containsKey(KEY_CODE_FOLDING)) {
			prefs.setCodeFoldingEnabled(parseBoolean(props.getProperty(KEY_CODE_FOLDING), prefs.codeFoldingEnabled));
		}
		if (props.containsKey(KEY_WORD_WRAP)) {
			prefs.setWordWrapEnabled(parseBoolean(props.getProperty(KEY_WORD_WRAP), prefs.wordWrapEnabled));
		}
		if (props.containsKey(KEY_TABS_EMULATED)) {
			prefs.setTabsEmulated(parseBoolean(props.getProperty(KEY_TABS_EMULATED), prefs.tabsEmulated));
		}
		if (props.containsKey(KEY_TAB_SIZE)) {
			prefs.setTabSize(parseInt(props.getProperty(KEY_TAB_SIZE), prefs.tabSize));
		}
		if (props.containsKey(KEY_WINDOW_X)) {
			prefs.setWindowX(parseNullableInt(props.getProperty(KEY_WINDOW_X)));
		}
		if (props.containsKey(KEY_WINDOW_Y)) {
			prefs.setWindowY(parseNullableInt(props.getProperty(KEY_WINDOW_Y)));
		}
		if (props.containsKey(KEY_WINDOW_WIDTH)) {
			prefs.setWindowWidth(parseInt(props.getProperty(KEY_WINDOW_WIDTH), prefs.windowWidth));
		}
		if (props.containsKey(KEY_WINDOW_HEIGHT)) {
			prefs.setWindowHeight(parseInt(props.getProperty(KEY_WINDOW_HEIGHT), prefs.windowHeight));
		}

		return prefs;
	}

	public Properties toProperties() {
		Properties props = new Properties();
		props.setProperty(KEY_CODE_FOLDING, Boolean.toString(codeFoldingEnabled));
		props.setProperty(KEY_WORD_WRAP, Boolean.toString(wordWrapEnabled));
		props.setProperty(KEY_TABS_EMULATED, Boolean.toString(tabsEmulated));
		props.setProperty(KEY_TAB_SIZE, Integer.toString(tabSize));
		if (windowX != null) {
			props.setProperty(KEY_WINDOW_X, Integer.toString(windowX));
		}
		if (windowY != null) {
			props.setProperty(KEY_WINDOW_Y, Integer.toString(windowY));
		}
		props.setProperty(KEY_WINDOW_WIDTH, Integer.toString(windowWidth));
		props.setProperty(KEY_WINDOW_HEIGHT, Integer.toString(windowHeight));
		return props;
	}

	public void save() throws IOException {
		save(defaultIniPath());
	}

	public void save(Path iniPath) throws IOException {
		if (iniPath == null) {
			return;
		}
		Path parent = iniPath.getParent();
		if (parent != null) {
			Files.createDirectories(parent);
		}

		Properties props = toProperties();
		try (Writer writer = Files.newBufferedWriter(iniPath, StandardCharsets.UTF_8)) {
			props.store(writer, "Raydit editor preferences");
		}
	}

	private static boolean parseBoolean(String raw, boolean fallback) {
		if (raw == null) {
			return fallback;
		}
		return switch (raw.trim().toLowerCase(Locale.ROOT)) {
		case "true", "1", "yes", "on" -> true;
		case "false", "0", "no", "off" -> false;
		default -> fallback;
		};
	}

	private static int parseInt(String raw, int fallback) {
		if (raw == null) {
			return fallback;
		}
		try {
			return Integer.parseInt(raw.trim());
		} catch (NumberFormatException ex) {
			return fallback;
		}
	}

	private static Integer parseNullableInt(String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}
		try {
			return Integer.parseInt(raw.trim());
		} catch (NumberFormatException ex) {
			return null;
		}
	}
}