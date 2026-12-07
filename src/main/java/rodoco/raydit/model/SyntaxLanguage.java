package rodoco.raydit.model;

import java.util.List;
import java.util.Locale;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;

public enum SyntaxLanguage {
	C("C", SyntaxConstants.SYNTAX_STYLE_C, List.of(".c", ".h")),
	CPP("C++", SyntaxConstants.SYNTAX_STYLE_CPLUSPLUS, List.of(".cpp", ".cxx", ".cc", ".hpp", ".hxx")),
	PYTHON("Python", SyntaxConstants.SYNTAX_STYLE_PYTHON, List.of(".py")),
	POVRAY("POV-Ray", SyntaxConstants.SYNTAX_STYLE_NONE, List.of(".pov", ".inc")),
	XML("XML", SyntaxConstants.SYNTAX_STYLE_XML, List.of(".xml", ".xsd", ".xsl")),
	JSON("JSON", SyntaxConstants.SYNTAX_STYLE_JSON, List.of(".json")),
	CMAKE("CMake", SyntaxConstants.SYNTAX_STYLE_NONE, List.of(".cmake")),
	PLAIN_TEXT("Texte brut", SyntaxConstants.SYNTAX_STYLE_NONE, List.of(".txt"));

	private final String displayName;
	private final String syntaxStyle;
	private final List<String> extensions;

	SyntaxLanguage(String displayName, String syntaxStyle, List<String> extensions) {
		this.displayName = displayName;
		this.syntaxStyle = syntaxStyle;
		this.extensions = extensions;
	}

	public String getDisplayName() {
		return displayName;
	}

	public String getSyntaxStyle() {
		return syntaxStyle;
	}

	public List<String> getExtensions() {
		return extensions;
	}

	public static SyntaxLanguage fromFileName(String fileName) {
		if (fileName == null || fileName.isBlank()) {
			return PLAIN_TEXT;
		}
		String lower = fileName.toLowerCase(Locale.ROOT);
		if (lower.equals("cmakelists.txt")) {
			return CMAKE;
		}
		for (SyntaxLanguage lang : values()) {
			for (String ext : lang.extensions) {
				if (lower.endsWith(ext)) {
					return lang;
				}
			}
		}
		return PLAIN_TEXT;
	}

	public static SyntaxLanguage fromSyntaxStyle(String syntaxStyle) {
		if (syntaxStyle == null) {
			return PLAIN_TEXT;
		}
		for (SyntaxLanguage lang : values()) {
			if (lang.syntaxStyle.equals(syntaxStyle)) {
				return lang;
			}
		}
		return PLAIN_TEXT;
	}
}