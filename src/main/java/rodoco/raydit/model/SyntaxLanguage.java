package rodoco.raydit.model;

import java.util.List;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;

public enum SyntaxLanguage {
	C("C", SyntaxConstants.SYNTAX_STYLE_C, List.of(".c", ".h"), IndentStrategy.CURLY_BRACES),
	CPP("C++", SyntaxConstants.SYNTAX_STYLE_CPLUSPLUS, List.of(".cpp", ".cxx", ".cc", ".hpp", ".hxx"),
			IndentStrategy.CURLY_BRACES),
	PYTHON("Python", SyntaxConstants.SYNTAX_STYLE_PYTHON, List.of(".py"), IndentStrategy.NONE),
	POVRAY("POV-Ray", "text/povray", List.of(".pov", ".inc"), IndentStrategy.CURLY_BRACES),
	XML("XML", SyntaxConstants.SYNTAX_STYLE_XML, List.of(".xml", ".xsd", ".xsl"), IndentStrategy.NONE),
	JSON("JSON", SyntaxConstants.SYNTAX_STYLE_JSON, List.of(".json"), IndentStrategy.CURLY_BRACES),
	CMAKE("CMake", "text/cmake", List.of(".cmake"), IndentStrategy.CMAKE_BLOCKS),
	PLAIN_TEXT("Texte brut", SyntaxConstants.SYNTAX_STYLE_NONE, List.of(".txt"), IndentStrategy.NONE);

	public enum IndentStrategy {
		NONE, CURLY_BRACES, CMAKE_BLOCKS
	}

	private final String label;
	private final String syntaxStyle;
	private final List<String> extensions;
	private final IndentStrategy indentStrategy;

	SyntaxLanguage(String label, String syntaxStyle, List<String> extensions, IndentStrategy indentStrategy) {
		this.label = label;
		this.syntaxStyle = syntaxStyle;
		this.extensions = extensions;
		this.indentStrategy = indentStrategy;
	}

	public String getLabel() {
		return label;
	}

	public String getSyntaxStyle() {
		return syntaxStyle;
	}

	public List<String> getExtensions() {
		return extensions;
	}

	public IndentStrategy getIndentStrategy() {
		return indentStrategy;
	}
}