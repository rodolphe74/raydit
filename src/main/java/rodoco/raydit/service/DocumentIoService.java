package rodoco.raydit.service;

import java.io.IOException;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import org.fife.io.UnicodeReader;
import org.fife.io.UnicodeWriter;

import rodoco.raydit.model.LineEnding;
import rodoco.raydit.model.SyntaxLanguage;

public class DocumentIoService {

	private static final int BUFFER_SIZE = 8192;

	public record LoadedDocument(String content, LineEnding lineEnding) {
	}

	/**
	 * Lit un fichier texte en utilisant {@link UnicodeReader} avec détection de BOM
	 * et repli sur {@code defaultCharset} si aucun BOM n'est présent, puis détecte
	 * le {@link LineEnding} et normalise le texte en {@code \n} pour l'édition.
	 *
	 * @param path           chemin du fichier à lire
	 * @param defaultCharset encodage par défaut si aucun BOM n'est détecté
	 * @return le document chargé avec son contenu normalisé en {@code \n} et son
	 *         style de fin de ligne détecté
	 * @throws IOException en cas d'erreur de lecture
	 */
	public LoadedDocument readDocument(Path path, Charset defaultCharset) throws IOException {
		Charset fallback = (defaultCharset != null) ? defaultCharset : StandardCharsets.UTF_8;
		String rawContent;

		try (UnicodeReader reader = new UnicodeReader(Files.newInputStream(path), fallback.name())) {
			StringBuilder sb = new StringBuilder();
			char[] buffer = new char[BUFFER_SIZE];
			int read;
			while ((read = reader.read(buffer)) != -1) {
				sb.append(buffer, 0, read);
			}
			rawContent = sb.toString();
		}

		LineEnding detectedEnding = LineEnding.detect(rawContent);
		String normalizedContent = LineEnding.normalizeToLf(rawContent);
		return new LoadedDocument(normalizedContent, detectedEnding);
	}

	/**
	 * Lit un fichier texte et retourne son contenu normalisé en {@code \n}.
	 *
	 * @param path           chemin du fichier à lire
	 * @param defaultCharset encodage par défaut si aucun BOM n'est détecté
	 * @return le contenu texte décodé et normalisé en {@code \n}
	 * @throws IOException en cas d'erreur de lecture
	 */
	public String readFile(Path path, Charset defaultCharset) throws IOException {
		return readDocument(path, defaultCharset).content();
	}

	/**
	 * Écrit le contenu texte sur disque en appliquant le {@link LineEnding} cible
	 * et l'encodage spécifié via {@link UnicodeWriter}, après vérification stricte
	 * que tous les caractères sont représentables.
	 *
	 * @param path       chemin du fichier cible
	 * @param content    contenu texte à enregistrer
	 * @param charset    encodage cible
	 * @param lineEnding style de fin de ligne à appliquer sur disque
	 * @throws CharacterCodingException si un caractère ne peut pas être encodé dans
	 *                                  {@code charset}
	 * @throws IOException              en cas d'erreur d'écriture
	 */
	public void writeFile(Path path, String content, Charset charset, LineEnding lineEnding) throws IOException {
		Charset targetCharset = (charset != null) ? charset : StandardCharsets.UTF_8;
		String encodedText = LineEnding.applyToText(content, lineEnding);

		CharsetEncoder encoder = targetCharset.newEncoder().onMalformedInput(CodingErrorAction.REPORT)
				.onUnmappableCharacter(CodingErrorAction.REPORT);

		// Vérification stricte préalable pour lever une CharacterCodingException
		// si le jeu de caractères cible ne supporte pas certains caractères.
		encoder.encode(CharBuffer.wrap(encodedText));

		try (UnicodeWriter writer = new UnicodeWriter(Files.newOutputStream(path), targetCharset.name())) {
			writer.write(encodedText);
			writer.flush();
		}
	}

	/**
	 * Écrit le contenu texte sur disque en conservant les fins de ligne existantes
	 * (ou en {@code LF} par défaut).
	 *
	 * @param path    chemin du fichier cible
	 * @param content contenu texte à enregistrer
	 * @param charset encodage cible
	 * @throws CharacterCodingException si un caractère ne peut pas être encodé dans
	 *                                  {@code charset}
	 * @throws IOException              en cas d'erreur d'écriture
	 */
	public void writeFile(Path path, String content, Charset charset) throws IOException {
		String safeContent = (content != null) ? content : "";
		LineEnding ending = LineEnding.detect(safeContent);
		writeFile(path, safeContent, charset, ending);
	}

	/**
	 * Détermine le langage syntaxique à partir de l'extension du fichier.
	 *
	 * @param path chemin du fichier
	 * @return le {@link SyntaxLanguage} correspondant (repli sur
	 *         {@code PLAIN_TEXT})
	 */
	public SyntaxLanguage detectLanguage(Path path) {
		if (path == null || path.getFileName() == null) {
			return SyntaxLanguage.PLAIN_TEXT;
		}
		String fileName = path.getFileName().toString().toLowerCase(Locale.ROOT);
		int dotIdx = fileName.lastIndexOf('.');
		if (dotIdx < 0 || dotIdx == fileName.length() - 1) {
			return SyntaxLanguage.PLAIN_TEXT;
		}
		String ext = fileName.substring(dotIdx + 1);
		return switch (ext) {
		case "java" -> SyntaxLanguage.PLAIN_TEXT;
		case "c", "h" -> SyntaxLanguage.C;
		case "cpp", "cc", "cxx", "hpp", "hxx" -> SyntaxLanguage.CPP;
		case "py" -> SyntaxLanguage.PYTHON;
		case "js", "mjs", "cjs" -> SyntaxLanguage.PLAIN_TEXT;
		case "ts", "tsx" -> SyntaxLanguage.PLAIN_TEXT;
		case "json" -> SyntaxLanguage.JSON;
		case "xml", "xsd", "xsl", "xslt", "svg" -> SyntaxLanguage.XML;
		case "html", "htm" -> SyntaxLanguage.PLAIN_TEXT;
		case "css" -> SyntaxLanguage.PLAIN_TEXT;
		case "sql" -> SyntaxLanguage.PLAIN_TEXT;
		case "sh", "bash", "zsh" -> SyntaxLanguage.PLAIN_TEXT;
		case "bat", "cmd" -> SyntaxLanguage.PLAIN_TEXT;
		case "md", "markdown" -> SyntaxLanguage.PLAIN_TEXT;
		case "yaml", "yml" -> SyntaxLanguage.PLAIN_TEXT;
		case "properties", "ini", "cfg", "conf" -> SyntaxLanguage.PLAIN_TEXT;
		case "pov", "inc" -> SyntaxLanguage.POVRAY;
		default -> SyntaxLanguage.PLAIN_TEXT;
		};
	}
}