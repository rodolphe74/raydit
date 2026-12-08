package rodoco.raydit.model;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Objects;

public class DocumentTab {

	private String title;
	private String content;
	private boolean dirty;
	private SyntaxLanguage language;
	private Path filePath;
	private LineEnding lineEnding = LineEnding.LF;

	public DocumentTab(String title) {
		this(title, "", SyntaxLanguage.PLAIN_TEXT, StandardCharsets.UTF_8, null);
	}

	public DocumentTab(String title, String content, SyntaxLanguage language) {
		this(title, content, language, StandardCharsets.UTF_8, null);
	}

	public DocumentTab(String title, String content, SyntaxLanguage language, Charset charset, Path filePath) {
		this.title = (title == null || title.isBlank()) ? "Nouveau document" : title;
		this.content = (content != null) ? content : "";
		this.language = (language != null) ? language : SyntaxLanguage.PLAIN_TEXT;
		this.filePath = filePath;
	}

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = (title == null || title.isBlank()) ? "Nouveau document" : title;
	}

	public String getContent() {
		return content;
	}

	public void setContent(String content) {
		this.content = (content != null) ? content : "";
	}

	public boolean isDirty() {
		return dirty;
	}

	public void setDirty(boolean dirty) {
		this.dirty = dirty;
	}

	public SyntaxLanguage getLanguage() {
		return language;
	}

	public void setLanguage(SyntaxLanguage language) {
		this.language = (language != null) ? language : SyntaxLanguage.PLAIN_TEXT;
	}

	public Path getFilePath() {
		return filePath;
	}

	public void setFilePath(Path filePath) {
		this.filePath = filePath;
		if (filePath != null && filePath.getFileName() != null) {
			setTitle(filePath.getFileName().toString());
		}
	}

	public LineEnding getLineEnding() {
		return (lineEnding != null) ? lineEnding : LineEnding.LF;
	}

	public void setLineEnding(LineEnding lineEnding) {
		this.lineEnding = (lineEnding != null) ? lineEnding : LineEnding.LF;
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof DocumentTab other)) {
			return false;
		}
		return dirty == other.dirty && Objects.equals(title, other.title) && Objects.equals(content, other.content)
				&& language == other.language && Objects.equals(filePath, other.filePath)
				&& lineEnding == other.lineEnding;
	}

	@Override
	public int hashCode() {
		return Objects.hash(title, content, dirty, language, filePath, lineEnding);
	}
}