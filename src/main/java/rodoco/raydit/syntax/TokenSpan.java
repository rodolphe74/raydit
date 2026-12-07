package rodoco.raydit.syntax;

public record TokenSpan(int offset, int length, TokenType type) {
}